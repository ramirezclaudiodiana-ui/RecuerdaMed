package com.recuerdamed.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.recuerdamed.voz.VozHelper

/**
 * Crea un [VozHelper] (volumen normal, para el botón de bocina y la frase de confirmación)
 * y lo cierra solo cuando la pantalla se va. La voz de la alarma la maneja el receptor de alarmas.
 */
@Composable
fun rememberHablador(): VozHelper {
    val context = LocalContext.current
    val voz = remember { VozHelper(context, comoAlarma = false) }
    DisposableEffect(Unit) { onDispose { voz.cerrar() } }
    return voz
}
