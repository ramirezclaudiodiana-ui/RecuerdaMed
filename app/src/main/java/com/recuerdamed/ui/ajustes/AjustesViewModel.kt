package com.recuerdamed.ui.ajustes

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.data.preferences.Ajustes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AjustesViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencias = (application as RecuerdaMedApp).preferencias

    val ajustes: StateFlow<Ajustes> = preferencias.ajustes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Ajustes())

    fun cambiarTamanoLetra(nivel: Int) { viewModelScope.launch { preferencias.guardarTamanoLetra(nivel) } }

    fun cambiarModoOscuro(activo: Boolean) { viewModelScope.launch { preferencias.guardarModoOscuro(activo) } }

    fun cambiarVoz(activa: Boolean) { viewModelScope.launch { preferencias.guardarVozAlarma(activa) } }

    fun cambiarMinutos(minutos: Int) { viewModelScope.launch { preferencias.guardarMinutosRepeticion(minutos) } }

    fun guardarNombre(nombre: String) { viewModelScope.launch { preferencias.guardarNombrePersona(nombre) } }

    /**
     * Valida y guarda al familiar. [alTerminar] recibe el mensaje de error, o null si todo salió bien.
     * Si nombre y teléfono están vacíos, se quita al familiar.
     */
    fun guardarFamiliar(nombre: String, telefono: String, alTerminar: (String?) -> Unit) {
        val limpio = telefono.filter { it.isDigit() || it == '+' }
        val vacio = nombre.isBlank() && telefono.isBlank()
        if (!vacio && !limpio.matches(Regex("^\\+?\\d{8,15}$"))) {
            alTerminar("Escribe un teléfono válido, por ejemplo 5512345678")
            return
        }
        viewModelScope.launch {
            if (vacio) preferencias.guardarFamiliar("", "") else preferencias.guardarFamiliar(nombre, limpio)
            alTerminar(null)
        }
    }
}
