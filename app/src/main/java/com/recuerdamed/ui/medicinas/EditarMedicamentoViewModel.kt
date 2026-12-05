package com.recuerdamed.ui.medicinas

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.alarm.ManejadorAlertas
import com.recuerdamed.data.local.Medicamento
import com.recuerdamed.data.local.TipoHorario
import com.recuerdamed.ui.navegacion.Rutas
import com.recuerdamed.util.FotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Todo lo que se captura en el formulario, más los mensajes de error de cada campo. */
data class FormularioMed(
    val nombre: String = "",
    val dosis: String = "",
    val fotoRuta: String? = null,
    val tipo: TipoHorario = TipoHorario.HORAS_FIJAS,
    val horas: List<LocalTime> = listOf(LocalTime.of(8, 0)),
    val dias: Set<DayOfWeek> = DayOfWeek.values().toSet(),
    val intervaloHoras: Int = 8,
    val horaInicio: LocalTime = LocalTime.of(8, 0),
    val fechaInicio: LocalDate = LocalDate.now(),
    val fechaFin: LocalDate? = null,
    val errorNombre: String? = null,
    val errorDosis: String? = null,
    val errorHoras: String? = null,
    val errorDias: String? = null,
    val errorFecha: String? = null
) {
    val hayErrores: Boolean
        get() = listOf(errorNombre, errorDosis, errorHoras, errorDias, errorFecha).any { it != null }
}

/**
 * Sirve para agregar (sin id) y para editar (con id). El formulario vive en el ViewModel,
 * así no se pierde al girar la pantalla.
 */
class EditarMedicamentoViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val app = application as RecuerdaMedApp
    private val medicamentos = app.medicamentoRepository

    private val idEdicion: Long? = savedStateHandle.get<Long>(Rutas.ARG_ID)?.takeIf { it > 0 }
    val esEdicion: Boolean get() = idEdicion != null

    var form by mutableStateOf(FormularioMed())
        private set
    var guardando by mutableStateOf(false)
        private set
    var cargando by mutableStateOf(idEdicion != null)
        private set
    var errorGeneral by mutableStateOf<String?>(null)
        private set

    private var fotoOriginal: String? = null
    private var guardado = false

    init {
        if (idEdicion != null) viewModelScope.launch { cargar(idEdicion) }
    }

    private suspend fun cargar(id: Long) {
        val med = medicamentos.obtenerPorId(id)
        if (med != null) {
            val horas = medicamentos.obtenerHoras(id).sorted()
            fotoOriginal = med.fotoRuta
            form = FormularioMed(
                nombre = med.nombre,
                dosis = med.dosis,
                fotoRuta = med.fotoRuta,
                tipo = med.tipoHorario,
                horas = horas.ifEmpty { listOf(LocalTime.of(8, 0)) },
                dias = med.diasSemana,
                intervaloHoras = med.intervaloHoras ?: 8,
                horaInicio = med.horaInicio ?: LocalTime.of(8, 0),
                fechaInicio = med.fechaInicio,
                fechaFin = med.fechaFin
            )
        }
        cargando = false
    }

    // ---------- Cambios del formulario ----------

    fun onNombre(valor: String) { form = form.copy(nombre = valor, errorNombre = null) }

    fun onDosis(valor: String) { form = form.copy(dosis = valor, errorDosis = null) }

    fun cambiarTipo(tipo: TipoHorario) { form = form.copy(tipo = tipo, errorHoras = null, errorDias = null) }

    fun agregarHora(hora: LocalTime) {
        if (hora !in form.horas) form = form.copy(horas = (form.horas + hora).sorted(), errorHoras = null)
    }

    fun cambiarHora(indice: Int, hora: LocalTime) {
        val nuevas = form.horas.toMutableList().also { it[indice] = hora }
        form = form.copy(horas = nuevas.distinct().sorted(), errorHoras = null)
    }

    fun quitarHora(indice: Int) {
        form = form.copy(horas = form.horas.filterIndexed { i, _ -> i != indice })
    }

    fun alternarDia(dia: DayOfWeek) {
        val nuevos = if (dia in form.dias) form.dias - dia else form.dias + dia
        form = form.copy(dias = nuevos, errorDias = null)
    }

    fun cambiarIntervalo(horas: Int) { form = form.copy(intervaloHoras = horas) }

    fun cambiarHoraInicio(hora: LocalTime) { form = form.copy(horaInicio = hora) }

    fun alternarFechaFin(activa: Boolean) {
        val fin = if (activa) LocalDate.now().plusDays(7) else null
        form = form.copy(fechaFin = fin, errorFecha = null)
    }

    fun cambiarFechaFin(fecha: LocalDate) { form = form.copy(fechaFin = fecha, errorFecha = null) }

    // ---------- Foto ----------

    /** Procesa la foto (cámara o galería) fuera del hilo principal y la deja en el formulario. */
    fun ponerFoto(uri: Uri, archivoTemporal: File?) {
        viewModelScope.launch {
            val ruta = withContext(Dispatchers.IO) {
                val resultado = FotoStorage.guardarDesdeUri(app, uri)
                archivoTemporal?.delete()
                resultado
            }
            if (ruta == null) {
                errorGeneral = "No se pudo guardar la foto. Intenta con otra."
                return@launch
            }
            errorGeneral = null
            descartarFotoNoGuardada(form.fotoRuta)
            form = form.copy(fotoRuta = ruta)
        }
    }

    fun quitarFoto() {
        descartarFotoNoGuardada(form.fotoRuta)
        form = form.copy(fotoRuta = null)
    }

    /** Borra una foto nueva que nunca se llegó a guardar (la original no se toca). */
    private fun descartarFotoNoGuardada(ruta: String?) {
        if (ruta != null && ruta != fotoOriginal) FotoStorage.borrar(ruta)
    }

    override fun onCleared() {
        if (!guardado) descartarFotoNoGuardada(form.fotoRuta)
    }

    // ---------- Guardar ----------

    fun guardar(alTerminar: () -> Unit) {
        val revisado = validar(form)
        form = revisado
        if (revisado.hayErrores) return

        viewModelScope.launch {
            guardando = true
            errorGeneral = null
            try {
                val porHoras = revisado.tipo == TipoHorario.HORAS_FIJAS
                val medicamento = Medicamento(
                    id = idEdicion ?: 0,
                    nombre = revisado.nombre.trim(),
                    dosis = revisado.dosis.trim(),
                    fotoRuta = revisado.fotoRuta,
                    tipoHorario = revisado.tipo,
                    intervaloHoras = if (porHoras) null else revisado.intervaloHoras,
                    horaInicio = if (porHoras) null else revisado.horaInicio,
                    // "Cada X horas" ignora los días de la semana (aplica todos)
                    diasSemana = if (porHoras) revisado.dias else DayOfWeek.values().toSet(),
                    fechaInicio = revisado.fechaInicio,
                    fechaFin = revisado.fechaFin,
                    activo = true
                )
                val horas = if (porHoras) revisado.horas.sorted() else emptyList()

                if (idEdicion == null) medicamentos.guardar(medicamento, horas)
                else medicamentos.editar(medicamento, horas)

                guardado = true
                if (fotoOriginal != null && fotoOriginal != revisado.fotoRuta) FotoStorage.borrar(fotoOriginal)
                ManejadorAlertas(app).reprogramarTodo()
                alTerminar()
            } catch (e: IllegalArgumentException) {
                errorGeneral = e.message ?: "No se pudo guardar. Revisa los datos."
            } finally {
                guardando = false
            }
        }
    }

    private fun validar(f: FormularioMed): FormularioMed {
        val porHoras = f.tipo == TipoHorario.HORAS_FIJAS
        val fin = f.fechaFin
        return f.copy(
            errorNombre = if (f.nombre.isBlank()) "Campo obligatorio" else null,
            errorDosis = if (f.dosis.isBlank()) "Campo obligatorio" else null,
            errorHoras = if (porHoras && f.horas.isEmpty()) "Agrega al menos una hora" else null,
            errorDias = if (porHoras && f.dias.isEmpty()) "Elige al menos un día" else null,
            errorFecha = if (fin != null && fin.isBefore(LocalDate.now())) "La fecha de término ya pasó" else null
        )
    }
}
