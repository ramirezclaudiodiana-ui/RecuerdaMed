package com.recuerdamed.data.cloud

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.alarm.ManejadorAlertas
import com.recuerdamed.data.local.EstadoToma
import com.recuerdamed.data.local.HorarioFijo
import com.recuerdamed.data.local.Medicamento
import com.recuerdamed.data.local.TipoHorario
import com.recuerdamed.data.local.Toma
import com.recuerdamed.util.FotoStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/**
 * Sincroniza Room (fuente de verdad) con Firestore, por usuario.
 *
 *   usuarios/{uid}/medicamentos/{uuid}   → datos del medicamento y sus horas
 *   usuarios/{uid}/tomas/{uuid_fechaHora}→ tomas ya resueltas (Tomada / Omitida)
 *   usuarios/{uid}/fotos/{uuid}          → foto reducida en Base64 (evita Cloud Storage, que pide plan de pago)
 *
 * Patrón: offline-first. La app solo escribe en Room y marca lo cambiado como sincronizado = false.
 * Este objeto (llamado por un Worker que exige internet) sube lo pendiente y luego descarga lo nuevo.
 * Conflictos: gana el cambio más reciente (updatedAt); lo local con cambios sin subir nunca se pisa.
 */
class SincronizadorNube(private val app: RecuerdaMedApp) {

    enum class Resultado { OK, SIN_SESION, ERROR }

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val medDao = app.database.medicamentoDao()
    private val horarioDao = app.database.horarioFijoDao()
    private val tomaDao = app.database.tomaDao()

    suspend fun sincronizar(): Resultado {
        val uid = auth.currentUser?.uid ?: return Resultado.SIN_SESION
        return try {
            subirMedicamentos(uid)
            subirTomas(uid)
            // "or" (y no "||") para que siempre se ejecuten las dos descargas
            val huboCambios = descargarMedicamentos(uid) or descargarTomas(uid)
            if (huboCambios) ManejadorAlertas(app).reprogramarTodo()
            Resultado.OK
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(ETIQUETA, "Sincronización incompleta: ${e.message}", e)
            Resultado.ERROR
        }
    }

    private fun raiz(uid: String): DocumentReference = firestore.collection("usuarios").document(uid)

    // ------------------------------------------------------------------
    // Subir
    // ------------------------------------------------------------------

    private suspend fun subirMedicamentos(uid: String) {
        for (med in medDao.obtenerPendientesDeSubir()) {
            var fotoNube = med.fotoNube
            var fotoLista = true
            if (med.fotoRuta != null && fotoNube == null) {
                fotoNube = subirFoto(uid, med)
                if (fotoNube != null) medDao.guardarFotoNube(med.id, fotoNube) else fotoLista = false
            }

            val horas = horarioDao.obtenerPorMedicamento(med.id).map { it.hora.toString() }
            val datos = hashMapOf<String, Any?>(
                "uuid" to med.uuid,
                "nombre" to med.nombre,
                "dosis" to med.dosis,
                "tipoHorario" to med.tipoHorario.name,
                "intervaloHoras" to med.intervaloHoras,
                "horaInicio" to med.horaInicio?.toString(),
                "diasSemana" to med.diasSemana.map { it.value },
                "fechaInicio" to med.fechaInicio.toString(),
                "fechaFin" to med.fechaFin?.toString(),
                "activo" to med.activo,
                "horas" to horas,
                "fotoNube" to fotoNube,
                "updatedAt" to med.updatedAt
            )
            esperarLimite(raiz(uid).collection("medicamentos").document(med.uuid).set(datos))

            // Si la foto falló, se deja pendiente para reintentar en la siguiente sincronización
            if (fotoLista) medDao.marcarSincronizado(med.id, med.updatedAt)
        }
    }

    private suspend fun subirTomas(uid: String) {
        val uuidPorMedicamento = mutableMapOf<Long, String?>()
        for (toma in tomaDao.obtenerPendientesDeSubir()) {
            if (!uuidPorMedicamento.containsKey(toma.medicamentoId)) {
                uuidPorMedicamento[toma.medicamentoId] = medDao.obtenerPorId(toma.medicamentoId)?.uuid
            }
            val uuid = uuidPorMedicamento[toma.medicamentoId] ?: continue

            val datos = hashMapOf<String, Any?>(
                "medicamentoUuid" to uuid,
                "fechaHoraProgramada" to toma.fechaHoraProgramada.toString(),
                "estado" to toma.estado.name,
                "fechaHoraReal" to toma.fechaHoraReal?.toString(),
                "repeticionesAlerta" to toma.repeticionesAlerta,
                "familiarAvisado" to toma.familiarAvisado,
                "updatedAt" to toma.updatedAt
            )
            esperarLimite(raiz(uid).collection("tomas").document(idDeToma(uuid, toma.fechaHoraProgramada)).set(datos))
            tomaDao.marcarSincronizada(toma.id, toma.updatedAt)
        }
    }

    /** El id es siempre el mismo para la misma toma, así subirla dos veces no la duplica. */
    private fun idDeToma(uuid: String, fechaHora: LocalDateTime): String =
        "${uuid}_${fechaHora.toString().replace(":", "")}"

    // ------------------------------------------------------------------
    // Foto (Base64 dentro de Firestore, reducida para no pasar el límite de 1 MiB por documento)
    // ------------------------------------------------------------------

    private suspend fun subirFoto(uid: String, med: Medicamento): String? {
        val ruta = med.fotoRuta ?: return null
        return try {
            val bytes = withContext(Dispatchers.IO) { reducirFoto(ruta) } ?: return null
            val datos = hashMapOf<String, Any>(
                "datos" to Base64.encodeToString(bytes, Base64.NO_WRAP),
                "updatedAt" to med.updatedAt
            )
            esperarLimite(raiz(uid).collection("fotos").document(med.uuid).set(datos), 30_000)
            "fotos/${med.uuid}"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(ETIQUETA, "No se pudo subir la foto: ${e.message}")
            null
        }
    }

    private fun reducirFoto(ruta: String): ByteArray? {
        val bitmap = FotoStorage.cargar(ruta, 640) ?: return null
        val salida = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 70, salida)
        val bytes = salida.toByteArray()
        return if (bytes.size <= MAX_FOTO_BYTES) bytes else null
    }

    private suspend fun descargarFoto(uid: String, uuid: String): String? {
        return try {
            val doc = esperarLimite(raiz(uid).collection("fotos").document(uuid).get(), 30_000)
            val texto = doc.getString("datos") ?: return null
            val bytes = Base64.decode(texto, Base64.NO_WRAP)
            withContext(Dispatchers.IO) {
                val carpeta = File(app.filesDir, "fotos").apply { mkdirs() }
                val archivo = File(carpeta, "med_${UUID.randomUUID()}.jpg")
                archivo.writeBytes(bytes)
                archivo.absolutePath
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(ETIQUETA, "No se pudo descargar la foto: ${e.message}")
            null
        }
    }

    // ------------------------------------------------------------------
    // Descargar (restaurar en un teléfono nuevo o traer cambios de otro)
    // ------------------------------------------------------------------

    /** Devuelve true si cambió algo en Room. */
    private suspend fun descargarMedicamentos(uid: String): Boolean {
        val docs = esperarLimite(raiz(uid).collection("medicamentos").get())
        var huboCambios = false

        for (doc in docs.documents) {
            val uuid = doc.getString("uuid") ?: doc.id
            val remotoActualizado = doc.getLong("updatedAt") ?: 0L
            val local = medDao.obtenerPorUuid(uuid)

            // Lo local gana si es igual o más nuevo, o si tiene cambios que aún no se suben
            if (local != null && (local.updatedAt >= remotoActualizado || !local.sincronizado)) continue

            val remoto = aMedicamento(doc, local) ?: continue
            val id: Long
            if (local == null) {
                id = medDao.insertar(remoto)
            } else {
                medDao.actualizar(remoto)
                id = local.id
            }

            // Horas fijas
            val horas = (doc.get("horas") as? List<*>)
                ?.mapNotNull { (it as? String)?.let { texto -> runCatching { LocalTime.parse(texto) }.getOrNull() } }
                .orEmpty()
            horarioDao.eliminarPorMedicamento(id)
            if (remoto.tipoHorario == TipoHorario.HORAS_FIJAS && horas.isNotEmpty()) {
                horarioDao.insertarTodos(horas.map { HorarioFijo(medicamentoId = id, hora = it) })
            }

            // Foto: solo se baja si este teléfono no la tiene
            if (remoto.fotoNube != null && local?.fotoRuta == null) {
                descargarFoto(uid, uuid)?.let { medDao.guardarFotoLocal(id, it) }
            }
            huboCambios = true
        }
        return huboCambios
    }

    private suspend fun descargarTomas(uid: String): Boolean {
        val docs = esperarLimite(raiz(uid).collection("tomas").get())
        val idPorUuid = mutableMapOf<String, Long?>()
        var huboCambios = false

        for (doc in docs.documents) {
            val uuid = doc.getString("medicamentoUuid") ?: continue
            if (!idPorUuid.containsKey(uuid)) idPorUuid[uuid] = medDao.obtenerPorUuid(uuid)?.id
            val medicamentoId = idPorUuid[uuid] ?: continue

            val fechaHora = doc.getString("fechaHoraProgramada")
                ?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } ?: continue
            val estado = runCatching { EstadoToma.valueOf(doc.getString("estado") ?: "") }.getOrNull() ?: continue
            val remotoActualizado = doc.getLong("updatedAt") ?: 0L
            val local = tomaDao.obtenerPorMedicamentoYFecha(medicamentoId, fechaHora)

            val remoto = Toma(
                id = local?.id ?: 0,
                medicamentoId = medicamentoId,
                fechaHoraProgramada = fechaHora,
                estado = estado,
                fechaHoraReal = doc.getString("fechaHoraReal")
                    ?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() },
                repeticionesAlerta = (doc.getLong("repeticionesAlerta") ?: 0L).toInt(),
                familiarAvisado = doc.getBoolean("familiarAvisado") ?: false,
                updatedAt = remotoActualizado,
                sincronizado = true
            )

            when {
                local == null -> tomaDao.insertar(remoto)
                // Cambio local real que aún no se sube: no se pisa
                local.estado != EstadoToma.PENDIENTE && !local.sincronizado -> continue
                // Toma que este teléfono generó como pendiente pero en la nube ya está resuelta
                local.estado == EstadoToma.PENDIENTE && estado != EstadoToma.PENDIENTE -> tomaDao.actualizar(remoto)
                local.updatedAt < remotoActualizado -> tomaDao.actualizar(remoto)
                else -> continue
            }
            huboCambios = true
        }
        return huboCambios
    }

    private fun aMedicamento(doc: DocumentSnapshot, local: Medicamento?): Medicamento? {
        val nombre = doc.getString("nombre") ?: return null
        val tipo = runCatching { TipoHorario.valueOf(doc.getString("tipoHorario") ?: "") }.getOrNull() ?: return null
        val fechaInicio = doc.getString("fechaInicio")
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null

        val dias = (doc.get("diasSemana") as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?.map { DayOfWeek.of(it) }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: DayOfWeek.values().toSet()

        return Medicamento(
            id = local?.id ?: 0,
            nombre = nombre,
            dosis = doc.getString("dosis") ?: "",
            fotoRuta = local?.fotoRuta,
            tipoHorario = tipo,
            intervaloHoras = doc.getLong("intervaloHoras")?.toInt(),
            horaInicio = doc.getString("horaInicio")?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
            diasSemana = dias,
            fechaInicio = fechaInicio,
            fechaFin = doc.getString("fechaFin")?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            activo = doc.getBoolean("activo") ?: true,
            uuid = doc.getString("uuid") ?: doc.id,
            updatedAt = doc.getLong("updatedAt") ?: 0L,
            sincronizado = true,
            fotoNube = doc.getString("fotoNube")
        )
    }

    // ------------------------------------------------------------------
    // Esperar una operación de Firebase con tiempo límite
    // (sin internet, Firestore deja las escrituras en cola y nunca "termina": hay que cortar la espera)
    // ------------------------------------------------------------------

    private class Caja<T>(val valor: T)

    private suspend fun <T> esperarLimite(tarea: Task<T>, milisegundos: Long = 20_000): T {
        val caja = withTimeoutOrNull(milisegundos) { Caja(tarea.esperarResultado()) }
            ?: throw IOException("La nube no respondió a tiempo")
        return caja.valor
    }

    companion object {
        private const val ETIQUETA = "SincronizadorNube"

        /** Tope para que el documento de la foto (Base64 pesa ~33% más) quepa en el límite de 1 MiB de Firestore. */
        private const val MAX_FOTO_BYTES = 500_000
    }
}
