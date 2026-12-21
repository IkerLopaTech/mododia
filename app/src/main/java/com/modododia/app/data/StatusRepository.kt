package com.modododia.app.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object StatusRepository {

    private fun db() = FirebaseFirestore.getInstance()

    private fun chaveDia(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("America/Sao_Paulo")
        return sdf.format(java.util.Date())
    }

    /** Chave do dia atual (fuso de Brasília), usada também pelo monitor. */
    fun chaveDiaHoje(): String = chaveDia()

    suspend fun salvarStatus(casalId: String, uid: String, estado: String, nota: String) {
        if (casalId.isBlank() || uid.isBlank()) return
        val hoje = chaveDia()
        db().collection("statusHoje")
            .document("${casalId}_$hoje")
            .collection("usuarios")
            .document(uid)
            .set(StatusDiaFire(
                estado = estado,
                nota = nota,
                atualizadoEm = System.currentTimeMillis(),
                uid = uid,
                casalId = casalId
            ))
            .await()
    }

    suspend fun obterStatusHoje(casalId: String, uid: String): StatusDiaFire? {
        // Sem parceiro (ou sem casal) não existe documento — evita caminho inválido
        // no Firestore (ex.: ".../usuarios/"), que derrubava o widget.
        if (casalId.isBlank() || uid.isBlank()) return null
        val hoje = chaveDia()
        // Documentos antigos (sem `casalId`) podem ser negados pelas regras;
        // nesse caso tratamos como "sem status" em vez de derrubar o worker.
        val doc = runCatching {
            db().collection("statusHoje")
                .document("${casalId}_$hoje")
                .collection("usuarios")
                .document(uid)
                .get().await()
        }.getOrNull() ?: return null

        if (!doc.exists()) return null

        val data = doc.data ?: return null
        return StatusDiaFire(
            estado = data["estado"] as? String ?: "",
            nota = data["nota"] as? String ?: "",
            atualizadoEm = data["atualizadoEm"] as? Long ?: 0L,
            uid = uid,
            casalId = casalId
        )
    }

    fun observarStatusHoje(
        casalId: String,
        meuUid: String,
        parceiroUid: String,
        onUpdate: (StatusDiaFire?, StatusDiaFire?) -> Unit
    ) {
        val hoje = chaveDia()
        val ref = db().collection("statusHoje")
            .document("${casalId}_$hoje")
            .collection("usuarios")

        ref.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) return@addSnapshotListener

            var meu: StatusDiaFire? = null
            var dele: StatusDiaFire? = null

            for (doc in snapshot.documents) {
                val estado = doc.getString("estado") ?: ""
                val nota = doc.getString("nota") ?: ""
                val stamp = doc.getLong("atualizadoEm") ?: 0L
                val fire = StatusDiaFire(
                    estado = estado,
                    nota = nota,
                    atualizadoEm = stamp,
                    uid = doc.id,
                    casalId = casalId
                )

                when (doc.id) {
                    meuUid -> meu = fire
                    parceiroUid -> dele = fire
                }
            }
            onUpdate(meu, dele)
        }
    }
}
