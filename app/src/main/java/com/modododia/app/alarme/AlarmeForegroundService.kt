package com.modododia.app.alarme

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.modododia.app.ModoDoDiaApp
import com.modododia.app.R
import com.modododia.app.data.AlarmeRepository
import com.modododia.app.data.CasalRepository
import com.modododia.app.ui.HomeScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground Service que escuta alarmes do parceiro em tempo real via Firestore.
 * Mantém o app "vivo" em segundo plano para tocar o alarme instantaneamente
 * quando o parceiro dispara, mesmo com o app fechado.
 *
 * Funciona no plano Spark (sem Cloud Functions / FCM push).
 */
class AlarmeForegroundService : Service() {

    private var listener: com.google.firebase.firestore.ListenerRegistration? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var casalId: String = ""
    private var uid: String = ""

    override fun onCreate() {
        super.onCreate()
        criarCanalNotificacao()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val cid = intent.getStringExtra(EXTRA_CASAL_ID) ?: ""
                val u = intent.getStringExtra(EXTRA_UID) ?: FirebaseAuth.getInstance().currentUser?.uid ?: ""
                if (cid.isNotBlank() && u.isNotBlank()) {
                    casalId = cid
                    uid = u
                    iniciarForeground()
                    iniciarListener()
                }
            }
            ACTION_STOP -> {
                pararTudo()
            }
        }
        return START_STICKY
    }

    private fun iniciarForeground() {
        val notificacao = criarNotificacao()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notificacao,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notificacao)
        }
    }

    private fun iniciarListener() {
        listener?.remove()
        listener = AlarmeRepository.observarAlarmesNaoProcessados(casalId, uid) { alarme ->
            scope.launch {
                AlarmeService.tocar(applicationContext, alarme.deNome)
                AlarmeRepository.marcarAlarmeTocado(alarme.id)
                runCatching { AlarmeRepository.marcarAlarmeProcessado(casalId, alarme.id) }
            }
        }
    }

    private fun pararTudo() {
        listener?.remove()
        listener = null
        scope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        listener?.remove()
        listener = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun criarCanalNotificacao() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CANAL_FOREGROUND,
                "Monitoramento de alarmes",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantém o app ativo para receber alarmes do parceiro"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun criarNotificacao(): Notification {
        val abrirApp = Intent(this, Class.forName("com.modododia.app.MainActivity")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, abrirApp,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CANAL_FOREGROUND)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Modo do Dia")
            .setContentText("Aguardando alarmes do parceiro")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.modododia.app.action.START_ALARM_FOREGROUND"
        const val ACTION_STOP = "com.modododia.app.action.STOP_ALARM_FOREGROUND"
        const val EXTRA_CASAL_ID = "casalId"
        const val EXTRA_UID = "uid"
        private const val NOTIFICATION_ID = 4001
        private const val CANAL_FOREGROUND = "modododia_alarme_foreground"

        fun iniciar(context: Context, casalId: String, uid: String) {
            val intent = Intent(context, AlarmeForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CASAL_ID, casalId)
                putExtra(EXTRA_UID, uid)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun parar(context: Context) {
            val intent = Intent(context, AlarmeForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
