package com.modododia.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.auth.FirebaseAuth
import com.modododia.app.MainActivity
import com.modododia.app.R
import com.modododia.app.data.CasalRepository
import com.modododia.app.data.LocalizacaoRepository
import com.modododia.app.data.RastreioPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LocationForegroundService : Service() {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + job)
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private var nomeParceiro: String = ""

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                val location = locationResult.lastLocation ?: return
                android.util.Log.i("LocationService", "Nova localização: ${location.latitude}, ${location.longitude}")
                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
                
                scope.launch {
                    if (!RastreioPrefs.ativo(applicationContext)) return@launch
                    val casalId = CasalRepository.obterCasalId(applicationContext) ?: return@launch
                    LocalizacaoRepository.salvarLocalizacao(
                        casalId = casalId,
                        uid = uid,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        compartilhando = true
                    )
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        android.util.Log.i("LocationService", "onStartCommand action=$action")
        if (action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        // Se o sistema reiniciar o serviço depois de o usuário ter desligado o
        // rastreio (ou despareado), não volta a compartilhar localização.
        if (!RastreioPrefs.ativo(applicationContext)) {
            stopSelf()
            return START_NOT_STICKY
        }

        intent?.getStringExtra(EXTRA_NOME_PARCEIRO)?.trim()?.let { nome ->
            if (nome.isNotEmpty()) nomeParceiro = nome
        }

        startForegroundServiceWithNotification()
        startLocationUpdates()
        return START_STICKY
    }

    private fun startForegroundServiceWithNotification() {
        val channelId = "modododia_location"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Rastreamento de Localização",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notificação ativa enquanto o rastreamento de localização estiver ligado."
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }

        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val nomeExibicao = nomeParceiro.ifBlank { "seu par" }
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Modo do Dia • Rastreio Ativo")
            .setContentText("Compartilhando sua localização em tempo real com $nomeExibicao 💞")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startLocationUpdates() {
        android.util.Log.i("LocationService", "Solicitando atualizações de localização")
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 30_000L)
            .setMinUpdateIntervalMillis(15_000L)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            ).addOnSuccessListener {
                android.util.Log.i("LocationService", "Atualizações de localização registradas")
            }.addOnFailureListener { e ->
                android.util.Log.w("LocationService", "Falha ao solicitar atualizações de localização", e)
            }
        } catch (e: SecurityException) {
            // Permissão negada ou não concedida
            android.util.Log.w("LocationService", "Sem permissão para atualizações de localização", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopForeground(STOP_FOREGROUND_REMOVE)
        fusedLocationClient.removeLocationUpdates(locationCallback)
        job.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 2001
        private const val EXTRA_NOME_PARCEIRO = "nomeParceiro"
        const val ACTION_START = "ACTION_START_LOCATION"
        const val ACTION_STOP = "ACTION_STOP_LOCATION"

        fun startService(context: Context, nomeParceiro: String = "") {
            val intent = Intent(context, LocationForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_NOME_PARCEIRO, nomeParceiro)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            // stopService() funciona também com o app em segundo plano; iniciar
            // o serviço só para enviar ACTION_STOP poderia lançar exceção.
            context.stopService(Intent(context, LocationForegroundService::class.java))
        }
    }
}
