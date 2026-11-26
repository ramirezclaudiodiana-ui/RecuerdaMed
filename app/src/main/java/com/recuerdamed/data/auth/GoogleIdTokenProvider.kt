package com.recuerdamed.data.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

class GoogleIdTokenProvider(private val webClientId: String) {

    /** [activityContext] debe ser una Activity (el selector se dibuja encima de ella). */
    suspend fun obtener(activityContext: Context): String {
        val opcion = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)   // false = muestra todas las cuentas (sirve para registrarse)
            .setServerClientId(webClientId)
            .build()

        val peticion = GetCredentialRequest.Builder()
            .addCredentialOption(opcion)
            .build()

        val resultado = CredentialManager.create(activityContext)
            .getCredential(activityContext, peticion)

        val credencial = resultado.credential
        if (credencial is CustomCredential &&
            credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return GoogleIdTokenCredential.createFrom(credencial.data).idToken
        }
        error("La credencial recibida no es de Google")
    }
}