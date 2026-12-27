package com.modododia.app.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Alarme remoto (Opção A): grava um documento em
 * `casais/{casalId}/alarmes/{id}`. A Cloud Function `enviarAlarme` observa a
 * criação e manda um push de alta prioridade para o token FCM do par.
 */
object AlarmeRepository {

    private fun db() = FirebaseFirestore.getInstance()

    suspend fun enviarAlarme(casalId: String, deUid: String, deNome: String): Boolean {
        if (casalId.isBlank() || deUid.isBlank()) return false
        val alarme = AlarmeFire(
            casalId = casalId,
            deUid = deUid,
            deNome = deNome.trim(),
            criadoEm = System.currentTimeMillis(),
            tipo = "ACORDA"
        )
        db().collection("casais")
            .document(casalId)
            .collection("alarmes")
            .add(alarme)
            .await()
        return true
    }
}
