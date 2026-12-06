package com.recuerdamed.ui

import android.app.Activity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.data.preferences.Ajustes
import com.recuerdamed.ui.ajustes.AjustesScreen
import com.recuerdamed.ui.bienvenida.BienvenidaScreen
import com.recuerdamed.ui.historial.HistorialScreen
import com.recuerdamed.ui.hoy.HoyScreen
import com.recuerdamed.ui.medicinas.EditarMedicamentoScreen
import com.recuerdamed.ui.medicinas.MedicinasScreen
import com.recuerdamed.ui.navegacion.Rutas
import com.recuerdamed.ui.theme.RecuerdaMedTheme

/**
 * Aplica los ajustes de la persona: modo oscuro y tamaño de letra.
 * El tamaño se multiplica sobre el de Android (0 = pequeña, 1 = mediana, 2 = grande).
 */
@Composable
fun TemaConAjustes(ajustes: Ajustes, contenido: @Composable () -> Unit) {
    val factor = when (ajustes.tamanoLetra) {
        0 -> 1.0f
        2 -> 1.45f
        else -> 1.2f
    }
    val base = LocalDensity.current

    // Íconos de las barras de estado y navegación (hora, batería, señal):
    // oscuros con el tema claro de la app, claros con el tema oscuro.
    val vista = LocalView.current
    SideEffect {
        val ventana = (vista.context as? Activity)?.window
        if (ventana != null) {
            val control = WindowCompat.getInsetsController(ventana, vista)
            control.isAppearanceLightStatusBars = !ajustes.modoOscuro
            control.isAppearanceLightNavigationBars = !ajustes.modoOscuro
        }
    }

    RecuerdaMedTheme(darkTheme = ajustes.modoOscuro) {
        CompositionLocalProvider(
            LocalDensity provides Density(base.density, base.fontScale * factor)
        ) {
            contenido()
        }
    }
}

@Composable
fun RecuerdaMedRoot() {
    val app = LocalContext.current.applicationContext as RecuerdaMedApp
    val ajustes by app.preferencias.ajustes.collectAsStateWithLifecycle(initialValue = Ajustes())

    // Se lee una sola vez para decidir si toca mostrar la bienvenida
    val inicio by produceState<String?>(initialValue = null) {
        value = if (app.preferencias.obtener().bienvenidaVista) Rutas.HOY else Rutas.BIENVENIDA
    }

    TemaConAjustes(ajustes) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val destino = inicio
            if (destino != null) NavegacionPrincipal(destino)
        }
    }
}

private data class Pestana(val ruta: String, val texto: String, val icono: ImageVector)

@Composable
private fun NavegacionPrincipal(inicio: String) {
    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val rutaActual = entrada?.destination?.route

    val pestanas = listOf(
        Pestana(Rutas.HOY, "Hoy", Icons.Default.Home),
        Pestana(Rutas.MEDICINAS, "Medicinas", Icons.AutoMirrored.Filled.List),
        Pestana(Rutas.HISTORIAL, "Historial", Icons.Default.DateRange)
    )

    fun irAPestana(ruta: String) {
        nav.navigate(ruta) {
            popUpTo(Rutas.HOY) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            if (pestanas.any { it.ruta == rutaActual }) {
                NavigationBar {
                    pestanas.forEach { p ->
                        NavigationBarItem(
                            selected = rutaActual == p.ruta,
                            onClick = { irAPestana(p.ruta) },
                            icon = { Icon(p.icono, contentDescription = p.texto) },
                            label = { Text(p.texto) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = inicio,
            modifier = Modifier.padding(padding)
        ) {
            composable(Rutas.BIENVENIDA) {
                BienvenidaScreen(onTerminar = {
                    nav.navigate(Rutas.HOY) { popUpTo(Rutas.BIENVENIDA) { inclusive = true } }
                })
            }
            composable(Rutas.HOY) {
                HoyScreen(
                    onIrAMedicinas = { irAPestana(Rutas.MEDICINAS) },
                    onAjustes = { nav.navigate(Rutas.AJUSTES) }
                )
            }
            composable(Rutas.MEDICINAS) {
                MedicinasScreen(
                    onAgregar = { nav.navigate(Rutas.editar()) },
                    onEditar = { id -> nav.navigate(Rutas.editar(id)) }
                )
            }
            composable(Rutas.HISTORIAL) { HistorialScreen() }
            composable(Rutas.AJUSTES) { AjustesScreen(onAtras = { nav.popBackStack() }) }
            composable(
                route = Rutas.EDITAR_RUTA,
                arguments = listOf(navArgument(Rutas.ARG_ID) {
                    type = NavType.LongType
                    defaultValue = -1L
                })
            ) {
                EditarMedicamentoScreen(onTerminar = { nav.popBackStack() })
            }
        }
    }
}
