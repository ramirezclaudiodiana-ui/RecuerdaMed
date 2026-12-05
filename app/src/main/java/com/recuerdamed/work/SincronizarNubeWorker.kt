package com.recuerdamed.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.recuerdamed.RecuerdaMedApp
import com.recuerdamed.data.cloud.SincronizadorNube
import java.util.concurrent.TimeUnit

/**
 * Sube a la nube lo pendiente y baja lo nuevo. Solo corre cuando hay internet:
 * si se pide sin conexión, WorkManager la deja en cola y la ejecuta solo al reconectar.
 */
class SincronizarNubeWorker(contexto: Context, parametros: WorkerParameters) :
    CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val app = applicationContext as RecuerdaMedApp
        return when (SincronizadorNube(app).sincronizar()) {
            SincronizadorNube.Resultado.OK, SincronizadorNube.Resultado.SIN_SESION -> Result.success()
            SincronizadorNube.Resultado.ERROR -> Result.retry()   // se reintenta con espera creciente
        }
    }

    companion object {
        private const val NOMBRE = "sincronizar_nube"

        /** Seguro llamarlo muchas veces: siempre queda un solo trabajo en cola. */
        fun pedir(contexto: Context) {
            val pedido = OneTimeWorkRequestBuilder<SincronizarNubeWorker>()
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(contexto.applicationContext)
                .enqueueUniqueWork(NOMBRE, ExistingWorkPolicy.REPLACE, pedido)
        }
    }
}
