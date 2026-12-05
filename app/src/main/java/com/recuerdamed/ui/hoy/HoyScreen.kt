package com.recuerdamed.ui.hoy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.recuerdamed.data.local.EstadoToma
import com.recuerdamed.ui.componentes.BotonBocina
import com.recuerdamed.ui.componentes.BotonGrande
import com.recuerdamed.ui.componentes.BotonSecundario
import com.recuerdamed.ui.componentes.EncabezadoPantalla
import com.recuerdamed.ui.componentes.FotoMedicamento
import com.recuerdamed.ui.componentes.IndicadorNube
import com.recuerdamed.ui.componentes.colorEstado
import com.recuerdamed.ui.componentes.coloresVerde
import com.recuerdamed.ui.componentes.rememberHablador
import com.recuerdamed.util.Formato
import com.recuerdamed.voz.VozHelper
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

/** Si la toma es dentro de más de estos minutos, se pide confirmar antes de registrarla. */
private const val MARGEN_ANTICIPADO_MIN = 30L

@Composable
fun HoyScreen(
    onIrAMedicinas: () -> Unit,
    onAjustes: () -> Unit,
    vm: HoyViewModel = viewModel()
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val vozActiva by vm.vozActiva.collectAsStateWithLifecycle()
    val hablador = rememberHablador()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var aConfirmar by remember { mutableStateOf<TomaUi?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.recargar() }

    fun registrar(item: TomaUi) {
        vm.confirmarToma(item.toma.id) { registrada ->
            if (registrada) {
                if (vozActiva) hablador.hablar(VozHelper.FRASE_REGISTRADO)
                scope.launch { snack.showSnackbar("Registrado, buen trabajo") }
            } else {
                scope.launch { snack.showSnackbar("Esta toma ya estaba registrada") }
            }
        }
    }

    fun alPresionarTomar(item: TomaUi) {
        val adelantada = item.toma.fechaHoraProgramada.isAfter(LocalDateTime.now().plusMinutes(MARGEN_ANTICIPADO_MIN))
        if (adelantada) aConfirmar = item else registrar(item)
    }

    // Aviso de "todavía no es la hora": el botón principal es Cancelar, el riesgoso es secundario
    aConfirmar?.let { item ->
        val hora = Formato.hora(item.toma.fechaHoraProgramada)
        val ultima = item.ultimaTomadaHoy
            ?.let { "\nHoy ya tomaste este medicamento a las ${Formato.hora(it)}." } ?: ""
        AlertDialog(
            onDismissRequest = { aConfirmar = null },
            title = { Text("¿Seguro que ya la tomaste?") },
            text = { Text("Esta toma de ${item.nombre} es a las $hora y todavía no es la hora.$ultima") },
            confirmButton = {
                Button(
                    onClick = { aConfirmar = null },
                    modifier = Modifier.heightIn(min = 56.dp)
                ) { Text("Cancelar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    aConfirmar = null
                    registrar(item)
                }) { Text("Sí, ya la tomé") }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            EncabezadoPantalla(
                titulo = Formato.fechaLarga(LocalDate.now()),
                acciones = {
                    IconButton(onClick = onAjustes) {
                        Icon(Icons.Default.Settings, contentDescription = "Ajustes")
                    }
                }
            )

            IndicadorNube(modifier = Modifier.padding(horizontal = 16.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!estado.cargando && estado.tomasHoy.isEmpty() && estado.proxima == null) {
                    item {
                        EstadoVacio(onIrAMedicinas)
                    }
                }

                estado.proxima?.let { proxima ->
                    item(key = "proxima") {
                        TarjetaProxima(
                            item = proxima,
                            onTomar = { alPresionarTomar(proxima) },
                            onLeer = { hablador.hablar(textoParaLeer(proxima)) }
                        )
                    }
                }

                items(estado.tomasHoy, key = { it.toma.id }) { item ->
                    FilaToma(
                        item = item,
                        mostrarBoton = item.toma.estado == EstadoToma.PENDIENTE &&
                                item.toma.id != estado.proxima?.toma?.id,
                        onTomar = { alPresionarTomar(item) },
                        onLeer = { hablador.hablar(textoParaLeer(item)) }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snack,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

@Composable
private fun EstadoVacio(onIrAMedicinas: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            "No tienes medicinas programadas para hoy.",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            "Agrega una medicina para que te avisemos cuando sea la hora.",
            style = MaterialTheme.typography.bodyLarge
        )
        BotonSecundario(texto = "Ir a Medicinas", onClick = onIrAMedicinas)
    }
}

@Composable
private fun TarjetaProxima(item: TomaUi, onTomar: () -> Unit, onLeer: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("PRÓXIMA TOMA", style = MaterialTheme.typography.labelLarge)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FotoMedicamento(item.fotoRuta, tamano = 72.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        Formato.hora(item.toma.fechaHoraProgramada),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(item.nombre, style = MaterialTheme.typography.titleLarge)
                    Text(item.dosis, style = MaterialTheme.typography.bodyLarge)
                }
                BotonBocina(onClick = onLeer)
            }
            BotonGrande(texto = "Ya lo tomé", onClick = onTomar, colores = coloresVerde())
        }
    }
}

@Composable
private fun FilaToma(item: TomaUi, mostrarBoton: Boolean, onTomar: () -> Unit, onLeer: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FotoMedicamento(item.fotoRuta, tamano = 56.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${Formato.hora(item.toma.fechaHoraProgramada)} · ${item.nombre}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(item.dosis, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        textoEstado(item),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorEstado(item.toma.estado)
                    )
                    if (item.toma.estado == EstadoToma.PENDIENTE && item.ultimaTomadaHoy != null) {
                        Text(
                            "Última toma de hoy: ${Formato.hora(item.ultimaTomadaHoy)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                BotonBocina(onClick = onLeer)
            }
            if (mostrarBoton) {
                BotonGrande(texto = "Ya lo tomé", onClick = onTomar, colores = coloresVerde())
            }
        }
    }
}

private fun textoEstado(item: TomaUi): String = when (item.toma.estado) {
    EstadoToma.TOMADA ->
        "✔ Tomada a las ${Formato.hora(item.toma.fechaHoraReal ?: item.toma.fechaHoraProgramada)}"
    EstadoToma.PENDIENTE -> "⏳ Pendiente"
    EstadoToma.OMITIDA -> "✖ Omitida (no se confirmó)"
}

private fun textoParaLeer(item: TomaUi): String {
    val base = "${item.nombre}, ${item.dosis}, a las ${Formato.hora(item.toma.fechaHoraProgramada)}."
    return when (item.toma.estado) {
        EstadoToma.PENDIENTE -> "$base Pendiente."
        EstadoToma.TOMADA ->
            "$base Ya la tomaste a las ${Formato.hora(item.toma.fechaHoraReal ?: item.toma.fechaHoraProgramada)}."
        EstadoToma.OMITIDA -> "$base No se registró esta toma."
    }
}
