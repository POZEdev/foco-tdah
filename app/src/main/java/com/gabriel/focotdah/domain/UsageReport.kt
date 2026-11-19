package com.gabriel.focotdah.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/** Um intervalo em que um app ficou na frente da tela. */
data class Use(val pkg: String, val startMs: Long, val endMs: Long)

/** Monta o texto do relatório de uso (puro, sem Android) para ser compartilhado. */
object UsageReport {
    private const val HOUR = 3_600_000L

    /** Soma o tempo por hora do dia (0..23) e quanto caiu dentro do expediente (dias úteis). */
    class Split(val byHour: LongArray, val workMs: Long, val totalMs: Long)

    fun split(uses: List<Use>, zone: ZoneId, workStart: Int, workEnd: Int): Split {
        val byHour = LongArray(24)
        var work = 0L
        var total = 0L
        for (u in uses) {
            var t = u.startMs
            while (t < u.endMs) {
                val z = Instant.ofEpochMilli(t).atZone(zone)
                val next = z.toLocalDate().atStartOfDay(zone).plusHours(z.hour + 1L).toInstant().toEpochMilli()
                val end = minOf(maxOf(next, t + 1), u.endMs)
                val ms = end - t
                byHour[z.hour] += ms
                total += ms
                val weekday = z.dayOfWeek != DayOfWeek.SATURDAY && z.dayOfWeek != DayOfWeek.SUNDAY
                if (weekday && z.hour >= workStart && z.hour < workEnd) work += ms
                t = end
            }
        }
        return Split(byHour, work, total)
    }

    /** Quantas vezes o app foi aberto: usos separados por menos de [gapMs] contam como uma abertura só. */
    fun opens(uses: List<Use>, gapMs: Long = 60_000L): Int {
        var n = 0
        var lastEnd = -1L
        for (u in uses.sortedBy { it.startMs }) {
            if (lastEnd < 0 || u.startMs - lastEnd > gapMs) n++
            lastEnd = maxOf(lastEnd, u.endMs)
        }
        return n
    }

    fun clip(uses: List<Use>, from: Long, to: Long): List<Use> =
        uses.mapNotNull { u ->
            val s = maxOf(u.startMs, from)
            val e = minOf(u.endMs, to)
            if (e > s) Use(u.pkg, s, e) else null
        }

    fun fmt(ms: Long): String {
        val m = (ms + 30_000L) / 60_000L
        return if (m < 60) "$m min" else "${m / 60}h${(m % 60).toString().padStart(2, '0')}"
    }

    fun build(
        uses: List<Use>,
        sessions: List<UsedSession>,
        nowMs: Long,
        zone: ZoneId,
        workStart: Int,
        workEnd: Int,
        label: (String) -> String,
        whatsapp: String = "com.whatsapp",
        extra: List<String> = emptyList()
    ): String {
        val dayStart = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val weekStart = nowMs - 7 * 24 * HOUR
        val today = clip(uses, dayStart, nowMs)
        val week = clip(uses, weekStart, nowMs)
        val sb = StringBuilder()
        val d = Instant.ofEpochMilli(nowMs).atZone(zone)
        sb.append("RELATÓRIO FOCO · ")
            .append(d.dayOfMonth.toString().padStart(2, '0')).append('/')
            .append(d.monthValue.toString().padStart(2, '0')).append(' ')
            .append(d.hour.toString().padStart(2, '0')).append('h')
            .append(d.minute.toString().padStart(2, '0')).append('\n')
        sb.append("Expediente: ${workStart}h às ${workEnd}h, dias úteis\n")
        if (uses.isEmpty()) {
            sb.append("\nSem dados de uso. Confira a permissão \"Acesso ao uso\" em Ajustes.\n")
            return sb.toString()
        }
        section(sb, "HOJE", today, zone, workStart, workEnd, label, whatsapp)
        section(sb, "ÚLTIMOS 7 DIAS", week, zone, workStart, workEnd, label, whatsapp)

        val sw = sessions.filter { it.at >= weekStart }
        if (sw.isNotEmpty()) {
            val st = sw.filter { it.at >= dayStart }
            sb.append("\nSESSÕES DO FOCO (apps abertos com objetivo)\n")
            sb.append("Hoje: ${st.size} · previsto ${st.sumOf { it.planned }} min · real ${st.sumOf { it.actual }} min\n")
            sb.append("7 dias: ${sw.size} · previsto ${sw.sumOf { it.planned }} min · real ${sw.sumOf { it.actual }} min\n")
        }
        extras(sb, week, today, zone, whatsapp)
        if (extra.isNotEmpty()) {
            sb.append("\nOUTROS DADOS DE HOJE\n")
            for (line in extra) sb.append(line).append('\n')
        }
        return sb.toString()
    }

    private fun two(n: Int): String = n.toString().padStart(2, '0')

    /** Uso por dia nos últimos 7 dias (com aberturas do WhatsApp) e primeiro e último uso de hoje. */
    private fun extras(sb: StringBuilder, week: List<Use>, today: List<Use>, zone: ZoneId, whatsapp: String) {
        val names = mapOf(
            DayOfWeek.MONDAY to "seg", DayOfWeek.TUESDAY to "ter", DayOfWeek.WEDNESDAY to "qua",
            DayOfWeek.THURSDAY to "qui", DayOfWeek.FRIDAY to "sex", DayOfWeek.SATURDAY to "sáb", DayOfWeek.SUNDAY to "dom"
        )
        val perDay = week.groupBy { Instant.ofEpochMilli(it.startMs).atZone(zone).toLocalDate() }.toSortedMap()
        if (perDay.isNotEmpty()) {
            sb.append("\nPOR DIA (7 dias)\n")
            for ((day, list) in perDay) {
                sb.append(names[day.dayOfWeek]).append(' ').append(two(day.dayOfMonth)).append('/').append(two(day.monthValue))
                    .append(": ").append(fmt(list.sumOf { it.endMs - it.startMs }))
                val wa = list.filter { it.pkg == whatsapp }
                if (wa.isNotEmpty()) sb.append(" · WhatsApp ").append(opens(wa)).append(" aberturas")
                sb.append('\n')
            }
        }
        if (today.isNotEmpty()) {
            val first = Instant.ofEpochMilli(today.minOf { it.startMs }).atZone(zone)
            val last = Instant.ofEpochMilli(today.maxOf { it.endMs }).atZone(zone)
            sb.append("Primeiro uso hoje: ").append(two(first.hour)).append('h').append(two(first.minute))
                .append(" · último: ").append(two(last.hour)).append('h').append(two(last.minute)).append('\n')
        }
    }

    private fun section(
        sb: StringBuilder, title: String, uses: List<Use>, zone: ZoneId, ws: Int, we: Int,
        label: (String) -> String, whatsapp: String
    ) {
        val sp = split(uses, zone, ws, we)
        sb.append("\n").append(title).append('\n')
        sb.append("Tempo total de celular: ").append(fmt(sp.totalMs)).append('\n')
        val perApp = uses.groupBy { it.pkg }.mapValues { e -> e.value.sumOf { it.endMs - it.startMs } }
            .entries.sortedByDescending { it.value }.take(12)
        for ((pkg, ms) in perApp) sb.append("• ").append(label(pkg)).append(": ").append(fmt(ms)).append('\n')
        val wa = uses.filter { it.pkg == whatsapp }
        if (wa.isNotEmpty()) {
            val ws2 = split(wa, zone, ws, we)
            sb.append("WhatsApp: ").append(opens(wa)).append(" aberturas, ").append(fmt(ws2.totalMs))
                .append(", dentro do expediente ").append(fmt(ws2.workMs))
                .append(" (").append(if (ws2.totalMs > 0) ws2.workMs * 100 / ws2.totalMs else 0).append("%)\n")
        } else sb.append("WhatsApp: sem uso\n")
        val hours = sp.byHour.withIndex().filter { it.value >= 60_000L }.sortedByDescending { it.value }.take(6).sortedBy { it.index }
        if (hours.isNotEmpty()) {
            sb.append("Horas de mais uso: ")
                .append(hours.joinToString(", ") { "${it.index}h (${fmt(it.value)})" }).append('\n')
        }
    }
}
