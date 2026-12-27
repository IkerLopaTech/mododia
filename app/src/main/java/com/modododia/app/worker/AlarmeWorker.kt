package com.modododia.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.modododia.app.alarme.AlarmeService
import com.modododia.app.data.AlarmeRepository
import com.modododia.app.data.CasalRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Worker periódico (sem Cloud Functions) que consulta se existem alarmes
 * remotos não processados para o casal. Quando encontra um criado pelo
 * parceiro, toca o áudio localmente via `AlarmeService` e marca como
 * processado.
 *
 * Agendado em `ModoDoDiaApp` com intervalo de 15 minutos (mínimo do
 * WorkManager periódico). Funciona com o app fechado desde que o
 * dispositivo não esteja em restrições severas de bateria.
 */
class AlarmeWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override suspend fun doWork(): ListenableWorker.Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return ListenableWorker.Result.failure()
        val casalId = CasalRepository.obterCasalId(applicationContext) ?: return ListenableWorker.Result.success()

        val alarmes = runCatching {
            AlarmeRepository.obterAlarmesNaoProcessados(casalId)
        }.getOrDefault(emptyList())

        // Filtra apenas alarmes criados pelo parceiro (não pelo próprio usuário)
        val naoMeus = alarmes.filter { it.deUid != uid && !it.processado }
        if (naoMeus.isEmpty()) return ListenableWorker.Result.success()

        // Toca o alarme mais recente.
        val maisRecente = naoMeus.maxByOrNull { it.criadoEm } ?: return ListenableWorker.Result.success()

        // Inicia o serviço de primeiro plano para tocar o áudio mesmo com app fechado.
        AlarmeService.tocar(applicationContext, maisRecente.deNome)

        // Marca como tocado localmente e processado no Firestore.
        AlarmeRepository.marcarAlarmeTocado(maisRecente.id)
        runCatching {
            AlarmeRepository.marcarAlarmeProcessado(casalId, maisRecente.id)
        }

        return ListenableWorker.Result.success()
    }

    companion object {
        private const val WORKER_TAG = "AlarmeWorker"
        private const val INTERVALO_MINUTOS = 15L

        fun agendar(context: Context) {
            val request = PeriodicWorkRequestBuilder<AlarmeWorker>(
                INTERVALO_MINUTOS,
                java.util.concurrent.TimeUnit.MINUTES
            )
                .addTag(WORKER_TAG)
                .build()
            androidx.work.WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORKER_TAG, androidx.work.ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
