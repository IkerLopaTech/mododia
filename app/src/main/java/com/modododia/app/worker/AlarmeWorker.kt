package com.modododia.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.modododia.app.alarme.DespertadorReceiver
import com.modododia.app.data.AlarmeRepository
import com.modododia.app.data.CasalRepository
import java.util.concurrent.TimeUnit

/**
 * Worker periódico (plano Spark) que busca despertadores pendentes agendados
 * pelo parceiro e os registra no AlarmManager nativo do Android. Assim o
 * alarme toca no segundo exato, mesmo com o app fechado ou em Doze mode.
 */
class AlarmeWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): ListenableWorker.Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return ListenableWorker.Result.failure()
        val casalId = CasalRepository.obterCasalId(applicationContext) ?: return ListenableWorker.Result.success()

        AlarmeRepository.carregarIdsAgendados(applicationContext)

        val alarmes = runCatching {
            AlarmeRepository.obterAlarmesPendentes(casalId)
        }.getOrDefault(emptyList())

        for (alarme in alarmes) {
            // Só agenda despertadores criados pelo parceiro (não pelo próprio usuário).
            if (alarme.deUid == uid) continue
            DespertadorReceiver.agendar(
                context = applicationContext,
                triggerAtMillis = alarme.dataHoraMillis,
                deNome = alarme.deNome,
                casalId = casalId,
                alarmeId = alarme.id
            )
            AlarmeRepository.marcarAlarmeAgendado(applicationContext, alarme.id)
        }

        return ListenableWorker.Result.success()
    }

    companion object {
        private const val WORKER_TAG = "AlarmeWorker"
        private const val INTERVALO_MINUTOS = 15L

        fun agendar(context: Context) {
            val request = PeriodicWorkRequestBuilder<AlarmeWorker>(
                INTERVALO_MINUTOS,
                TimeUnit.MINUTES
            )
                .addTag(WORKER_TAG)
                .build()
            androidx.work.WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    WORKER_TAG,
                    androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
        }
    }
}
