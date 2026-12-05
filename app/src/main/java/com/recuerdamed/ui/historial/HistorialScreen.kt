package com.recuerdamed.ui.historial

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.recuerdamed.data.local.EstadoToma
import com.recuerdamed.ui.componentes.BotonSecundario
import com.recuerdamed.ui.componentes.EncabezadoPantalla
import com.recuerdamed.ui.componentes.colorEstado
import com.recuerdamed.util.Formato

@Composable
fun HistorialScreen(vm: HistorialViewModel = viewModel()) {
    val context = LocalContext.current
    val dias by vm.dias.collectAsStateWithLifecycle()
    val filtro by vm.filtro.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        EncabezadoPantalla(titulo = "Historial")

        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FiltroHistorial.values().forEach { opcion ->
                FilterChip(
                    selected = opcion == filtro,
                    onClick = { vm.cambiarFiltro(opcion) },
                    label = { Text(opcion.etiqueta, style = MaterialTheme.typography.titleMedium) }
                )
            }
        }

        val lista = dias
        when {
            lista == null -> Unit
            lista.isEmpty() -> Text(
                "Todavía no hay tomas registradas en este periodo.",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp)
            )
            else -> {
                BotonSecundario(
                    texto = "Compartir resumen",
                    onClick = { compartir(context, vm.resumen()) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    lista.forEach { dia ->
                        item(key = "dia-${dia.fecha}") {
                            Text(
                                Formato.fechaLarga(dia.fecha),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                        items(dia.registros, key = { it.id }) { registro ->
                            FilaHistorial(registro)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaHistorial(r: RegistroHistorial) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                "${Formato.hora(r.fechaHoraProgramada)} · ${r.nombre}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (r.dosis.isNotBlank()) Text(r.dosis, style = MaterialTheme.typography.bodyMedium)
            val texto = when (r.estado) {
                EstadoToma.TOMADA -> "✔ Tomada a las ${Formato.hora(r.fechaHoraReal ?: r.fechaHoraProgramada)}"
                EstadoToma.OMITIDA -> "✖ Omitida (no se confirmó)"
                EstadoToma.PENDIENTE -> "⏳ Pendiente"
            }
            Text(
                texto,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colorEstado(r.estado)
            )
        }
    }
}

/** Abre el Share Sheet de Android con el resumen en texto. */
private fun compartir(context: Context, texto: String) {
    val envio = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Resumen de tomas - RecuerdaMed")
        putExtra(Intent.EXTRA_TEXT, texto)
    }
    context.startActivity(Intent.createChooser(envio, "Compartir resumen"))
}
