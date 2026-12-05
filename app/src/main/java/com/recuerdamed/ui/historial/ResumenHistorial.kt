package com.recuerdamed.ui.historial

import com.recuerdamed.data.local.EstadoToma
import com.recuerdamed.util.Formato
import java.time.LocalDateTime

/** Una toma ya resuelta, lista para mostrar o compartir. */
data class RegistroHistorial(
    val id: Long,
    val fechaHoraProgramada: LocalDateTime,
    val nombre: String,
    val dosis: String,
    val estado: EstadoToma,
    val fechaHoraReal: LocalDateTime?
)

/** Arma el texto que se comparte con el Share Sheet (por ejemplo, para mandárselo al médico). */
object ResumenHistorial {

    fun construir(titulo: String, registros: List<RegistroHistorial>): String {
        if (registros.isEmpty()) {
            return "RecuerdaMed — $titulo\n\nNo hay tomas registradas en este periodo."
        }

        val tomadas = registros.count { it.estado == EstadoToma.TOMADA }
        val omitidas = registros.count { it.estado == EstadoToma.OMITIDA }

        val texto = StringBuilder()
        texto.append("RecuerdaMed — ").append(titulo).append('\n')
        texto.append("Tomadas: ").append(tomadas).append(" · Omitidas: ").append(omitidas).append('\n')

        registros
            .sortedBy { it.fechaHoraProgramada }
            .groupBy { it.fechaHoraProgramada.toLocalDate() }
            .forEach { (dia, lista) ->
                texto.append('\n').append(Formato.fechaLarga(dia)).append('\n')
                lista.forEach { texto.append(linea(it)).append('\n') }
            }
        return texto.toString().trimEnd()
    }

    private fun linea(r: RegistroHistorial): String {
        val base = "${Formato.hora(r.fechaHoraProgramada)} · ${r.nombre} (${r.dosis})"
        return when (r.estado) {
            EstadoToma.TOMADA ->
                "✔ $base — tomada a las ${Formato.hora(r.fechaHoraReal ?: r.fechaHoraProgramada)}"
            EstadoToma.OMITIDA -> "✖ $base — omitida"
            EstadoToma.PENDIENTE -> "⏳ $base — pendiente"
        }
    }
}
