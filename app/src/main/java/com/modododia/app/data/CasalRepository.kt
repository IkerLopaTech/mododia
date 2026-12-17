package com.modododia.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.modododia.app.util.CodeConverter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

private val CASAL_ID_KEY = stringPreferencesKey("casal_id")
private val NOME_KEY = stringPreferencesKey("nome_usuario")

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "casal_prefs")

data class PerfilParceiro(
    val nome: String = "",
    val estilo: EstiloAvatar = EstiloAvatar.MULHER
)

object CasalRepository {

    private fun db() = FirebaseFirestore.getInstance()
    private fun auth() = FirebaseAuth.getInstance()

    suspend fun garantirLogin(context: Context): String {
        val user = auth().currentUser
        if (user != null) return user.uid
        val result = auth().signInAnonymously().await()
        return result.user!!.uid
    }

    suspend fun criarCasal(
        context: Context,
        meuNome: String,
        estilo: EstiloAvatar = EstiloAvatar.MULHER
    ): String {
        val uid = garantirLogin(context)
        val code = CodeConverter.generateCode()
        val casalId = "casal_$code"

        db().collection("usuarios").document(uid).set(
            mapOf(
                "uid" to uid,
                "casalId" to casalId,
                "nome" to meuNome,
                "estilo" to estilo.name,
                "criadoEm" to System.currentTimeMillis(),
                "parceiroUid" to ""
            )
        ).await()

        db().collection("casais").document(casalId).set(
            mapOf(
                "codigo" to code,
                "usuarioA" to uid,
                "usuarioB" to "",
                "criadoEm" to System.currentTimeMillis()
            )
        ).await()

        PreferenciasRepository.salvarEstilo(context, estilo)
        context.dataStore.edit { prefs ->
            prefs[CASAL_ID_KEY] = casalId
            prefs[NOME_KEY] = meuNome
        }
        return code
    }

    suspend fun entrarComCodigo(
        context: Context,
        codigo: String,
        meuNome: String,
        estilo: EstiloAvatar = EstiloAvatar.MULHER
    ): Boolean {
        val uid = garantirLogin(context)
        // Filtra apenas alfanuméricos e garante exatamente 6 caracteres
        val cleanCode = codigo.filter { it.isLetterOrDigit() }
        if (cleanCode.length != 6) return false

        // 1. Tenta buscar pelo ID exato (casal_ABC123)
        var snapshot = db().collection("casais").document("casal_$cleanCode").get().await()

        // 2. Se não achou, tenta buscar pelo ID em maiúsculas
        if (!snapshot.exists()) {
            snapshot = db().collection("casais").document("casal_${cleanCode.uppercase()}").get().await()
        }

        // 3. Se ainda não achou, faz uma busca pelo campo "codigo" (independente do ID do documento)
        if (!snapshot.exists()) {
            val query = db().collection("casais")
                .whereEqualTo("codigo", cleanCode.uppercase())
                .limit(1)
                .get().await()
            if (!query.isEmpty) {
                snapshot = query.documents[0]
            }
        }

        if (!snapshot.exists()) return false

        val casalId = snapshot.id
        val data = snapshot.data ?: return false
        val usuarioA = data["usuarioA"] as? String ?: return false
        val usuarioB = data["usuarioB"] as? String ?: ""

        if (usuarioB.isNotEmpty() && usuarioB != uid) return false

        db().collection("casais").document(casalId).update(mapOf("usuarioB" to uid)).await()

        db().collection("usuarios").document(uid).set(
            mapOf(
                "uid" to uid,
                "casalId" to casalId,
                "nome" to meuNome,
                "estilo" to estilo.name,
                "parceiroUid" to usuarioA,
                "criadoEm" to System.currentTimeMillis()
            )
        ).await()

        if (usuarioA.isNotEmpty()) {
            db().collection("usuarios").document(usuarioA).update(mapOf("parceiroUid" to uid)).await()
        }

        PreferenciasRepository.salvarEstilo(context, estilo)
        context.dataStore.edit { prefs ->
            prefs[CASAL_ID_KEY] = casalId
            prefs[NOME_KEY] = meuNome
        }
        return true
    }

    /** Atualiza o perfil (menino ou menina) localmente e no Firestore para o parceiro ver. */
    suspend fun atualizarEstilo(context: Context, estilo: EstiloAvatar) {
        PreferenciasRepository.salvarEstilo(context, estilo)
        val uid = auth().currentUser?.uid ?: return
        runCatching {
            db().collection("usuarios")
                .document(uid)
                .set(mapOf("estilo" to estilo.name), SetOptions.merge())
                .await()
        }
    }

    suspend fun obterCasalId(context: Context): String? {
        val prefs = context.dataStore.data.first()
        return prefs[CASAL_ID_KEY]
    }

    suspend fun obterNome(context: Context): String? {
        val prefs = context.dataStore.data.first()
        return prefs[NOME_KEY]
    }

    suspend fun limparPareamento(context: Context) {
        context.dataStore.edit { it.clear() }
        PreferenciasRepository.limparCacheParceiro(context)
        PreferenciasRepository.limparVisto(context)
        PreferenciasRepository.limparTarefasVistas(context)
    }

    suspend fun obterParceiroUid(meuUid: String, casalId: String): String {
        val doc = db().collection("casais").document(casalId).get().await()
        val data = doc.data ?: return ""
        val a = data["usuarioA"] as? String ?: ""
        val b = data["usuarioB"] as? String ?: ""
        return if (a == meuUid) b else a
    }

    suspend fun obterNomeParceiro(parceiroUid: String): String {
        return obterPerfilParceiro(parceiroUid).nome
    }

    suspend fun obterPerfilParceiro(parceiroUid: String): PerfilParceiro {
        if (parceiroUid.isEmpty()) return PerfilParceiro()
        val doc = db().collection("usuarios").document(parceiroUid).get().await()
        return PerfilParceiro(
            nome = doc.getString("nome") ?: "",
            estilo = EstiloAvatar.fromString(doc.getString("estilo"))
        )
    }

    fun observarPerfilParceiro(
        parceiroUid: String,
        onUpdate: (PerfilParceiro) -> Unit
    ): ListenerRegistration? {
        if (parceiroUid.isEmpty()) return null
        return db().collection("usuarios")
            .document(parceiroUid)
            .addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) return@addSnapshotListener
                onUpdate(
                    PerfilParceiro(
                        nome = doc.getString("nome") ?: "",
                        estilo = EstiloAvatar.fromString(doc.getString("estilo"))
                    )
                )
            }
    }
}
