package com.recuerdamed.ui.medicinas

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.recuerdamed.data.local.Medicamento
import com.recuerdamed.ui.componentes.EncabezadoPantalla
import com.recuerdamed.ui.componentes.FotoMedicamento

@Composable
fun MedicinasScreen(
    onAgregar: () -> Unit,
    onEditar: (Long) -> Unit,
    vm: MedicinasViewModel = viewModel()
) {
    val lista by vm.medicinas.collectAsStateWithLifecycle()
    var aDesactivar by remember { mutableStateOf<Medicamento?>(null) }

    // Confirmación antes de quitar: el botón principal es Cancelar
    aDesactivar?.let { med ->
        AlertDialog(
            onDismissRequest = { aDesactivar = null },
            title = { Text("¿Dejar de tomar ${med.nombre}?") },
            text = { Text("Se quitarán sus recordatorios futuros. Tu historial se conserva.") },
            confirmButton = {
                Button(
                    onClick = { aDesactivar = null },
                    modifier = Modifier.heightIn(min = 56.dp)
                ) { Text("Cancelar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.desactivar(med.id)
                    aDesactivar = null
                }) { Text("Sí, quitar") }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            EncabezadoPantalla(titulo = "Mis medicinas")

            val medicinas = lista
            when {
                medicinas == null -> Unit
                medicinas.isEmpty() -> Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Todavía no tienes medicinas.", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Toca el botón \"Agregar\" para registrar la primera.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(medicinas, key = { it.medicamento.id }) { item ->
                        TarjetaMedicina(
                            item = item,
                            onEditar = { onEditar(item.medicamento.id) },
                            onQuitar = { aDesactivar = item.medicamento }
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onAgregar,
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text("Agregar", style = MaterialTheme.typography.titleMedium) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }
}

@Composable
private fun TarjetaMedicina(item: MedicinaUi, onEditar: () -> Unit, onQuitar: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FotoMedicamento(item.medicamento.fotoRuta, tamano = 72.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.medicamento.nombre,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(item.medicamento.dosis, style = MaterialTheme.typography.bodyLarge)
                    Text(item.resumenHorario, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onEditar,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                ) { Text("Editar", style = MaterialTheme.typography.titleMedium) }
                TextButton(
                    onClick = onQuitar,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                ) {
                    Text(
                        "Dejar de tomar",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
