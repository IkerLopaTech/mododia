package com.modododia.app.alarme

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.modododia.app.R
import com.modododia.app.push.Notificacoes
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Toca o alarme remoto em loop (áudio + vibração) com o app fechado ou a tela
 * bloqueada. A notificação em primeiro plano traz a ação "Já acordei".
 */
class AlarmeService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val handler = Handler(Looper.getMainLooper())
    private val pararAutomaticamente = Runnable { pararTudo() }
    private var tocando = false

    override fun onCreate() {
        super.onCreate()
        Notificacoes.criarCanal(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOCAR -> iniciarOuAtualizar(intent.getStringExtra(EXTRA_DE_NOME).orEmpty())
            ACTION_PARAR -> pararTudo()
            null -> pararTudo()
        }
        return START_NOT_STICKY
    }

    private fun iniciarOuAtualizar(deNome: String) {
        val notificacao = Notificacoes.notificacaoAlarme(this, deNome)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                Notificacoes.ID_ALARME,
                notificacao,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(Notificacoes.ID_ALARME, notificacao)
        }

        if (!tocando) {
            tocando = true
            ativo.value = true
            adquirirWakeLock()
            iniciarAudio()
            iniciarVibracao()
            handler.removeCallbacks(pararAutomaticamente)
            handler.postDelayed(pararAutomaticamente, DURACAO_MAXIMA_MS)
        }
    }

    private fun iniciarAudio() {
        solicitarFocoAudio()
        runCatching {
            val atributos = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val mp = MediaPlayer.create(
                this,
                R.raw.acorda_monark,
                atributos,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )
            if (mp == null) {
                android.util.Log.w("AlarmeService", "Não foi possível carregar o áudio do alarme")
                return
            }
            mp.isLooping = true
            mp.start()
            mediaPlayer = mp
        }.onFailure {
            android.util.Log.w("AlarmeService", "Falha ao tocar o áudio do alarme", it)
        }
    }

    private fun iniciarVibracao() {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        vibrator = vib

        val padrao = longArrayOf(0L, 800L, 600L)
        val efeito = VibrationEffect.createWaveform(padrao, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val atributos = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_ALARM)
                .build()
            vib.vibrate(efeito, atributos)
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(efeito)
        }
    }

    private fun solicitarFocoAudio() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val atributos = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val requisicao = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(atributos)
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(false)
            .build()
        audioFocusRequest = requisicao
        am.requestAudioFocus(requisicao)
    }

    private fun abandonarFocoAudio() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        audioFocusRequest = null
    }

    private fun adquirirWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ModoDoDia:Alarme").apply {
            setReferenceCounted(false)
            acquire(DURACAO_MAXIMA_MS + 5_000L)
        }
    }

    private fun pararTudo() {
        handler.removeCallbacks(pararAutomaticamente)
        liberarRecursos()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun liberarRecursos() {
        tocando = false
        ativo.value = false
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        abandonarFocoAudio()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        handler.removeCallbacks(pararAutomaticamente)
        liberarRecursos()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_TOCAR = "com.modododia.app.action.TOCAR_ALARME"
        const val ACTION_PARAR = "com.modododia.app.action.PARAR_ALARME"
        const val EXTRA_DE_NOME = "deNome"
        private const val DURACAO_MAXIMA_MS = 5 * 60 * 1000L

        /** True enquanto o alarme está tocando (a tela cheia observa para se fechar). */
        val ativo = MutableStateFlow(false)

        fun tocar(context: Context, deNome: String) {
            val intent = Intent(context, AlarmeService::class.java).apply {
                action = ACTION_TOCAR
                putExtra(EXTRA_DE_NOME, deNome)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        /**
         * Para o alarme de forma robusta: tenta enviar ACTION_PARAR via startService
         * e, se o serviço não estiver rodando, chama stopService diretamente.
         */
        fun parar(context: Context) {
            val intentParar = Intent(context, AlarmeService::class.java).apply {
                action = ACTION_PARAR
            }
            // Tenta entregar o intent de parada (funciona se o serviço estiver rodando)
            runCatching { ContextCompat.startForegroundService(context, intentParar) }
            // Garante que o serviço seja encerrado mesmo se o intent não for entregue
            runCatching { context.stopService(Intent(context, AlarmeService::class.java)) }
        }
    }
}
