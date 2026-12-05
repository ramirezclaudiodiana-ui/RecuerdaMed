package com.recuerdamed.ui.historial

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.data.local.Medicamento
import com.recuerdamed.data.local.Toma
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

enum class FiltroHistorial(val etiqueta: String, val titulo: String, val dias: Long?) {
    SEMANA("Semana", "Últimos 7 días", 7),
    MES("Mes", "Últimos 30 días", 30),
    TODO("Todo", "Todo el historial", null)
}

data class DiaHistorial(val fecha: LocalDate, val registros: List<RegistroHistorial>)

@OptIn(ExperimentalCoroutinesApi::class)
class HistorialViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RecuerdaMedApp
    private val medicamentos = app.medicamentoRepository

    private val _filtro = MutableStateFlow(FiltroHistorial.SEMANA)
    val filtro: StateFlow<FiltroHistorial> = _filtro

    /** Días con sus registros, del más reciente al más antiguo. null = cargando. */
    val dias: StateFlow<List<DiaHistorial>?> = combine(app.tomaRepository.observarHistorial(), _filtro) { lista, filtro ->
        lista to filtro
    }
        .mapLatest { (lista, filtro) -> agrupar(lista, filtro) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun cambiarFiltro(filtro: FiltroHistorial) {
        _filtro.value = filtro
    }

    /** Texto para compartir con el periodo que se está viendo. */
    fun resumen(): String {
        val registros = dias.value.orEmpty().flatMap { it.registros }
        return ResumenHistorial.construir(_filtro.value.titulo, registros)
    }

    private suspend fun agrupar(lista: List<Toma>, filtro: FiltroHistorial): List<DiaHistorial> {
        val desde = filtro.dias?.let { LocalDate.now().minusDays(it - 1) }
        val cache = mutableMapOf<Long, Medicamento?>()

        val registros = lista
            .filter { desde == null || !it.fechaHoraProgramada.toLocalDate().isBefore(desde) }
            .map { toma ->
                if (!cache.containsKey(toma.medicamentoId)) {
                    cache[toma.medicamentoId] = medicamentos.obtenerPorId(toma.medicamentoId)
                }
                val med = cache[toma.medicamentoId]
                RegistroHistorial(
                    id = toma.id,
                    fechaHoraProgramada = toma.fechaHoraProgramada,
                    nombre = med?.nombre ?: "Medicamento",
                    dosis = med?.dosis ?: "",
                    estado = toma.estado,
                    fechaHoraReal = toma.fechaHoraReal
                )
            }

        return registros
            .groupBy { it.fechaHoraProgramada.toLocalDate() }
            .map { (fecha, delDia) -> DiaHistorial(fecha, delDia) }
    }
}
