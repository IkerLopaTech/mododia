package com.modododia.app.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

object LocalizacaoRepository {

    private fun db() = FirebaseFirestore.getInstance()

    suspend fun salvarLocalizacao(casalId: String, uid: String, latitude: Double, longitude: Double, compartilhando: Boolean) {
        if (casalId.isBlank() || uid.isBlank()) return
        val doc = LocalizacaoFire(
            uid = uid,
            latitude = latitude,
            longitude = longitude,
            timestamp = System.currentTimeMillis(),
            compartilhando = compartilhando
        )
        db().collection("casais")
            .document(casalId)
            .collection("localizacao")
            .document(uid)
            .set(doc)
            .await()
    }

    suspend fun marcarCompartilhando(casalId: String, uid: String, compartilhando: Boolean) {
        if (casalId.isBlank() || uid.isBlank()) return
        db().collection("casais")
            .document(casalId)
            .collection("localizacao")
            .document(uid)
            .set(mapOf("uid" to uid, "compartilhando" to compartilhando))
            .await()
    }

    fun observarLocalizacaoParceiro(
        casalId: String,
        parceiroUid: String,
        onUpdate: (LocalizacaoFire?) -> Unit
    ): ListenerRegistration? {
        if (casalId.isBlank() || parceiroUid.isBlank()) return null
        return db().collection("casais")
            .document(casalId)
            .collection("localizacao")
            .document(parceiroUid)
            .addSnapshotListener { snapshot, _ ->
                val loc = snapshot?.toObject(LocalizacaoFire::class.java)
                onUpdate(loc)
            }
    }
}
