package com.recuerdamed.ui.medicinas

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.alarm.ManejadorAlertas
import com.recuerdamed.data.local.Medicamento
import com.recuerdamed.data.local.TipoHorario
import com.recuerdamed.util.Formato
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.format.TextStyle

data class MedicinaUi(val medicamento: Medicamento, val resumenHorario: String)

@OptIn(ExperimentalCoroutinesApi::class)
class MedicinasViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RecuerdaMedApp
    private val medicamentos = app.medicamentoRepository

    /** null = todavía cargando. */
    val medicinas: StateFlow<List<MedicinaUi>?> = medicamentos.observarActivos()
        .mapLatest { lista -> lista.map { MedicinaUi(it, resumen(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Borrar" = desactivar: se quitan las tomas futuras y el historial se conserva. */
    fun desactivar(medicamentoId: Long) {
        viewModelScope.launch {
            medicamentos.desactivar(medicamentoId)
            ManejadorAlertas(app).reprogramarTodo()
        }
    }

    private suspend fun resumen(med: Medicamento): String {
        val base = when (med.tipoHorario) {
            TipoHorario.HORAS_FIJAS -> {
                val horas = medicamentos.obtenerHoras(med.id).sorted().joinToString(", ") { Formato.hora(it) }
                val dias = if (med.diasSemana.size == 7) {
                    "todos los días"
                } else {
                    med.diasSemana.sorted().joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Formato.LOCALE_MX) }
                }
                "$horas · $dias"
            }
            TipoHorario.CADA_X_HORAS -> {
                val inicio = med.horaInicio?.let { Formato.hora(it) } ?: "--"
                "Cada ${med.intervaloHoras} h, desde las $inicio"
            }
        }
        val fin = med.fechaFin?.let { " · hasta ${Formato.fechaCorta(it)}" } ?: ""
        return base + fin
    }
}
