package com.recuerdamed.ui.hoy

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.alarm.ManejadorAlertas
import com.recuerdamed.data.local.EstadoToma
import com.recuerdamed.data.local.Medicamento
import com.recuerdamed.data.local.Toma
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime

/** Una toma lista para mostrar: ya trae el nombre, la dosis y la foto de su medicamento. */
data class TomaUi(
    val toma: Toma,
    val nombre: String,
    val dosis: String,
    val fotoRuta: String?,
    /** Hora de la última toma de HOY de este mismo medicamento (para evitar dobles dosis). */
    val ultimaTomadaHoy: LocalTime?
)

data class HoyEstado(
    val proxima: TomaUi? = null,
    val tomasHoy: List<TomaUi> = emptyList(),
    val cargando: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class HoyViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RecuerdaMedApp
    private val tomas = app.tomaRepository
    private val medicamentos = app.medicamentoRepository
    private val recarga = MutableStateFlow(0)

    /** Se vuelve a armar cada vez que se pide [recargar] (así "hoy" siempre es el día actual). */
    val estado: StateFlow<HoyEstado> = recarga
        .flatMapLatest {
            combine(tomas.observarHoy(), tomas.observarProxima()) { hoy, proxima -> hoy to proxima }
        }
        .mapLatest { (hoy, proxima) -> construir(hoy, proxima) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HoyEstado())

    val vozActiva: StateFlow<Boolean> = app.preferencias.ajustes
        .map { it.vozAlarmaActiva }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** Llamar al volver a la pantalla (por si cambió el día). */
    fun recargar() {
        recarga.value += 1
    }

    /**
     * "Ya lo tomé". Pasa por ManejadorAlertas para que también se cancelen las alertas.
     * [alTerminar] recibe false si la toma ya no estaba Pendiente (Tomada u Omitida).
     */
    fun confirmarToma(tomaId: Long, alTerminar: (Boolean) -> Unit) {
        viewModelScope.launch {
            val registrada = ManejadorAlertas(app).confirmarTomada(tomaId)
            alTerminar(registrada)
        }
    }

    private suspend fun construir(hoy: List<Toma>, proxima: Toma?): HoyEstado {
        val cache = mutableMapOf<Long, Medicamento?>()
        suspend fun medicamento(id: Long): Medicamento? {
            if (!cache.containsKey(id)) cache[id] = medicamentos.obtenerPorId(id)
            return cache[id]
        }

        val ultimaPorMedicamento: Map<Long, LocalTime?> = hoy
            .filter { it.estado == EstadoToma.TOMADA }
            .groupBy { it.medicamentoId }
            .mapValues { (_, lista) -> lista.mapNotNull { it.fechaHoraReal }.maxOrNull()?.toLocalTime() }

        fun aUi(toma: Toma, med: Medicamento?) = TomaUi(
            toma = toma,
            nombre = med?.nombre ?: "Medicamento",
            dosis = med?.dosis ?: "",
            fotoRuta = med?.fotoRuta,
            ultimaTomadaHoy = ultimaPorMedicamento[toma.medicamentoId]
        )

        val lista = hoy.map { aUi(it, medicamento(it.medicamentoId)) }
        val proximaUi = proxima?.let { aUi(it, medicamento(it.medicamentoId)) }
        return HoyEstado(proxima = proximaUi, tomasHoy = lista, cargando = false)
    }
}
