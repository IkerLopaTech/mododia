package com.modododia.app.data

import android.content.Context
import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.modododia.app.service.LocationForegroundService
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
        val firestore = db()

        // Gera um código de 6 caracteres e confirma que ele ainda não existe.
        // Sem essa checagem, dois casais poderiam sobrescrever o mesmo documento.
        var code = ""
        var casalId = ""
        for (tentativa in 0 until 8) {
            val candidato = CodeConverter.generateCode()
            val id = "casal_$candidato"
            if (!firestore.collection("casais").document(id).get().await().exists()) {
                code = candidato
                casalId = id
                break
            }
        }
        check(code.isNotEmpty()) {
            "Não foi possível gerar um código de casal único. Tente novamente."
        }

        firestore.collection("usuarios").document(uid).set(
            mapOf(
                "uid" to uid,
                "casalId" to casalId,
                "nome" to meuNome,
                "estilo" to estilo.name,
                "criadoEm" to System.currentTimeMillis(),
                "parceiroUid" to ""
            )
        ).await()

        firestore.collection("casais").document(casalId).set(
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

        // O código é o ID do documento (`casal_ABC123`). Buscamos apenas por ID:
        // as regras do Firestore proíbem listar a coleção `casais` para impedir
        // que alguém descubra códigos de outros casais.
        var snapshot = db().collection("casais").document("casal_$cleanCode").get().await()
        if (!snapshot.exists()) {
            snapshot = db().collection("casais").document("casal_${cleanCode.uppercase()}").get().await()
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
        val casalId = obterCasalId(context)
        val uid = auth().currentUser?.uid

        // Privacidade: ao desparear, para o rastreio e avisa o parceiro que a
        // localização não está mais sendo compartilhada.
        RastreioPrefs.definirAtivo(context, false)
        runCatching {
            context.stopService(Intent(context, LocationForegroundService::class.java))
        }
        if (casalId != null && uid != null) {
            runCatching { LocalizacaoRepository.marcarCompartilhando(casalId, uid, false) }
        }
        RastreioPrefs.limpar(context)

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
