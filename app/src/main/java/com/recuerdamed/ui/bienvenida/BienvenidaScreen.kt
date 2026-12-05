package com.recuerdamed.ui.bienvenida

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.ui.componentes.BotonGrande
import com.recuerdamed.ui.componentes.PermisosPanel
import kotlinx.coroutines.launch

class BienvenidaViewModel(application: Application) : AndroidViewModel(application) {
    private val preferencias = (application as RecuerdaMedApp).preferencias

    /** Marca la bienvenida como vista (para que no vuelva a salir) y continúa. */
    fun terminar(alTerminar: () -> Unit) {
        viewModelScope.launch {
            preferencias.guardarBienvenidaVista()
            alTerminar()
        }
    }
}

@Composable
fun BienvenidaScreen(onTerminar: () -> Unit, vm: BienvenidaViewModel = viewModel()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("💊", fontSize = 56.sp)
        Text(
            "Bienvenido a RecuerdaMed",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Te avisamos cuando es hora de tomar tus medicinas. " +
                    "Para que funcione bien necesitamos estos permisos:",
            style = MaterialTheme.typography.bodyLarge
        )
        PermisosPanel()
        Text(
            "Puedes cambiar esto después en Ajustes.",
            style = MaterialTheme.typography.bodyMedium
        )
        BotonGrande(texto = "Comenzar", onClick = { vm.terminar(onTerminar) })
    }
}
