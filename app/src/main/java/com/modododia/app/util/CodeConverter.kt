package com.modododia.app.util

import java.security.SecureRandom

object CodeConverter {
    private val base64Chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray()

    /**
     * Gera um código aleatório de [length] caracteres (A-Z, 0-9).
     *
     * Antes os 3 últimos caracteres eram sequenciais, o que fazia instalações
     * diferentes gerarem o mesmo código. Agora todos os caracteres são
     * aleatórios; a unicidade é confirmada no Firestore em `criarCasal`.
     */
    fun generateCode(length: Int = 6): String {
        require(length in 4..12) { "O código deve ter entre 4 e 12 caracteres." }
        val random = SecureRandom()
        return buildString(length) {
            repeat(length) {
                append(base64Chars[random.nextInt(base64Chars.size)])
            }
        }
    }
}
