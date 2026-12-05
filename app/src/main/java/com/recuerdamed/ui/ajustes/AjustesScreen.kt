package com.recuerdamed.ui.ajustes

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.recuerdamed.data.preferences.PreferenciasRepository
import com.recuerdamed.ui.componentes.BotonGrande
import com.recuerdamed.ui.componentes.BotonSecundario
import com.recuerdamed.ui.componentes.EncabezadoPantalla
import com.recuerdamed.ui.componentes.IndicadorNube
import com.recuerdamed.ui.componentes.PermisosPanel
import com.recuerdamed.ui.sesion.SesionActivity
import kotlinx.coroutines.launch

@Composable
fun AjustesScreen(onAtras: () -> Unit, vm: AjustesViewModel = viewModel()) {
    val context = LocalContext.current
    val ajustes by vm.ajustes.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var nombre by remember(ajustes.nombrePersona) { mutableStateOf(ajustes.nombrePersona) }
    var familiarNombre by remember(ajustes.familiarNombre) { mutableStateOf(ajustes.familiarNombre) }
    var familiarTelefono by remember(ajustes.familiarTelefono) { mutableStateOf(ajustes.familiarTelefono) }
    var errorTelefono by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            EncabezadoPantalla(titulo = "Ajustes", onAtras = onAtras)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ----- Pantalla -----
                Seccion("Tamaño de letra")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Pequeña", "Mediana", "Grande").forEachIndexed { nivel, etiqueta ->
                        FilterChip(
                            selected = ajustes.tamanoLetra == nivel,
                            onClick = { vm.cambiarTamanoLetra(nivel) },
                            label = { Text(etiqueta, style = MaterialTheme.typography.titleMedium) }
                        )
                    }
                }
                FilaInterruptor("Modo oscuro", ajustes.modoOscuro) { vm.cambiarModoOscuro(it) }

                // ----- Alarma -----
                Seccion("Alarma")
                FilaInterruptor("Voz de la alarma", ajustes.vozAlarmaActiva) { vm.cambiarVoz(it) }
                Text("Repetir el aviso cada", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PreferenciasRepository.OPCIONES_REPETICION.forEach { minutos ->
                        FilterChip(
                            selected = ajustes.minutosEntreRepeticiones == minutos,
                            onClick = { vm.cambiarMinutos(minutos) },
                            label = { Text("$minutos min", style = MaterialTheme.typography.titleMedium) }
                        )
                    }
                }
                Text(
                    "Se repite hasta ${PreferenciasRepository.MAX_REPETICIONES} veces. " +
                            "Si no confirmas, la toma se marca como omitida.",
                    style = MaterialTheme.typography.bodyMedium
                )

                // ----- Nombre -----
                Seccion("Tu nombre (opcional)")
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre") },
                    supportingText = { Text("Se usa en el mensaje a tu familiar. Si lo dejas vacío dirá \"Tu familiar\".") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                BotonSecundario(texto = "Guardar nombre", onClick = {
                    vm.guardarNombre(nombre)
                    scope.launch { snack.showSnackbar("Nombre guardado") }
                })

                // ----- Familiar -----
                Seccion("Familiar que recibirá el aviso")
                OutlinedTextField(
                    value = familiarNombre,
                    onValueChange = { familiarNombre = it },
                    label = { Text("Nombre del familiar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = familiarTelefono,
                    onValueChange = {
                        familiarTelefono = it
                        errorTelefono = null
                    },
                    label = { Text("Teléfono") },
                    isError = errorTelefono != null,
                    supportingText = if (errorTelefono != null) {
                        { Text(errorTelefono.orEmpty()) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                BotonSecundario(texto = "Guardar familiar", onClick = {
                    vm.guardarFamiliar(familiarNombre, familiarTelefono) { error ->
                        errorTelefono = error
                        if (error == null) scope.launch { snack.showSnackbar("Familiar guardado") }
                    }
                })

                // ----- Permisos y cuenta -----
                Seccion("Permisos")
                PermisosPanel()

                Seccion("Respaldo en la nube")
                Text(
                    "Tus medicinas y tu historial se guardan en tu cuenta cuando hay internet. " +
                            "Sin internet la app sigue funcionando y sube los cambios después.",
                    style = MaterialTheme.typography.bodyMedium
                )
                IndicadorNube(mostrarBoton = true)

                Seccion("Cuenta")
                BotonSecundario(texto = "Iniciar sesión / Mi cuenta", onClick = {
                    context.startActivity(Intent(context, SesionActivity::class.java))
                })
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
private fun Seccion(titulo: String) {
    Text(
        titulo,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun FilaInterruptor(texto: String, activo: Boolean, alCambiar: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(texto, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Switch(checked = activo, onCheckedChange = alCambiar)
    }
}
