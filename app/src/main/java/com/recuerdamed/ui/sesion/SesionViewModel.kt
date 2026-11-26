package com.recuerdamed.ui.sesion

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.recuerdamed.data.auth.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SesionUi(
    val correoUsuario: String? = null,   // null = no hay sesión iniciada
    val cargando: Boolean = false,
    val mensaje: String? = null,
    val esError: Boolean = false
)

class SesionViewModel(
    private val repo: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _ui = MutableStateFlow(SesionUi(correoUsuario = repo.usuarioActual?.email))
    val ui: StateFlow<SesionUi> = _ui.asStateFlow()

    fun iniciar(correo: String, contrasena: String) {
        val problema = validar(correo, contrasena, minimo = 1)
        if (problema != null) return mostrarError(problema)
        ejecutar("Sesión iniciada") { repo.iniciarConCorreo(correo.trim(), contrasena) }
    }

    fun registrar(correo: String, contrasena: String) {
        val problema = validar(correo, contrasena, minimo = 8)
        if (problema != null) return mostrarError(problema)
        ejecutar("Cuenta creada") { repo.registrarConCorreo(correo.trim(), contrasena) }
    }

    fun iniciarConGoogle(idToken: String) {
        ejecutar("Sesión iniciada con Google") { repo.iniciarConGoogle(idToken) }
    }

    /** La Activity llama a esto si el selector de Google falla o se cancela. */
    fun alFallarGoogle(e: Throwable) = mostrarError(traducir(e))

    fun recuperar(correo: String) {
        if (!correo.contains("@")) return mostrarError("Escribe tu correo para enviarte el enlace.")
        ejecutar("Te enviamos un correo para cambiar tu contraseña (revisa también spam).") {
            repo.enviarRecuperacion(correo.trim())
        }
    }

    fun cerrarSesion() {
        repo.cerrarSesion()
        _ui.value = SesionUi(mensaje = "Sesión cerrada")
    }

    // ---------- Auxiliares ----------

    private fun validar(correo: String, contrasena: String, minimo: Int): String? = when {
        !correo.contains("@") -> "Escribe un correo válido."
        contrasena.length < minimo -> "La contraseña debe tener al menos $minimo caracteres."
        else -> null
    }

    private fun mostrarError(texto: String) {
        _ui.update { it.copy(cargando = false, mensaje = texto, esError = true) }
    }

    private fun ejecutar(exito: String, accion: suspend () -> Unit) {
        viewModelScope.launch {
            _ui.update { it.copy(cargando = true, mensaje = null) }
            try {
                accion()
                _ui.update {
                    it.copy(
                        cargando = false,
                        correoUsuario = repo.usuarioActual?.email,
                        mensaje = exito,
                        esError = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                mostrarError(traducir(e))
            }
        }
    }

    private fun traducir(e: Throwable): String = when (e) {
        is FirebaseAuthWeakPasswordException -> "La contraseña es muy débil."
        is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo."
        is FirebaseAuthInvalidCredentialsException,
        is FirebaseAuthInvalidUserException -> "Correo o contraseña incorrectos."
        is FirebaseNetworkException -> "Sin conexión a internet."
        is GetCredentialCancellationException -> "Cancelaste el acceso con Google."
        is NoCredentialException -> "No hay una cuenta de Google disponible. Detalle: ${e.message}"
        else -> "No se pudo completar (${e::class.java.simpleName}): ${e.message}"
    }
}