package com.modododia.app.alarme

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.modododia.app.data.AlarmeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Gerencia o agendamento de alarmes nativos no Android usando
 * `AlarmManager.setAlarmClock`. Garante que o celular do parceiro toque no
 * segundo exato, mesmo em Doze mode e com o app fechado.
 */
class DespertadorReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val deNome = intent.getStringExtra(EXTRA_DE_NOME) ?: "Seu par"
        val casalId = intent.getStringExtra(EXTRA_CASAL_ID).orEmpty()
        val alarmeId = intent.getStringExtra(EXTRA_ALARME_ID).orEmpty()

        // Toca o alarme (áudio + vibração + tela cheia).
        AlarmeService.tocar(context, deNome)

        // Marca o alarme como processado no Firestore.
        if (casalId.isNotEmpty() && alarmeId.isNotEmpty()) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            scope.launch {
                runCatching {
                    AlarmeRepository.marcarAlarmeProcessado(casalId, alarmeId)
                }
            }
        }
    }

    companion object {
        const val EXTRA_DE_NOME = "deNome"
        const val EXTRA_CASAL_ID = "casalId"
        const val EXTRA_ALARME_ID = "alarmeId"
        private const val REQUEST_CODE_BASE = 9922

        /** True se o app pode agendar alarmes exatos (Android 12+ pede permissão). */
        fun podeAgendarExato(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                ?: return false
            return am.canScheduleExactAlarms()
        }

        fun agendar(
            context: Context,
            triggerAtMillis: Long,
            deNome: String,
            casalId: String,
            alarmeId: String
        ) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val requestCode = REQUEST_CODE_BASE + (alarmeId.hashCode() and 0xFFFF)
            val intent = Intent(context, DespertadorReceiver::class.java).apply {
                putExtra(EXTRA_DE_NOME, deNome)
                putExtra(EXTRA_CASAL_ID, casalId)
                putExtra(EXTRA_ALARME_ID, alarmeId)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, pendingIntent)

            runCatching {
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
            }.onFailure {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            triggerAtMillis,
                            pendingIntent
                        )
                    } else {
                        alarmManager.setExact(
                            AlarmManager.RTC_WAKEUP,
                            triggerAtMillis,
                            pendingIntent
                        )
                    }
                }
            }
        }
    }
}
