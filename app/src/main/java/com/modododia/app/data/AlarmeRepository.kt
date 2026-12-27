package com.modododia.app.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * Alarme remoto (sem Cloud Functions / plano Spark).
 *
 * O remetente grava um documento em `casais/{casalId}/alarmes/{id}`.
 * O app do parceiro consulta periodicamente (WorkManager) e, quando está
 * aberto, escuta em tempo real para tocar o alarme assim que aparece um
 * documento não processado criado pelo par.
 */
object AlarmeRepository {

    private val alarmesJaTocados = mutableSetOf<String>()

    private fun db() = FirebaseFirestore.getInstance()

    suspend fun enviarAlarme(casalId: String, deUid: String, deNome: String): Boolean {
        if (casalId.isBlank() || deUid.isBlank()) return false
        val alarme = AlarmeFire(
            casalId = casalId,
            deUid = deUid,
            deNome = deNome.trim(),
            criadoEm = System.currentTimeMillis(),
            tipo = "ACORDA",
            processado = false
        )
        db().collection("casais")
            .document(casalId)
            .collection("alarmes")
            .add(alarme)
            .await()
        return true
    }

    /** Retorna alarmes não processados do casal, do mais recente para o mais antigo. */
    suspend fun obterAlarmesNaoProcessados(casalId: String): List<AlarmeFire> {
        val snap = db().collection("casais")
            .document(casalId)
            .collection("alarmes")
            .whereEqualTo("processado", false)
            .get()
            .await()
        return snap.documents.mapNotNull { doc ->
            val dados = doc.toObject(AlarmeFire::class.java) ?: return@mapNotNull null
            val alarme = dados.copy(id = doc.id)
            if (alarme.id in alarmesJaTocados) return@mapNotNull null
            alarme
        }.sortedByDescending { it.criadoEm }
    }

    /** Marca um alarme como processado para não tocar novamente. */
    suspend fun marcarAlarmeProcessado(casalId: String, alarmeId: String) {
        db().collection("casais")
            .document(casalId)
            .collection("alarmes")
            .document(alarmeId)
            .update("processado", true)
            .await()
    }

    /** Marca um alarme como já tocado localmente para evitar re-disparo. */
    fun marcarAlarmeTocado(alarmeId: String) {
        alarmesJaTocados.add(alarmeId)
    }

    /**
     * Observa alarmes não processados do casal. Chamada com o app aberto para
     * tocar imediatamente quando o parceiro dispara um alarme.
     */
    fun observarAlarmesNaoProcessados(
        casalId: String,
        meuUid: String,
        onNovoAlarme: (AlarmeFire) -> Unit
    ): com.google.firebase.firestore.ListenerRegistration? {
        if (casalId.isBlank()) return null
        return db().collection("casais")
            .document(casalId)
            .collection("alarmes")
            .whereEqualTo("processado", false)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                for (doc in snapshot.documentChanges) {
                    if (doc.type != com.google.firebase.firestore.DocumentChange.Type.ADDED) continue
                    val dados = doc.document.toObject(AlarmeFire::class.java) ?: continue
                    val alarme = dados.copy(id = doc.document.id)
                    // Só reage a alarmes criados pelo parceiro, não por si mesmo.
                    if (alarme.deUid == meuUid) continue
                    // Evita re-disparar alarmes que já foram tocados/parados.
                    if (alarme.id in alarmesJaTocados) continue
                    alarmesJaTocados.add(alarme.id)
                    onNovoAlarme(alarme)
                }
            }
    }
}
