package com.modododia.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeConverterTest {

    @Test
    fun `gera codigo de seis caracteres alfanumericos`() {
        repeat(100) {
            val codigo = CodeConverter.generateCode()
            assertEquals(6, codigo.length)
            assertTrue(codigo.all { it in 'A'..'Z' || it in '0'..'9' })
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejeita tamanho fora do intervalo`() {
        CodeConverter.generateCode(3)
    }
}
