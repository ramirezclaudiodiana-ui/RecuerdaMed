package com.recuerdamed.ui.componentes

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recuerdamed.data.local.EstadoToma
import com.recuerdamed.util.FotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val VerdeConfirmar = Color(0xFF2E7D32)

/** Colores de estado (verde, ámbar, rojo) que se ven bien en modo claro y oscuro. */
@Composable
fun colorEstado(estado: EstadoToma): Color {
    val oscuro = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when (estado) {
        EstadoToma.TOMADA -> if (oscuro) Color(0xFF81C784) else Color(0xFF2E7D32)
        EstadoToma.PENDIENTE -> if (oscuro) Color(0xFFFFB74D) else Color(0xFF8A5100)
        EstadoToma.OMITIDA -> if (oscuro) Color(0xFFEF9A9A) else Color(0xFFB71C1C)
    }
}

@Composable
fun coloresVerde(): ButtonColors =
    ButtonDefaults.buttonColors(containerColor = VerdeConfirmar, contentColor = Color.White)

/** Botón de al menos 64 dp de alto y letra grande (pensado para adultos mayores). */
@Composable
fun BotonGrande(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colores: ButtonColors = ButtonDefaults.buttonColors()
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colores,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
    ) {
        Text(texto, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun BotonSecundario(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        Text(texto, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

/** Botón 🔊 para leer algo en voz alta. */
@Composable
fun BotonBocina(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(56.dp)
            .semantics { contentDescription = "Leer en voz alta" }
    ) {
        Text("🔊", fontSize = 28.sp)
    }
}

/** Título de pantalla con flecha de regreso opcional y acciones a la derecha. */
@Composable
fun EncabezadoPantalla(
    titulo: String,
    onAtras: (() -> Unit)? = null,
    acciones: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onAtras != null) {
            IconButton(onClick = onAtras, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = titulo,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        acciones()
    }
}

/** Foto del medicamento (o una pastilla si no tiene foto). Se carga fuera del hilo principal. */
@Composable
fun FotoMedicamento(ruta: String?, modifier: Modifier = Modifier, tamano: Dp = 72.dp) {
    val bitmap by produceState<Bitmap?>(initialValue = null, ruta) {
        value = if (ruta == null) null else withContext(Dispatchers.IO) { FotoStorage.cargar(ruta, 256) }
    }
    Box(
        modifier = modifier
            .size(tamano)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val imagen = bitmap
        if (imagen != null) {
            Image(
                bitmap = imagen.asImageBitmap(),
                contentDescription = "Foto del medicamento",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text("💊", fontSize = (tamano.value / 2).sp)
        }
    }
}
