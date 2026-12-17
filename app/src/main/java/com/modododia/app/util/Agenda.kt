package com.modododia.app.util

import com.modododia.app.data.TarefaFire
import java.util.Calendar
import java.util.TimeZone

object Agenda {

    /**
     * Converte a data escolhida no DatePicker (meia-noite UTC) para o mesmo
     * dia no fuso local, com a hora/minuto desejados.
     */
    fun millisDoDiaEscolhido(dataUtcMillis: Long, hora: Int, minuto: Int): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = dataUtcMillis
        }
        val local = Calendar.getInstance().apply {
            clear()
            set(
                utc.get(Calendar.YEAR),
                utc.get(Calendar.MONTH),
                utc.get(Calendar.DAY_OF_MONTH),
                hora,
                minuto,
                0
            )
        }
        return local.timeInMillis
    }

    /**
     * Calcula a próxima ocorrência (em millis) de uma tarefa a partir de [agora].
     * Retorna null quando não há ocorrência futura.
     */
    fun proximaOcorrencia(t: TarefaFire, agora: Long): Long? {
        return when (t.recorrente) {
            "nenhuma" -> if (!t.concluida && t.dataHoraMillis > agora) t.dataHoraMillis else null
            "diaria" -> {
                val c = hojeComHora(t)
                if (c.timeInMillis <= agora) c.add(Calendar.DAY_OF_YEAR, 1)
                c.timeInMillis
            }
            "semanal" -> {
                val c = hojeComHora(t)
                val hojeDow = converterDiaSemana(c.get(Calendar.DAY_OF_WEEK)) // 1=seg..7=dom
                var diff = t.diaSemana - hojeDow
                if (diff < 0) diff += 7
                if (diff == 0 && c.timeInMillis <= agora) diff = 7
                c.add(Calendar.DAY_OF_YEAR, diff)
                c.timeInMillis
            }
            "mensal" -> {
                val c = hojeComHora(t)
                var dia = t.diaMes
                if (dia < 1) return null
                val maxDia = c.getActualMaximum(Calendar.DAY_OF_MONTH)
                if (dia > maxDia) dia = maxDia
                c.set(Calendar.DAY_OF_MONTH, dia)
                if (c.timeInMillis <= agora) {
                    c.add(Calendar.MONTH, 1)
                    val max2 = c.getActualMaximum(Calendar.DAY_OF_MONTH)
                    c.set(Calendar.DAY_OF_MONTH, minOf(t.diaMes, max2))
                }
                c.timeInMillis
            }
            else -> if (!t.concluida && t.dataHoraMillis > agora) t.dataHoraMillis else null
        }
    }

    private fun hojeComHora(t: TarefaFire): Calendar =
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, t.hora)
            set(Calendar.MINUTE, t.minuto)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    /** Converte Calendar.SUNDAY..SATURDAY para 1=segunda..7=domingo. */
    fun converterDiaSemana(dowJava: Int): Int = when (dowJava) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        else -> 7
    }

    /** "agora", "há 5 min", "há 3h", "há 2d" */
    fun tempoRelativo(agora: Long, quando: Long): String {
        if (quando <= 0L) return ""
        val diff = agora - quando
        if (diff < 90_000L) return "agora"
        val min = diff / 60_000L
        if (min < 60L) return "há $min min"
        val h = min / 60L
        if (h < 24L) return "há ${h}h"
        return "há ${h / 24L}d"
    }

    /** Busca, entre as tarefas, a de ocorrência mais próxima no futuro. */
    fun proximaTarefa(tarefas: List<TarefaFire>, agora: Long): Pair<TarefaFire, Long>? {
        return tarefas
            .mapNotNull { t -> proximaOcorrencia(t, agora)?.let { t to it } }
            .minByOrNull { it.second }
    }
}
