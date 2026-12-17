package com.modododia.app.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.modododia.app.monitor.MonitorParceiro
import java.util.concurrent.TimeUnit

/**
 * Checagem periódica em segundo plano (mínimo do sistema: 15 min).
 *
 * Atualiza o widget com o status do par e, se o humor ou a mensagem mudaram,
 * dispara uma notificação. Funciona sem servidor (plano Spark), sem depender
 * de push.
 */
class WidgetRefreshWorker(
    contexto: Context,
    params: WorkerParameters
) : CoroutineWorker(contexto, params) {

    override suspend fun doWork(): Result {
        return try {
            MonitorParceiro.verificar(applicationContext, notificar = true)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val NOME_TRABALHO = "widget_refresh"

        fun agendar(context: Context) {
            val restricoes = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NOME_TRABALHO,
                ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<WidgetRefreshWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(restricoes)
                    .build()
            )
        }
    }
}
