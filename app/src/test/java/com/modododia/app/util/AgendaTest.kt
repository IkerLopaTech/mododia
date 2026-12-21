package com.modododia.app.util

import com.modododia.app.data.TarefaFire
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AgendaTest {

    @Test
    fun `tempoRelativo retorna agora para menos de 90 segundos`() {
        assertEquals("agora", Agenda.tempoRelativo(1_000_000L, 950_000L))
    }

    @Test
    fun `tempoRelativo retorna minutos`() {
        assertEquals("há 5 min", Agenda.tempoRelativo(1_000_000L, 700_000L))
    }

    @Test
    fun `tempoRelativo retorna horas`() {
        val agora = 100_000_000L
        assertEquals("há 3h", Agenda.tempoRelativo(agora, agora - 3 * 3_600_000L))
    }

    @Test
    fun `tempoRelativo retorna dias`() {
        val agora = 1_000_000_000L
        assertEquals("há 2d", Agenda.tempoRelativo(agora, agora - 2 * 86_400_000L))
    }

    @Test
    fun `tempoRelativo retorna vazio para timestamp invalido`() {
        assertEquals("", Agenda.tempoRelativo(1_000_000L, 0L))
    }

    @Test
    fun `converterDiaSemana mapeia segunda a domingo`() {
        assertEquals(1, Agenda.converterDiaSemana(Calendar.MONDAY))
        assertEquals(2, Agenda.converterDiaSemana(Calendar.TUESDAY))
        assertEquals(3, Agenda.converterDiaSemana(Calendar.WEDNESDAY))
        assertEquals(4, Agenda.converterDiaSemana(Calendar.THURSDAY))
        assertEquals(5, Agenda.converterDiaSemana(Calendar.FRIDAY))
        assertEquals(6, Agenda.converterDiaSemana(Calendar.SATURDAY))
        assertEquals(7, Agenda.converterDiaSemana(Calendar.SUNDAY))
    }

    @Test
    fun `millisDoDiaEscolhido preserva o dia e aplica hora local`() {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.JANUARY, 15, 0, 0, 0)
        }

        val millis = Agenda.millisDoDiaEscolhido(utc.timeInMillis, 9, 30)
        val local = Calendar.getInstance().apply { timeInMillis = millis }

        assertEquals(2026, local.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, local.get(Calendar.MONTH))
        assertEquals(15, local.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, local.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, local.get(Calendar.MINUTE))
    }

    @Test
    fun `proximaOcorrencia de tarefa sem recorrencia retorna a data futura`() {
        val agora = 1_000_000L
        val tarefa = TarefaFire(
            dataHoraMillis = agora + 60_000L,
            recorrente = "nenhuma"
        )

        assertEquals(agora + 60_000L, Agenda.proximaOcorrencia(tarefa, agora))
        assertNull(Agenda.proximaOcorrencia(tarefa.copy(concluida = true), agora))
        assertNull(Agenda.proximaOcorrencia(tarefa.copy(dataHoraMillis = agora - 1), agora))
    }
}
