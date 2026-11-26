package com.recuerdamed.ui.sesion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.recuerdamed.R
import com.recuerdamed.data.auth.GoogleIdTokenProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class SesionActivity : ComponentActivity() {

    private val vm: SesionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SesionScreen(
                        vm = vm,
                        onGoogle = { iniciarConGoogle() },
                        onContinuarSinCuenta = { finish() }
                    )
                }
            }
        }
    }

    private fun iniciarConGoogle() {
        lifecycleScope.launch {
            try {
                val webClientId = getString(R.string.default_web_client_id)
                val token = GoogleIdTokenProvider(webClientId).obtener(this@SesionActivity)
                vm.iniciarConGoogle(token)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                vm.alFallarGoogle(e)
            }
        }
    }
}