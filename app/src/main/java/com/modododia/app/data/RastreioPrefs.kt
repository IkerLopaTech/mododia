package com.modododia.app.data

import android.content.Context

/**
 * Preferências locais do rastreio.
 *
 * Ficam separadas do DataStore porque o serviço em primeiro plano e o fluxo de
 * despareamento também precisam consultar/limpar esse estado.
 */
object RastreioPrefs {

    private const val PREFS = "rastreio_prefs"
    private const val KEY_ATIVO = "rastreio_ativo"
    private const val KEY_CONSENTIMENTO = "consentimento_ok"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun ativo(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ATIVO, false)

    fun definirAtivo(context: Context, ativo: Boolean) {
        prefs(context).edit().putBoolean(KEY_ATIVO, ativo).apply()
    }

    fun consentimentoAceito(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CONSENTIMENTO, false)

    fun aceitarConsentimento(context: Context) {
        prefs(context).edit().putBoolean(KEY_CONSENTIMENTO, true).apply()
    }

    /** Chamado ao desparear: interrompe o rastreio e limpa o consentimento. */
    fun limpar(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
