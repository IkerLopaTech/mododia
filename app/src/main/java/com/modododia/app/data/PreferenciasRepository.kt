package com.modododia.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/** Perfil visual escolhido por cada usuário: menina ou menino. */
enum class EstiloAvatar(val rotulo: String) {
    MULHER("Menina"),
    HOMEM("Menino");

    companion object {
        fun fromString(valor: String?): EstiloAvatar = when (valor?.uppercase()) {
            "HOMEM", "MENINO" -> HOMEM
            else -> MULHER
        }
    }
}

/** Último status conhecido do parceiro, guardado no aparelho para o widget. */
data class CacheParceiro(
    val estado: String = "",
    val nota: String = "",
    val atualizadoEm: Long = 0L,
    val nome: String = "",
    val estilo: String = EstiloAvatar.MULHER.name
)

/** Último status do parceiro que a pessoa já viu (para não notificar duas vezes). */
data class VistoParceiro(
    val dia: String = "",
    val estado: String = "",
    val nota: String = ""
)

private val ESTILO_KEY = stringPreferencesKey("estilo_avatar")
private val PARCEIRO_ESTADO_KEY = stringPreferencesKey("parceiro_estado")
private val PARCEIRO_NOTA_KEY = stringPreferencesKey("parceiro_nota")
private val PARCEIRO_STAMP_KEY = longPreferencesKey("parceiro_atualizado_em")
private val PARCEIRO_NOME_KEY = stringPreferencesKey("parceiro_nome")
private val PARCEIRO_ESTILO_KEY = stringPreferencesKey("parceiro_estilo")
private val VISTO_DIA_KEY = stringPreferencesKey("visto_dia")
private val VISTO_ESTADO_KEY = stringPreferencesKey("visto_estado")
private val VISTO_NOTA_KEY = stringPreferencesKey("visto_nota")
private val TAREFAS_VISTAS_KEY = stringSetPreferencesKey("tarefas_vistas")

private val Context.prefsDataStore by preferencesDataStore(name = "preferencias")

object PreferenciasRepository {

    suspend fun obterEstilo(context: Context): EstiloAvatar {
        val valor = context.prefsDataStore.data.first()[ESTILO_KEY]
        return EstiloAvatar.fromString(valor)
    }

    suspend fun salvarEstilo(context: Context, estilo: EstiloAvatar) {
        context.prefsDataStore.edit { prefs ->
            prefs[ESTILO_KEY] = estilo.name
        }
    }

    /**
     * O widget desenha a partir deste cache, sem tocar na rede — assim abre
     * na hora e continua funcionando offline.
     */
    suspend fun salvarCacheParceiro(context: Context, cache: CacheParceiro) {
        context.prefsDataStore.edit { prefs ->
            prefs[PARCEIRO_ESTADO_KEY] = cache.estado
            prefs[PARCEIRO_NOTA_KEY] = cache.nota
            prefs[PARCEIRO_STAMP_KEY] = cache.atualizadoEm
            if (cache.nome.isNotBlank()) {
                prefs[PARCEIRO_NOME_KEY] = cache.nome
            }
            if (cache.estilo.isNotBlank()) {
                prefs[PARCEIRO_ESTILO_KEY] = cache.estilo
            }
        }
    }

    suspend fun obterCacheParceiro(context: Context): CacheParceiro? {
        val prefs = context.prefsDataStore.data.first()
        val estado = prefs[PARCEIRO_ESTADO_KEY] ?: return null
        return CacheParceiro(
            estado = estado,
            nota = prefs[PARCEIRO_NOTA_KEY] ?: "",
            atualizadoEm = prefs[PARCEIRO_STAMP_KEY] ?: 0L,
            nome = prefs[PARCEIRO_NOME_KEY] ?: "",
            estilo = prefs[PARCEIRO_ESTILO_KEY] ?: EstiloAvatar.MULHER.name
        )
    }

    suspend fun limparCacheParceiro(context: Context) {
        context.prefsDataStore.edit { prefs ->
            prefs.remove(PARCEIRO_ESTADO_KEY)
            prefs.remove(PARCEIRO_NOTA_KEY)
            prefs.remove(PARCEIRO_STAMP_KEY)
            prefs.remove(PARCEIRO_NOME_KEY)
            prefs.remove(PARCEIRO_ESTILO_KEY)
        }
    }

    /** Marca o status do parceiro como "já visto" (evita notificação repetida). */
    suspend fun salvarVisto(context: Context, visto: VistoParceiro) {
        context.prefsDataStore.edit { prefs ->
            prefs[VISTO_DIA_KEY] = visto.dia
            prefs[VISTO_ESTADO_KEY] = visto.estado
            prefs[VISTO_NOTA_KEY] = visto.nota
        }
    }

    suspend fun obterVisto(context: Context): VistoParceiro? {
        val prefs = context.prefsDataStore.data.first()
        val dia = prefs[VISTO_DIA_KEY] ?: return null
        return VistoParceiro(
            dia = dia,
            estado = prefs[VISTO_ESTADO_KEY] ?: "",
            nota = prefs[VISTO_NOTA_KEY] ?: ""
        )
    }

    suspend fun limparVisto(context: Context) {
        context.prefsDataStore.edit { prefs ->
            prefs.remove(VISTO_DIA_KEY)
            prefs.remove(VISTO_ESTADO_KEY)
            prefs.remove(VISTO_NOTA_KEY)
        }
    }

    /** Ids das tarefas que a pessoa já viu (para noticiar só as novas). */
    suspend fun salvarTarefasVistas(context: Context, ids: Set<String>) {
        context.prefsDataStore.edit { prefs ->
            prefs[TAREFAS_VISTAS_KEY] = ids
        }
    }

    /** null = nunca sincronizou (primeira checagem não deve notificar). */
    suspend fun obterTarefasVistas(context: Context): Set<String>? {
        return context.prefsDataStore.data.first()[TAREFAS_VISTAS_KEY]
    }

    suspend fun limparTarefasVistas(context: Context) {
        context.prefsDataStore.edit { prefs ->
            prefs.remove(TAREFAS_VISTAS_KEY)
        }
    }
}
