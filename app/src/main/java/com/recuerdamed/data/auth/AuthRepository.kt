package com.recuerdamed.data.auth

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AuthRepository(private val auth: FirebaseAuth = FirebaseAuth.getInstance()) {

    val usuarioActual: FirebaseUser? get() = auth.currentUser

    suspend fun registrarConCorreo(correo: String, contrasena: String) {
        auth.createUserWithEmailAndPassword(correo, contrasena).esperar()
    }

    suspend fun iniciarConCorreo(correo: String, contrasena: String) {
        auth.signInWithEmailAndPassword(correo, contrasena).esperar()
    }

    /** [idToken] es el token que entrega el selector de cuentas de Google. */
    suspend fun iniciarConGoogle(idToken: String) {
        val credencial = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credencial).esperar()
    }

    suspend fun enviarRecuperacion(correo: String) {
        auth.sendPasswordResetEmail(correo).esperar()
    }

    fun cerrarSesion() = auth.signOut()
}

/** Convierte un Task de Google en una función suspend (así no hace falta otra librería). */
private suspend fun <T> Task<T>.esperar(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}