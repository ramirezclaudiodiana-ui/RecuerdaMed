package com.recuerdamed.ui.sesion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun SesionScreen(
    vm: SesionViewModel,
    onGoogle: () -> Unit,
    onContinuarSinCuenta: () -> Unit
) {
    val ui by vm.ui.collectAsState()
    var modoRegistro by remember { mutableStateOf(false) }
    var correo by remember { mutableStateOf("") }
    var contrasena by remember { mutableStateOf("") }

    val botonAncho = Modifier.fillMaxWidth().heightIn(min = 56.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            if (modoRegistro) "Crear cuenta" else "Iniciar sesión",
            style = MaterialTheme.typography.headlineMedium
        )
        Text("Es opcional. Con una cuenta puedes respaldar tus medicinas.")

        if (ui.correoUsuario != null) {
            Text("Sesión iniciada como ${ui.correoUsuario}", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { vm.cerrarSesion() }, modifier = botonAncho) { Text("Cerrar sesión") }
        } else {
            OutlinedButton(onClick = onGoogle, enabled = !ui.cargando, modifier = botonAncho) {
                Text(if (modoRegistro) "Registrarme con Google" else "Continuar con Google")
            }
            Text("o con tu correo")

            OutlinedTextField(
                value = correo,
                onValueChange = { correo = it },
                label = { Text("Correo") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = contrasena,
                onValueChange = { contrasena = it },
                label = { Text("Contraseña") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    if (modoRegistro) vm.registrar(correo, contrasena) else vm.iniciar(correo, contrasena)
                },
                enabled = !ui.cargando,
                modifier = botonAncho
            ) { Text(if (modoRegistro) "Crear cuenta" else "Entrar") }

            if (!modoRegistro) {
                TextButton(onClick = { vm.recuperar(correo) }) { Text("¿Olvidaste tu contraseña?") }
            }
            TextButton(onClick = { modoRegistro = !modoRegistro }) {
                Text(if (modoRegistro) "Ya tengo una cuenta" else "¿No tienes cuenta? Crear cuenta")
            }
        }

        if (ui.cargando) CircularProgressIndicator()

        ui.mensaje?.let {
            Text(
                it,
                color = if (ui.esError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }

        FilledTonalButton(onClick = onContinuarSinCuenta, modifier = botonAncho) {
            Text("Continuar sin cuenta")
        }
    }
}