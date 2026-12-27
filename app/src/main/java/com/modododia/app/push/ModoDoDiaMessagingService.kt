package com.modododia.app.push

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.modododia.app.EstadoDia
import com.modododia.app.alarme.AlarmeService
import com.modododia.app.data.CacheParceiro
import com.modododia.app.data.EstiloAvatar
import com.modododia.app.data.PreferenciasRepository
import com.modododia.app.widget.CoupleWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class ModoDoDiaMessagingService : FirebaseMessagingService() {

    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Salva o token FCM em usuarios/{uid}.fcmToken (a Cloud Function lê daí). */
    override fun onNewToken(token: String) {
        escopo.launch {
            try {
                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@launch
                FirebaseFirestore.getInstance()
                    .collection("usuarios")
                    .document(uid)
                    .set(mapOf("fcmToken" to token), SetOptions.merge())
                    .await()
            } catch (_: Exception) {
                // silencioso: token será reenviado na próxima abertura do app
            }
        }
    }

    /** Mensagens de dados (data-only) enviadas pela Cloud Function. */
    override fun onMessageReceived(mensagem: RemoteMessage) {
        val dados = mensagem.data
        val estilo = EstiloAvatar.fromString(dados["estilo"])
        val estado = dados["estado"]

        when (dados["tipo"]) {
            "status" -> {
                val nota = dados["nota"] ?: ""
                val nome = dados["nome"] ?: ""
                val tituloPadrao = "${nome.ifBlank { Notificacoes.pronomeSujeito(estilo) }} atualizou 💞"
                Notificacoes.mostrar(
                    context = this,
                    titulo = dados["titulo"] ?: tituloPadrao,
                    corpo = dados["corpo"] ?: "",
                    estado = estado,
                    estilo = estilo
                )
                escopo.launch {
                    if (!estado.isNullOrBlank()) {
                        PreferenciasRepository.salvarCacheParceiro(
                            applicationContext,
                            CacheParceiro(
                                estado = estado,
                                nota = nota,
                                atualizadoEm = System.currentTimeMillis(),
                                nome = nome,
                                estilo = estilo.name
                            )
                        )
                        CoupleWidget.atualizar(applicationContext)
                    } else {
                        CoupleWidget.sincronizar(applicationContext)
                    }
                }
            }
            "tarefa" -> {
                val posse = Notificacoes.pronomePosse(estilo)
                Notificacoes.mostrar(
                    context = this,
                    titulo = dados["titulo"] ?: "Nova tarefa $posse 💞",
                    corpo = dados["corpo"] ?: "",
                    id = Notificacoes.ID_TAREFA,
                    estado = estado ?: EstadoDia.TAGARELA.name,
                    estilo = estilo
                )
                escopo.launch { CoupleWidget.sincronizar(applicationContext) }
            }
            "alarme" -> {
                // Alarme remoto: toca o áudio mesmo com o app fechado/bloqueado.
                AlarmeService.tocar(applicationContext, dados["deNome"] ?: dados["nome"] ?: "")
            }
        }
    }
}
