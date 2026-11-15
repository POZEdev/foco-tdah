package com.gabriel.focotdah.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Quando remarcar: mais tarde hoje, amanhã, ou daqui a dois dias. */
enum class Postpone { LATER, TOMORROW, OTHER_DAY }

/** Lógica pura do dia: o que fazer agora, o que vem depois e o que foi guardado. Sem Android. */
object Planner {
    private fun minuteOfDay(t: LocalDateTime): Int = t.hour * 60 + t.minute

    fun stateFrom(
        log: List<DoneEntry>,
        skip: Map<String, Long>,
        now: LocalDateTime,
        zone: ZoneId
    ): DayState {
        val today = now.toLocalDate()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val doneToday = mutableSetOf<String>()
        val doneWeek = mutableSetOf<String>()
        val doneEver = mutableSetOf<String>()
        val weekCount = HashMap<String, Int>()
        for (e in log) {
            val d = Instant.ofEpochMilli(e.epochMs).atZone(zone).toLocalDate()
            doneEver.add(e.id)
            if (!d.isBefore(monday)) {
                doneWeek.add(e.id)
                weekCount[e.id] = (weekCount[e.id] ?: 0) + 1
            }
            if (d == today) doneToday.add(e.id)
        }
        return DayState(doneToday, doneWeek, doneEver, skip, weekCount)
    }

    fun isDone(t: Todo, st: DayState): Boolean = when {
        t.once -> t.id in st.doneEver
        // meta semanal (ex.: 3 vezes): some no dia em que foi feita e na semana em que a meta foi batida
        t.timesPerWeek > 0 -> t.id in st.doneToday || (st.weekCount[t.id] ?: 0) >= t.timesPerWeek
        t.perWeek -> t.id in st.doneThisWeek
        else -> t.id in st.doneToday
    }

    /** Travada = depende de outra atividade que ainda não foi feita (ex.: piano depende do inglês). */
    fun isLocked(t: Todo, all: List<Todo>, st: DayState): Boolean {
        val pre = t.afterId ?: return false
        val preTodo = all.firstOrNull { it.id == pre && it.active } ?: return false
        return !isDone(preTodo, st)
    }

    fun isAvailable(
        t: Todo,
        now: LocalDateTime,
        st: DayState,
        nowMs: Long,
        workTime: Boolean
    ): Boolean {
        if (!t.active) return false
        if (t.offWork && workTime) return false
        if (now.dayOfWeek !in t.days) return false
        if (isDone(t, st)) return false
        if (minuteOfDay(now) >= t.endMin) return false
        val skip = st.skipUntil[t.id]
        if (skip != null && nowMs < skip) return false
        return true
    }

    /** Fila do dia: o que está na janela vem primeiro; depois por prioridade. */
    fun queue(
        all: List<Todo>,
        now: LocalDateTime,
        st: DayState,
        nowMs: Long,
        workTime: Boolean
    ): List<Todo> {
        val m = minuteOfDay(now)
        return all
            .filter { isAvailable(it, now, st, nowMs, workTime) && !isLocked(it, all, st) }
            .sortedWith(
                compareBy<Todo>({ if (m >= it.startMin) 0 else 1 }, { it.priority }, { it.startMin })
            )
    }

    /** Atividades guardadas para depois do trabalho: só entram na fila fora do horário de trabalho. */
    fun afterWork(
        all: List<Todo>,
        now: LocalDateTime,
        st: DayState,
        nowMs: Long,
        workTime: Boolean
    ): List<Todo> =
        if (!workTime) emptyList() else queue(all, now, st, nowMs, false).filter { it.offWork }

    fun locked(
        all: List<Todo>,
        now: LocalDateTime,
        st: DayState,
        nowMs: Long,
        workTime: Boolean
    ): List<Todo> = all
        .filter { isAvailable(it, now, st, nowMs, workTime) && isLocked(it, all, st) }
        .sortedBy { it.priority }

    fun skipUntil(p: Postpone, now: LocalDateTime, zone: ZoneId): Long {
        val target: LocalDateTime = when (p) {
            Postpone.LATER -> now.plusMinutes(90)
            Postpone.TOMORROW -> now.toLocalDate().plusDays(1).atStartOfDay()
            Postpone.OTHER_DAY -> now.toLocalDate().plusDays(2).atStartOfDay()
        }
        return target.atZone(zone).toInstant().toEpochMilli()
    }
}
