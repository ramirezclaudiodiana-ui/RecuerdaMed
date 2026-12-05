package com.recuerdamed.ui.medicinas

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.recuerdamed.data.local.TipoHorario
import com.recuerdamed.ui.componentes.BotonGrande
import com.recuerdamed.ui.componentes.BotonSecundario
import com.recuerdamed.ui.componentes.EncabezadoPantalla
import com.recuerdamed.ui.componentes.FotoMedicamento
import com.recuerdamed.ui.componentes.abrirAjustesDeLaApp
import com.recuerdamed.util.Formato
import com.recuerdamed.util.FotoStorage
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle

private val OPCIONES_INTERVALO = listOf(4, 6, 8, 12, 24)

@Composable
fun EditarMedicamentoScreen(onTerminar: () -> Unit, vm: EditarMedicamentoViewModel = viewModel()) {
    val context = LocalContext.current
    val f = vm.form
    var mostrarAvisoCamara by remember { mutableStateOf(false) }
    var rutaTemporal by rememberSaveable { mutableStateOf<String?>(null) }
    val tieneCamara = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }

    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.ponerFoto(uri, null)
    }

    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tomada ->
        val ruta = rutaTemporal
        rutaTemporal = null
        if (ruta != null) {
            val archivo = File(ruta)
            if (tomada) vm.ponerFoto(FotoStorage.uriDe(context, archivo), archivo) else archivo.delete()
        }
    }

    fun abrirCamara() {
        val archivo = FotoStorage.archivoTemporal(context)
        rutaTemporal = archivo.absolutePath
        camara.launch(FotoStorage.uriDe(context, archivo))
    }

    val permisoCamara = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) abrirCamara() else mostrarAvisoCamara = true
    }

    // Si niegan el permiso: se explica y se ofrece el botón para habilitarlo
    if (mostrarAvisoCamara) {
        AlertDialog(
            onDismissRequest = { mostrarAvisoCamara = false },
            title = { Text("Necesitamos la cámara") },
            text = {
                Text(
                    "Sin el permiso de cámara no podemos tomar la foto. " +
                            "Puedes elegir una foto de tu galería o permitir la cámara en los ajustes."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        mostrarAvisoCamara = false
                        abrirAjustesDeLaApp(context)
                    },
                    modifier = Modifier.heightIn(min = 56.dp)
                ) { Text("Abrir ajustes") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarAvisoCamara = false }) { Text("Ahora no") }
            }
        )
    }

    Column(modifier = Modifier
        .fillMaxSize()
        .imePadding()) {
        EncabezadoPantalla(
            titulo = if (vm.esEdicion) "Editar medicina" else "Nueva medicina",
            onAtras = onTerminar
        )

        if (vm.cargando) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Cargando…", style = MaterialTheme.typography.titleMedium)
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ----- Foto -----
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FotoMedicamento(f.fotoRuta, tamano = 96.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BotonSecundario(
                        texto = "📷 Tomar foto",
                        enabled = tieneCamara,
                        onClick = {
                            val permitido = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (permitido) abrirCamara() else permisoCamara.launch(Manifest.permission.CAMERA)
                        }
                    )
                    BotonSecundario(
                        texto = "🖼 Elegir de galería",
                        onClick = {
                            galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                    if (f.fotoRuta != null) {
                        TextButton(onClick = { vm.quitarFoto() }) { Text("Quitar foto") }
                    }
                }
            }

            // ----- Nombre y dosis -----
            val errorNombre = f.errorNombre
            OutlinedTextField(
                value = f.nombre,
                onValueChange = vm::onNombre,
                label = { Text("Nombre del medicamento") },
                isError = errorNombre != null,
                supportingText = if (errorNombre != null) {
                    { Text(errorNombre) }
                } else null,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth()
            )
            val errorDosis = f.errorDosis
            OutlinedTextField(
                value = f.dosis,
                onValueChange = vm::onDosis,
                label = { Text("Dosis (ej. 1 pastilla)") },
                isError = errorDosis != null,
                supportingText = if (errorDosis != null) {
                    { Text(errorDosis) }
                } else null,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth()
            )

            // ----- Cómo lo toma -----
            Text("¿Cómo lo tomas?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OpcionTipo(
                titulo = "A horas fijas",
                detalle = "Por ejemplo, todos los días a las 8:00 y a las 20:00",
                seleccionada = f.tipo == TipoHorario.HORAS_FIJAS,
                onClick = { vm.cambiarTipo(TipoHorario.HORAS_FIJAS) }
            )
            OpcionTipo(
                titulo = "Cada cierto número de horas",
                detalle = "Por ejemplo, cada 8 horas",
                seleccionada = f.tipo == TipoHorario.CADA_X_HORAS,
                onClick = { vm.cambiarTipo(TipoHorario.CADA_X_HORAS) }
            )

            if (f.tipo == TipoHorario.HORAS_FIJAS) {
                Text("Horas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                f.horas.forEachIndexed { indice, hora ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { elegirHora(context, hora) { vm.cambiarHora(indice, it) } },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                        ) {
                            Text("🕗 ${Formato.hora(hora)}", style = MaterialTheme.typography.titleMedium)
                        }
                        if (f.horas.size > 1) {
                            IconButton(onClick = { vm.quitarHora(indice) }, modifier = Modifier.size(56.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Quitar esta hora")
                            }
                        }
                    }
                }
                f.errorHoras?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                BotonSecundario(
                    texto = "+ Agregar otra hora",
                    onClick = { elegirHora(context, LocalTime.of(20, 0)) { vm.agregarHora(it) } }
                )

                Text("Días", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    DayOfWeek.values().forEach { dia ->
                        val activo = dia in f.dias
                        val nombreDia = dia.getDisplayName(TextStyle.FULL, Formato.LOCALE_MX)
                        Surface(
                            onClick = { vm.alternarDia(dia) },
                            shape = CircleShape,
                            color = if (activo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (activo) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(46.dp)
                                .semantics {
                                    contentDescription = "$nombreDia, ${if (activo) "seleccionado" else "no seleccionado"}"
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(letraDia(dia), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                f.errorDias?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } else {
                Text("Cada cuántas horas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OPCIONES_INTERVALO.forEach { horas ->
                        FilterChip(
                            selected = f.intervaloHoras == horas,
                            onClick = { vm.cambiarIntervalo(horas) },
                            label = { Text("$horas h", style = MaterialTheme.typography.titleMedium) }
                        )
                    }
                }
                Text("Primera toma a las", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = { elegirHora(context, f.horaInicio) { vm.cambiarHoraInicio(it) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                ) {
                    Text("🕗 ${Formato.hora(f.horaInicio)}", style = MaterialTheme.typography.titleMedium)
                }
            }

            // ----- Duración -----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Tiene fecha de término",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = f.fechaFin != null, onCheckedChange = { vm.alternarFechaFin(it) })
            }
            val fin = f.fechaFin
            if (fin != null) {
                OutlinedButton(
                    onClick = { elegirFecha(context, fin) { vm.cambiarFechaFin(it) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                ) {
                    Text("Hasta: ${Formato.fechaCorta(fin)}", style = MaterialTheme.typography.titleMedium)
                }
            }
            f.errorFecha?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            vm.errorGeneral?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
            }

            BotonGrande(
                texto = if (vm.guardando) "Guardando…" else "Guardar",
                enabled = !vm.guardando,
                onClick = { vm.guardar(onTerminar) }
            )
        }
    }
}

@Composable
private fun OpcionTipo(titulo: String, detalle: String, seleccionada: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .selectable(selected = seleccionada, onClick = onClick, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RadioButton(selected = seleccionada, onClick = null)
        Column {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(detalle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun letraDia(dia: DayOfWeek): String = when (dia) {
    DayOfWeek.MONDAY -> "L"
    DayOfWeek.TUESDAY -> "M"
    DayOfWeek.WEDNESDAY -> "M"
    DayOfWeek.THURSDAY -> "J"
    DayOfWeek.FRIDAY -> "V"
    DayOfWeek.SATURDAY -> "S"
    DayOfWeek.SUNDAY -> "D"
}

private fun elegirHora(context: Context, inicial: LocalTime, alElegir: (LocalTime) -> Unit) {
    TimePickerDialog(
        context,
        { _, hora, minuto -> alElegir(LocalTime.of(hora, minuto)) },
        inicial.hour,
        inicial.minute,
        DateFormat.is24HourFormat(context)
    ).show()
}

private fun elegirFecha(context: Context, inicial: LocalDate, alElegir: (LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, anio, mes, dia -> alElegir(LocalDate.of(anio, mes + 1, dia)) },
        inicial.year,
        inicial.monthValue - 1,
        inicial.dayOfMonth
    ).show()
}
