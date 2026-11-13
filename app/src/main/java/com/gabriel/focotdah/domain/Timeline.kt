package com.gabriel.focotdah.domain

/** Um item da linha da noite: uma tarefa (com horário sugerido) ou uma âncora fixa (fim de dia, dormir). */
data class Slot(
    val title: String,
    val id: String?,
    val minutes: Int,
    /** Início sugerido agora (minuto do dia). */
    val start: Int,
    /** Início que estava previsto se tudo tivesse começado na hora. */
    val planned: Int,
    val current: Boolean = false,
    val anchor: Boolean = false
) {
    /** Escorregou por causa de atraso: mostra "era HH:MM". */
    val shifted: Boolean get() = !anchor && start > planned
}

/** A noite inteira: itens em ordem de horário, tempo livre até dormir agora e o que era previsto. */
data class Night(val slots: List<Slot>, val free: Int, val plannedFree: Int, val over: Boolean, val freeFrom: Int = 0)

/**
 * Linha do dia: depois do trabalho cada tarefa ganha um horário sugerido, em sequência,
 * com um respiro entre elas. Se começar atrasado, tudo escorrega junto (em cascata) e o
 * tempo livre até dormir diminui. Só calcula; quem mostra é a tela.
 */
object Timeline {
    const val SLEEP_MIN = 23 * 60
    const val GAP = 10

    /** Tempo de um objetivo de trabalho (botão "Trabalho" de um toque) no expediente. */
    const val WORK_GOAL_MINUTES = 30

    fun roundUp5(min: Int): Int = ((min + 4) / 5) * 5

    fun clock(min: Int): String {
        val m = ((min % 1440) + 1440) % 1440
        val h = m / 60
        val r = m % 60
        return (if (h < 10) "0$h" else "$h") + ":" + (if (r < 10) "0$r" else "$r")
    }

    /** Duração curta: "45 min", "2h", "2h05". */
    fun dur(min: Int): String {
        val m = if (min < 0) 0 else min
        if (m < 60) return "$m min"
        val h = m / 60
        val r = m % 60
        return if (r == 0) "${h}h" else if (r < 10) "${h}h0$r" else "${h}h$r"
    }

    /** Onde a noite começa: meia hora depois do fim do trabalho; em dia sem trabalho, às 9h. */
    fun base(workday: Boolean, workEndHour: Int): Int = if (workday) workEndHour * 60 + 30 else 9 * 60

    /**
     * [pending] em ordem (a tarefa em andamento primeiro). [nowMin] = minuto do dia agora.
     * Âncoras: fim de dia em [endDayHour] e dormir às 23h.
     */
    fun night(nowMin: Int, base: Int, pending: List<Todo>, activeId: String?, endDayHour: Int = EndDay.REMINDER_HOUR): Night {
        val started = nowMin >= base
        var p = base
        var a = if (started) maxOf(roundUp5(nowMin), base) else base
        val tasks = ArrayList<Slot>()
        for ((i, t) in pending.withIndex()) {
            val start = maxOf(a, p)
            val cur = if (activeId != null) t.id == activeId else (started && i == 0)
            tasks.add(Slot(t.title, t.id, t.minutes, start, p, current = cur))
            p += t.minutes + GAP
            a = start + t.minutes + GAP
        }
        val lastEnd = if (tasks.isEmpty()) (if (started) nowMin else base) else a - GAP
        val plannedEnd = if (tasks.isEmpty()) base else p - GAP
        val free = maxOf(0, SLEEP_MIN - maxOf(lastEnd, nowMin))
        val plannedFree = maxOf(0, SLEEP_MIN - plannedEnd)
        val anchors = listOf(
            Slot("Fim de dia", null, 0, endDayHour * 60, endDayHour * 60, anchor = true),
            Slot("Dormir", null, 0, SLEEP_MIN, SLEEP_MIN, anchor = true)
        )
        // tarefas mantêm a ordem; cada âncora entra antes da primeira tarefa que começa depois dela
        val out = ArrayList<Slot>()
        var ai = 0
        for (s in tasks) {
            while (ai < anchors.size && anchors[ai].start <= s.start) { out.add(anchors[ai]); ai++ }
            out.add(s)
        }
        while (ai < anchors.size) { out.add(anchors[ai]); ai++ }
        return Night(out, free, plannedFree, lastEnd > SLEEP_MIN, maxOf(lastEnd, nowMin))
    }
}
