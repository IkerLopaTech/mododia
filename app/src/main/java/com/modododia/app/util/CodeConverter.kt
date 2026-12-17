package com.modododia.app.util

import java.security.SecureRandom

object CodeConverter {
    private val counter = java.util.concurrent.atomic.AtomicInteger(0)
    private val base64Chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray()

    fun generateCode(length: Int = 6): String {
        val sb = StringBuilder()
        val random = SecureRandom()

        // Primeiros 3 caracteres aleatórios
        for (i in 0 until 3) {
            val randomIndex = random.nextInt(base64Chars.size)
            sb.append(base64Chars[randomIndex])
        }

        // Últimos 3 caracteres sequenciais para evitar duplicatas
        val sequencial = counter.incrementAndGet() % 900 + 100
        sb.append(sequencial.toString().take(3))

        return sb.toString()
    }
}
