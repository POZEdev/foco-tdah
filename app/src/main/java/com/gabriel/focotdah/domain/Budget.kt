package com.gabriel.focotdah.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Orçamento de tempo do mês: quanto estava planejado e quanto já foi feito. Sem culpa: só mostra. */
object Budget {
    /** Minutos planejados no mês para uma atividade recorrente. Tarefas de uma vez só não entram. */
    fun plannedMinutes(t: Todo, ym: YearMonth): Int {
        if (t.once || !t.active) return 0
        val firstDay: DayOfWeek? = t.days.minByOrNull { it.value }
        var count = 0
        for (d in 1..ym.lengthOfMonth()) {
            val dow = ym.atDay(d).dayOfWeek
            if (t.perWeek) {
                if (dow == firstDay) count += 1
            } else if (dow in t.days) {
                count += 1
            }
        }
        return count * t.minutes
    }

    fun doneMinutes(log: List<DoneEntry>, id: String, ym: YearMonth, zone: ZoneId): Int {
        var sum = 0
        for (e in log) {
            if (e.id != id) continue
            val d = Instant.ofEpochMilli(e.epochMs).atZone(zone)
            if (YearMonth.of(d.year, d.monthValue) == ym) sum += e.minutes
        }
        return sum
    }

    fun totalPlanned(todos: List<Todo>, ym: YearMonth): Int {
        var sum = 0
        for (t in todos) sum += plannedMinutes(t, ym)
        return sum
    }

    /** Total feito no mês nas atividades recorrentes (as mesmas que entram no planejado). */
    fun totalDone(todos: List<Todo>, log: List<DoneEntry>, ym: YearMonth, zone: ZoneId): Int {
        var sum = 0
        for (t in todos) {
            if (t.once || !t.active) continue
            sum += doneMinutes(log, t.id, ym, zone)
        }
        return sum
    }
}

/** Números da semana para a tela de revisão. */
object Stats {
    /** Minutos feitos em cada dia da semana atual (índice 0 = segunda). */
    fun minutesByWeekday(log: List<DoneEntry>, now: LocalDateTime, zone: ZoneId): IntArray {
        val out = IntArray(7)
        val monday = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        for (e in log) {
            val d = Instant.ofEpochMilli(e.epochMs).atZone(zone).toLocalDate()
            val idx = ChronoUnit.DAYS.between(monday, d).toInt()
            if (idx in 0..6) out[idx] += e.minutes
        }
        return out
    }

    /** Quantas vezes cada atividade foi feita na semana atual. */
    fun countsThisWeek(log: List<DoneEntry>, now: LocalDateTime, zone: ZoneId): Map<String, Int> {
        val out = HashMap<String, Int>()
        val monday = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        for (e in log) {
            val d = Instant.ofEpochMilli(e.epochMs).atZone(zone).toLocalDate()
            val idx = ChronoUnit.DAYS.between(monday, d).toInt()
            if (idx in 0..6) out[e.id] = (out[e.id] ?: 0) + 1
        }
        return out
    }

    fun formatMinutes(min: Int): String {
        if (min < 60) return "$min min"
        val h = min / 60
        val m = min % 60
        return if (m == 0) h.toString() + "h" else h.toString() + "h " + m.toString() + "min"
    }
}
