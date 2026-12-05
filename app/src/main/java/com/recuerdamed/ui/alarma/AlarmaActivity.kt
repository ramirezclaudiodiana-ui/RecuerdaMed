package com.recuerdamed.ui.alarma

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.alarm.AlarmReceiver
import com.recuerdamed.alarm.ManejadorAlertas
import com.recuerdamed.data.preferences.Ajustes
import com.recuerdamed.ui.TemaConAjustes
import com.recuerdamed.ui.componentes.BotonBocina
import com.recuerdamed.ui.componentes.BotonGrande
import com.recuerdamed.ui.componentes.BotonSecundario
import com.recuerdamed.ui.componentes.FotoMedicamento
import com.recuerdamed.ui.componentes.coloresVerde
import com.recuerdamed.ui.componentes.rememberHablador
import com.recuerdamed.ui.hoy.TomaUi
import com.recuerdamed.util.Formato
import com.recuerdamed.voz.VozHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

// ---------------------------------------------------------------------------
// Estado y ViewModel
// ---------------------------------------------------------------------------

data class AlarmaEstado(
    val grupo: LocalDateTime? = null,
    val pendientes: List<TomaUi> = emptyList(),
    val cargando: Boolean = true,
    val minutos: Int = 10
)

class AlarmaViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RecuerdaMedApp

    var estado by mutableStateOf(AlarmaEstado())
        private set

    /** Carga las tomas pendientes de esa hora (puede haber varios medicamentos a la misma hora). */
    fun cargar(grupo: LocalDateTime?) {
        viewModelScope.launch { estado = construir(grupo) }
    }

    /** "Ya lo tomé" de una toma. [alTerminar] recibe true si se registró. */
    fun confirmar(tomaId: Long, alTerminar: (Boolean) -> Unit) {
        viewModelScope.launch {
            val registrada = ManejadorAlertas(app).confirmarTomada(tomaId)
            estado = construir(estado.grupo)
            alTerminar(registrada)
        }
    }

    /** "Recordarme en X min". [alTerminar] recibe false si ya no quedan recordatorios. */
    fun recordarme(alTerminar: (Boolean) -> Unit) {
        val grupo = estado.grupo ?: return alTerminar(false)
        viewModelScope.launch { alTerminar(ManejadorAlertas(app).recordarme(grupo)) }
    }

    private suspend fun construir(grupo: LocalDateTime?): AlarmaEstado {
        val minutos = app.preferencias.obtener().minutosEntreRepeticiones
        if (grupo == null) return AlarmaEstado(cargando = false, minutos = minutos)

        val pendientes = app.tomaRepository.obtenerPendientesEn(grupo).map { toma ->
            val med = app.medicamentoRepository.obtenerPorId(toma.medicamentoId)
            TomaUi(toma, med?.nombre ?: "Medicamento", med?.dosis ?: "", med?.fotoRuta, null)
        }
        return AlarmaEstado(grupo, pendientes, cargando = false, minutos = minutos)
    }
}

// ---------------------------------------------------------------------------
// Activity: se abre desde la notificación, incluso con el teléfono bloqueado
// ---------------------------------------------------------------------------

class AlarmaActivity : ComponentActivity() {

    private val vm: AlarmaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        vm.cargar(leerGrupo(intent))

        setContent {
            val app = application as RecuerdaMedApp
            val ajustes by app.preferencias.ajustes.collectAsStateWithLifecycle(initialValue = Ajustes())
            TemaConAjustes(ajustes) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AlarmaScreen(
                        vm = vm,
                        vozActiva = ajustes.vozAlarmaActiva,
                        onCerrar = { finish() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        vm.cargar(leerGrupo(intent))
    }

    private fun leerGrupo(intent: Intent?): LocalDateTime? =
        intent?.getStringExtra(AlarmReceiver.EXTRA_FECHA_HORA)
            ?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
}

// ---------------------------------------------------------------------------
// Pantalla: solo lo necesario para confirmar la toma
// ---------------------------------------------------------------------------

@Composable
fun AlarmaScreen(vm: AlarmaViewModel, vozActiva: Boolean, onCerrar: () -> Unit) {
    val estado = vm.estado
    val hablador = rememberHablador()
    var registrada by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }

    // Tras confirmar todo: se muestra "¡Listo!" un momento y se cierra sola
    if (registrada) {
        LaunchedEffect(Unit) {
            delay(1800)
            onCerrar()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when {
            registrada -> {
                Text("✔", fontSize = 96.sp, color = com.recuerdamed.ui.componentes.VerdeConfirmar)
                Text(
                    "¡Listo!",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Registrado, buen trabajo",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
            }

            estado.cargando -> Unit

            estado.pendientes.isEmpty() -> {
                Text("⏰", fontSize = 64.sp)
                Text(
                    "No hay medicinas pendientes en este horario.",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    "Esta toma ya se resolvió (tomada u omitida) y no se puede registrar de nuevo.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
                BotonGrande(texto = "Cerrar", onClick = onCerrar)
            }

            else -> {
                val hora = estado.grupo?.let { Formato.hora(it) } ?: ""
                Text(
                    "⏰ $hora",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Es hora de tu medicamento",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )

                estado.pendientes.forEach { item ->
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            FotoMedicamento(item.fotoRuta, tamano = 120.dp)
                            Text(
                                item.nombre.uppercase(Formato.LOCALE_MX),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                item.dosis,
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BotonBocina(onClick = {
                                    hablador.hablar("${item.nombre}, ${item.dosis}, a las $hora.")
                                })
                                Text("Leer en voz alta", style = MaterialTheme.typography.bodyLarge)
                            }
                            BotonGrande(
                                texto = if (estado.pendientes.size == 1) "YA LO TOMÉ" else "Ya tomé: ${item.nombre}",
                                colores = coloresVerde(),
                                onClick = {
                                    vm.confirmar(item.toma.id) { ok ->
                                        if (ok) {
                                            if (vozActiva) hablador.hablar(VozHelper.FRASE_REGISTRADO)
                                            if (vm.estado.pendientes.isEmpty()) registrada = true
                                        } else {
                                            mensaje = "Esta toma ya estaba registrada."
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                mensaje?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
                }

                BotonSecundario(
                    texto = "Recordarme en ${estado.minutos} min",
                    onClick = {
                        vm.recordarme { hayMas ->
                            if (hayMas) onCerrar() else mensaje = "Ya no hay más recordatorios para esta toma."
                        }
                    }
                )
            }
        }
    }
}
