package com.gabriel.focotdah.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Um objetivo dito ao abrir um app: quanto pediu, quando começou e terminou, quanto estendeu. */
data class GoalEntry(
    val start: Long,
    val pkg: String,
    val label: String,
    val goal: String,
    val asked: Int,
    val end: Long = 0L,
    val extra: Int = 0,
    /** foco (pela tela do Foco), fora (aberto por fora), trabalho ou troca (trocou o objetivo). */
    val source: String = "foco"
)

/** Histórico: semanas, dias, horários e objetivos. Nada é apagado. Só calcula; quem mostra é a tela. */
object History {
    fun weekStart(today: LocalDate, offset: Int): LocalDate =
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(offset.toLong())

    fun dayOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    /** Minutos feitos em cada dia da semana que começa em [start] (0 = segunda). */
    fun perDay(log: List<DoneEntry>, start: LocalDate, zone: ZoneId): IntArray {
        val out = IntArray(7)
        for (e in log) {
            val i = (dayOf(e.epochMs, zone).toEpochDay() - start.toEpochDay()).toInt()
            if (i in 0..6) out[i] += e.minutes
        }
        return out
    }

    /** O que foi feito num dia, na ordem. */
    fun onDay(log: List<DoneEntry>, day: LocalDate, zone: ZoneId): List<DoneEntry> =
        log.filter { dayOf(it.epochMs, zone) == day }.sortedBy { it.epochMs }

    /** Quantas semanas para trás ainda têm registro (0 = só esta). */
    fun weeksBack(log: List<DoneEntry>, today: LocalDate, zone: ZoneId): Int {
        val first = log.minByOrNull { it.epochMs } ?: return 0
        val a = weekStart(today, 0).toEpochDay()
        val b = weekStart(dayOf(first.epochMs, zone), 0).toEpochDay()
        return ((a - b) / 7).toInt().coerceAtLeast(0)
    }

    /** Minutos feitos por dia da semana (0 = segunda) e hora em que começou, nas últimas [weeks] semanas. */
    fun heat(log: List<DoneEntry>, today: LocalDate, weeks: Int, zone: ZoneId): Array<IntArray> {
        val out = Array(7) { IntArray(24) }
        val from = today.minusDays(weeks * 7L - 1)
        for (e in log) {
            val t = Instant.ofEpochMilli(e.epochMs - e.minutes * 60_000L).atZone(zone)
            val d = t.toLocalDate()
            if (d.isBefore(from) || d.isAfter(today)) continue
            out[d.dayOfWeek.value - 1][t.hour] += e.minutes.coerceAtLeast(1)
        }
        return out
    }

    /** A hora com mais minutos somando os dias, ou -1 se não houver nada. */
    fun peakHour(grid: Array<IntArray>): Int {
        var best = -1
        var bestV = 0
        for (h in 0 until 24) {
            var v = 0
            for (r in grid) v += r[h]
            if (v > bestV) { bestV = v; best = h }
        }
        return best
    }

    /** Minutos que o objetivo durou. Ainda aberto: conta até agora, no máximo o pedido mais o estendido. */
    fun used(g: GoalEntry, nowMs: Long): Int {
        val limit = g.start + (g.asked + g.extra) * 60_000L
        val end = if (g.end > 0L) g.end else minOf(nowMs, limit)
        return ((end - g.start + 30_000L) / 60_000L).toInt().coerceAtLeast(0)
    }

    /** Passou do tempo pedido (estendeu ou ficou mais)? */
    fun over(g: GoalEntry, nowMs: Long): Boolean = g.extra > 0 || used(g, nowMs) > g.asked
}
