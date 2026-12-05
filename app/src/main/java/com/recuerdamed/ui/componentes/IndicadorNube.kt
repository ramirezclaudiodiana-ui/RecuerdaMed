package com.recuerdamed.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.recuerdamed.data.local.EstadoToma
import com.recuerdamed.ui.nube.NubeViewModel

/**
 * Línea de estado del respaldo: sin cuenta / cambios por subir / todo guardado.
 * Con [mostrarBoton] agrega "Sincronizar ahora" (para Ajustes).
 */
@Composable
fun IndicadorNube(
    modifier: Modifier = Modifier,
    mostrarBoton: Boolean = false,
    vm: NubeViewModel = viewModel()
) {
    val pendientes by vm.pendientes.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.actualizarSesion() }

    val conSesion = vm.correo != null
    val texto = when {
        !conSesion -> "☁ Sin cuenta: tus datos solo están en este teléfono"
        pendientes > 0 -> "☁ ⏳ $pendientes cambio(s) por subir a la nube"
        else -> "☁ ✔ Todo guardado en la nube"
    }
    val color = when {
        !conSesion -> MaterialTheme.colorScheme.onSurfaceVariant
        pendientes > 0 -> colorEstado(EstadoToma.PENDIENTE)
        else -> colorEstado(EstadoToma.TOMADA)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(texto, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = color)
        if (mostrarBoton && conSesion) {
            BotonSecundario(texto = "Sincronizar ahora", onClick = { vm.sincronizarAhora() })
        }
    }
}
