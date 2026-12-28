package com.modododia.app.data

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Despertador remoto (plano Spark, sem Cloud Functions).
 *
 * O remetente grava um documento em `casais/{casalId}/alarmes/{id}` com o
 * horário escolhido (`dataHoraMillis`). O app do parceiro, quando aberto ou na
 * checagem periódica, agenda um despertador nativo do Android
 * (`AlarmManager.setAlarmClock`), que toca no segundo exato mesmo em Doze mode.
 */
object AlarmeRepository {

    private val idsAgendados = mutableSetOf<String>()

    private const val PREFS = "alarme_despertador"
    private const val KEY_IDS = "ids_agendados"

    private fun db() = FirebaseFirestore.getInstance()

    /** Agenda um despertador para o parceiro no horário escolhido. */
    suspend fun agendarAlarme(
        casalId: String,
        deUid: String,
        deNome: String,
        dataHoraMillis: Long,
        hora: Int,
        minuto: Int
    ): Boolean {
        if (casalId.isBlank() || deUid.isBlank()) return false
        val alarme = AlarmeFire(
            casalId = casalId,
            deUid = deUid,
            deNome = deNome.trim(),
            criadoEm = System.currentTimeMillis(),
            tipo = "ACORDA",
            processado = false,
            dataHoraMillis = dataHoraMillis,
            hora = hora,
            minuto = minuto
        )
        db().collection("casais")
            .document(casalId)
            .collection("alarmes")
            .add(alarme)
            .await()
        return true
    }

    /** Alarmes do casal que ainda não foram tocados nem expiraram. */
    suspend fun obterAlarmesPendentes(casalId: String): List<AlarmeFire> {
        val snap = db().collection("casais")
            .document(casalId)
            .collection("alarmes")
            .whereEqualTo("processado", false)
            .get()
            .await()
        val agora = System.currentTimeMillis()
        return snap.documents.mapNotNull { doc ->
            val dados = doc.toObject(AlarmeFire::class.java) ?: return@mapNotNull null
            val alarme = dados.copy(id = doc.id)
            // Ignora alarmes já passados (mais de 5 minutos) ou já processados localmente.
            if (alarme.dataHoraMillis <= 0L) return@mapNotNull null
            if (alarme.dataHoraMillis + 5 * 60 * 1000L < agora) return@mapNotNull null
            if (alarme.id in idsAgendados) return@mapNotNull null
            alarme
        }.sortedBy { it.dataHoraMillis }
    }

    /** Marca um alarme como processado no Firestore. */
    suspend fun marcarAlarmeProcessado(casalId: String, alarmeId: String) {
        db().collection("casais")
            .document(casalId)
            .collection("alarmes")
            .document(alarmeId)
            .update("processado", true)
            .await()
    }

    /** Salva localmente o id do alarme já agendado para não agendar duas vezes. */
    fun marcarAlarmeAgendado(context: Context, alarmeId: String) {
        idsAgendados.add(alarmeId)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val atual = prefs.getStringSet(KEY_IDS, emptySet()) ?: emptySet()
        prefs.edit().putStringSet(KEY_IDS, atual + alarmeId).apply()
    }

    fun carregarIdsAgendados(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val atual = prefs.getStringSet(KEY_IDS, emptySet()) ?: emptySet()
        idsAgendados.addAll(atual)
    }

    fun limparIdsAgendados(context: Context) {
        idsAgendados.clear()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /**
     * Observa alarmes não processados do casal. Chamada com o app aberto para
     * agendar imediatamente quando o parceiro cria um despertador.
     */
    fun observarAlarmesNaoProcessados(
        context: Context,
        casalId: String,
        meuUid: String,
        onNovoAlarme: (AlarmeFire) -> Unit
    ): com.google.firebase.firestore.ListenerRegistration? {
        if (casalId.isBlank()) return null
        carregarIdsAgendados(context)
        return db().collection("casais")
            .document(casalId)
            .collection("alarmes")
            .whereEqualTo("processado", false)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val agora = System.currentTimeMillis()
                for (doc in snapshot.documentChanges) {
                    if (doc.type != com.google.firebase.firestore.DocumentChange.Type.ADDED) continue
                    val dados = doc.document.toObject(AlarmeFire::class.java) ?: continue
                    val alarme = dados.copy(id = doc.document.id)
                    // Só reage a alarmes criados pelo parceiro, não por si mesmo.
                    if (alarme.deUid == meuUid) continue
                    if (alarme.dataHoraMillis <= 0L) continue
                    if (alarme.dataHoraMillis + 5 * 60 * 1000L < agora) continue
                    if (alarme.id in idsAgendados) continue
                    onNovoAlarme(alarme)
                }
            }
    }
}
