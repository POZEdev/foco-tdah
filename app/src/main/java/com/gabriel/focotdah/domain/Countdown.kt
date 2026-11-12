package com.gabriel.focotdah.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Contagens simples de dias: mudança para Resende e nascimento da Maria Flor. */
object Countdown {
    /** Dias de [from] até [to]. Negativo se já passou. */
    fun daysUntil(from: LocalDate, to: LocalDate): Int = ChronoUnit.DAYS.between(from, to).toInt()

    /** Texto curto para a contagem até uma data. */
    fun until(label: String, from: LocalDate, to: LocalDate): String {
        val d = daysUntil(from, to)
        return when {
            d > 1 -> "faltam $d dias para $label"
            d == 1 -> "amanhã: $label"
            d == 0 -> "hoje: $label"
            else -> ""
        }
    }

    /** Idade da bebê: "3 dias" ou "2 semanas e 1 dia". Vazio se a data é futura. */
    fun age(birth: LocalDate, now: LocalDate): String {
        val d = daysUntil(birth, now)
        if (d < 0) return ""
        if (d < 14) return if (d == 1) "1 dia" else "$d dias"
        val w = d / 7
        val r = d % 7
        return if (r == 0) "$w semanas" else "$w semanas e $r " + (if (r == 1) "dia" else "dias")
    }

    /** A data da mudança para Resende (28/11) no ano de [now]. */
    fun moveDate(now: LocalDate): LocalDate = LocalDate.of(now.year, 11, 28)
}
