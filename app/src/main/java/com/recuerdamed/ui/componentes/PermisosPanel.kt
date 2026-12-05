package com.recuerdamed.ui.componentes

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.recuerdamed.alarm.AlarmScheduler
import com.recuerdamed.alarm.SmsSender
import com.recuerdamed.data.local.EstadoToma

/**
 * Los tres permisos que necesita la app (avisos, alarmas exactas y SMS al familiar).
 * Se usa en la Bienvenida y en Ajustes. Se vuelve a revisar solo al regresar de los ajustes del sistema.
 */
@Composable
fun PermisosPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var avisos by remember { mutableStateOf(false) }
    var exactas by remember { mutableStateOf(false) }
    var sms by remember { mutableStateOf(false) }

    fun revisar() {
        avisos = NotificationManagerCompat.from(context).areNotificationsEnabled()
        exactas = AlarmScheduler(context).puedeProgramarExactas()
        sms = SmsSender(context).tienePermiso()
    }

    LaunchedEffect(Unit) { revisar() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { revisar() }

    val pedirAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { revisar() }
    val pedirSms = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { revisar() }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FilaPermiso(
            titulo = "🔔 Avisos",
            descripcion = "Para que suene la alarma cuando es hora de tu medicina.",
            concedido = avisos,
            textoBoton = "Permitir avisos"
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pedirAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                abrirAjustesDeAvisos(context)
            }
        }

        FilaPermiso(
            titulo = "⏰ Alarmas exactas",
            descripcion = "Para que suene justo a la hora y no unos minutos después.",
            concedido = exactas,
            textoBoton = "Permitir alarmas exactas"
        ) {
            AlarmScheduler(context).intentPermisoExactas()?.let { context.startActivity(it) }
        }

        FilaPermiso(
            titulo = "✉ Aviso a tu familiar",
            descripcion = "Para mandarle un mensaje si no confirmas tu medicina.",
            concedido = sms,
            textoBoton = "Permitir mensajes"
        ) {
            pedirSms.launch(Manifest.permission.SEND_SMS)
        }

        TextButton(onClick = { abrirAjustesDeLaApp(context) }) {
            Text("¿No aparece el cuadro? Abrir ajustes de la app")
        }
    }
}

@Composable
private fun FilaPermiso(
    titulo: String,
    descripcion: String,
    concedido: Boolean,
    textoBoton: String,
    onPermitir: () -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(descripcion, style = MaterialTheme.typography.bodyLarge)
            if (concedido) {
                Text(
                    "✔ Listo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorEstado(EstadoToma.TOMADA)
                )
            } else {
                BotonGrande(texto = textoBoton, onClick = onPermitir)
            }
        }
    }
}

fun abrirAjustesDeLaApp(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    )
}

private fun abrirAjustesDeAvisos(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    )
}
