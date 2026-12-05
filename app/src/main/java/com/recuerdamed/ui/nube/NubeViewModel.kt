package com.recuerdamed.ui.nube

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.work.SincronizarNubeWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Estado del respaldo en la nube: ¿hay sesión? y ¿cuántos cambios faltan por subir? */
class NubeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RecuerdaMedApp

    val pendientes: StateFlow<Int> = combine(
        app.medicamentoRepository.observarPendientesDeSubir(),
        app.tomaRepository.observarPendientesDeSubir()
    ) { medicamentos, tomas -> medicamentos + tomas }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    var correo by mutableStateOf(FirebaseAuth.getInstance().currentUser?.email)
        private set

    /** Llamar al volver a la pantalla (por si se inició o cerró sesión). */
    fun actualizarSesion() {
        correo = FirebaseAuth.getInstance().currentUser?.email
    }

    fun sincronizarAhora() {
        SincronizarNubeWorker.pedir(app)
    }
}
