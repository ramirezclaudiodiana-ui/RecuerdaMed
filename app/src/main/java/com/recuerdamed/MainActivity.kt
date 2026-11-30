package com.recuerdamed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.recuerdamed.alarm.ManejadorAlertas
import com.recuerdamed.ui.RecuerdaMedRoot
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Regenera tomas y reprograma alarmas al abrir la app (sección 9 del documento)
        lifecycleScope.launch {
            ManejadorAlertas(this@MainActivity).reprogramarTodo()
        }

        setContent { RecuerdaMedRoot() }
    }
}
