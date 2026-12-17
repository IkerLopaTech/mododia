package com.modododia.app.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.modododia.app.EstadoDia
import com.modododia.app.MainActivity
import com.modododia.app.R
import com.modododia.app.data.EstiloAvatar
import com.modododia.app.util.avatarEstado

object Notificacoes {

    const val CANAL = "modododia_geral"

    /** Ids fixos: uma notificação de status e uma de tarefa (não empilham). */
    const val ID_STATUS = 1001
    const val ID_TAREFA = 1002
    const val ID_COMBINADA = 1003 // Para quando status + tarefa mudam juntos

    fun criarCanal(context: Context) {
        val canal = NotificationChannel(
            CANAL,
            "Atualizações do casal",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Status e tarefas do seu par"
        }
        context.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(canal)
    }

    fun temPermissao(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Notificação combinada: quando o parceiro muda o humor E cria uma tarefa.
     */
    fun mostrarStatusComTarefa(
        context: Context,
        estado: String,
        nota: String,
        titularesTarefas: List<String>,
        estilo: EstiloAvatar = EstiloAvatar.MULHER,
        nomeParceiro: String = ""
    ) {
        if (!temPermissao(context)) return

        val sujeito = nomeParceiro.ifBlank { pronomeSujeito(estilo) }
        val verboPronome = pronomeSujeito(estilo)
        val rotulo = rotuloEstado(estado)
        val corpo = buildString {
            if (rotulo.isNotEmpty()) {
                append("$verboPronome mudou para $rotulo")
                if (nota.isNotBlank()) append(" — \"$nota\"")
            }
            if (titularesTarefas.isNotEmpty()) {
                if (rotulo.isNotEmpty()) append("\n")
                append("Tarefas novas:")
                titularesTarefas.forEach { titulo ->
                    append("\n• $titulo")
                }
            }
        }

        val abrirApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val toque = PendingIntent.getActivity(
            context,
            ID_COMBINADA,
            abrirApp,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$sujeito atualizou 💞")
            .setContentText(corpo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(corpo))
            .setContentIntent(toque)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        carregarIconeAvatar(context, estado, estilo)?.let { builder.setLargeIcon(it) }

        NotificationManagerCompat.from(context).notify(ID_COMBINADA, builder.build())
    }

    fun mostrar(
        context: Context,
        titulo: String,
        corpo: String,
        id: Int = ID_STATUS,
        estado: String? = null,
        estilo: EstiloAvatar? = null
    ) {
        if (!temPermissao(context)) return

        val abrirApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val toque = PendingIntent.getActivity(
            context,
            id,
            abrirApp,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(titulo)
            .setContentText(corpo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(corpo))
            .setContentIntent(toque)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        if (estilo != null) {
            carregarIconeAvatar(context, estado, estilo)?.let { builder.setLargeIcon(it) }
        }

        NotificationManagerCompat.from(context).notify(id, builder.build())
    }

    fun pronomeSujeito(estilo: EstiloAvatar): String =
        if (estilo == EstiloAvatar.HOMEM) "Ele" else "Ela"

    fun pronomePosse(estilo: EstiloAvatar): String =
        if (estilo == EstiloAvatar.HOMEM) "dele" else "dela"

    fun rotuloEstado(estado: String): String = when (estado) {
        "NAO_SILABICO" -> "Não silábico 🔇"
        "MONOSSILABICO" -> "Monossilábico 💬"
        "TAGARELA" -> "Tagarela 🗣️"
        else -> ""
    }

    private fun carregarIconeAvatar(
        context: Context,
        estadoStr: String?,
        estilo: EstiloAvatar
    ): Bitmap? {
        val estado = when (estadoStr) {
            "NAO_SILABICO" -> EstadoDia.NAO_SILABICO
            "MONOSSILABICO" -> EstadoDia.MONOSSILABICO
            "TAGARELA" -> EstadoDia.TAGARELA
            else -> EstadoDia.TAGARELA
        }
        return runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, avatarEstado(estado, estilo))
                ?: return@runCatching null
            Bitmap.createScaledBitmap(raw, 128, 128, true)
        }.getOrNull()
    }
}
