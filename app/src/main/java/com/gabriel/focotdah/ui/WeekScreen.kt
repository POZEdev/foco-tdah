package com.gabriel.focotdah.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.gabriel.focotdah.device.AppUse
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.device.UsageDay
import com.gabriel.focotdah.device.Watcher
import com.gabriel.focotdah.domain.Budget
import com.gabriel.focotdah.domain.Countdown
import com.gabriel.focotdah.domain.History
import com.gabriel.focotdah.domain.Stats
import com.gabriel.focotdah.domain.Timeline
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Semana e mês, em quatro abas: o que foi feito, em que horários, como cada app entrou e cada objetivo.
 * As setas voltam para semanas anteriores; nada é apagado. Só mostra; não julga.
 */
class WeekScreen(host: Host) : Screen(host) {
    private val today = Today(store)
    private val br = Locale("pt", "BR")
    private val blue = 0xFF7A8DB8.toInt()
    private val green = 0xFF9FE0B8.toInt()

    companion object {
        var tab = 0
        var offset = 0
        var sel = -1
    }

    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.dp(34), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Voltar", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text("  Semana e mês", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp())

        val tabs = ui.row()
        val names = listOf("Feito", "Horários", "Apps", "Objetivos")
        for ((i, n) in names.withIndex()) {
            val p = ui.pill(n, accent = tab == i, small = true) { tab = i; host.reload() }
            p.maxLines = 1
            p.setPadding(ui.dp(2), p.paddingTop, ui.dp(2), p.paddingBottom)
            tabs.addView(p, ui.lp(weight = 1f, end = if (i < 3) 6 else 0))
        }
        root.addView(tabs, ui.lp(top = 12))

        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        val col = ui.column()
        sv.addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val p = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        p.topMargin = ui.dp(4)
        root.addView(sv, p)

        when (tab) {
            1 -> hours(col)
            2 -> apps(col)
            3 -> goals(col)
            else -> done(col)
        }
        col.addView(View(host.activity), LinearLayout.LayoutParams(1, ui.dp(24)))

        if (animate) ui.appear(col)
        return root
    }

    // ---------- datas ----------
    private fun day0(): LocalDate = today.now().toLocalDate()
    private fun start(): LocalDate = History.weekStart(day0(), offset)
    private fun selIndex(): Int = if (sel in 0..6) sel else if (offset == 0) day0().dayOfWeek.value - 1 else 6
    private fun selDay(): LocalDate = start().plusDays(selIndex().toLong())
    private fun dm(d: LocalDate): String = d.dayOfMonth.toString() + "/" + d.monthValue

    private fun dayName(d: LocalDate): String {
        val s = d.format(DateTimeFormatter.ofPattern("EEEE", br)).substringBefore("-")
        return s.replaceFirstChar { it.uppercase() }
    }

    private fun clock(ms: Long): String {
        val z = java.time.Instant.ofEpochMilli(ms).atZone(today.zone)
        return Timeline.clock(z.hour * 60 + z.minute)
    }

    // ---------- aba Feito ----------
    private fun done(col: LinearLayout) {
        val log = store.log()
        val todos = store.todos()
        val per = History.perDay(log, start(), today.zone)
        weekCard(col, per, Stats.formatMinutes(per.sum()))

        val d = selDay()
        val list = History.onDay(log, d, today.zone)
        val card = ui.card(strong = true, padDp = 18)
        card.addView(ui.text(dayName(d) + ", " + dm(d) + " · " + Stats.formatMinutes(list.sumOf { it.minutes }), 13f, ui.dim))
        val skips = store.skipLog().filter { History.dayOf(it.third, today.zone) == d }
        if (list.isEmpty() && skips.isEmpty()) {
            card.addView(ui.text("Nada registrado neste dia.", 14f, ui.faint), ui.lp(top = 8))
        }
        for (e in list) {
            val title = todos.firstOrNull { it.id == e.id }?.title ?: e.title.ifBlank { "Tarefa concluída" }
            card.addView(line("✓ " + clock(e.epochMs) + "  " + title, Stats.formatMinutes(e.minutes), ui.ink), ui.lp(top = 8))
        }
        for (k in skips) {
            card.addView(line("↷ " + k.second + ": remarcado às " + clock(k.third), "", ui.faint), ui.lp(top = 8))
        }
        val u = UsageDay.get(host.activity, store, d, today.zone)
        if (u != null && u.apps.isNotEmpty()) {
            val total = u.apps.values.sumOf { it.total } / 60
            val byNotif = u.apps.values.sumOf { it.nOpens }
            card.addView(ui.text("No celular nesse dia: " + Stats.formatMinutes(total) + " em apps · " + byNotif +
                (if (byNotif == 1) " abertura por aviso" else " aberturas por aviso"), 12f, ui.faint), ui.lp(top = 12))
        }
        col.addView(card, ui.lp(top = 10))

        marks(col)
        month(col)
        review(col)
        val ideas = store.ideas()
        val ic = ui.card()
        val r = ui.row()
        r.gravity = Gravity.CENTER_VERTICAL
        r.addView(ui.text("Ideias guardadas · " + ideas.size, 14f, ui.ink), ui.lp(weight = 1f))
        r.addView(ui.pill("Abrir", small = true) { host.open("ideas") }, ui.lpWrap())
        ic.addView(r)
        col.addView(ic, ui.lp(top = 12))
    }

    // ---------- aba Horários ----------
    private fun hours(col: LinearLayout) {
        val d0 = day0()
        val done = History.heat(store.log(), d0, 4, today.zone)
        val dist = Array(7) { IntArray(24) }
        for (k in 0 until 28) {
            val d = d0.minusDays(k.toLong())
            val u = UsageDay.get(host.activity, store, d, today.zone) ?: continue
            val w = d.dayOfWeek.value - 1
            for (h in 0 until 24) dist[w][h] += u.hours[h]
        }
        val card = ui.card(padDp = 16)
        card.addView(ui.text("Quando você faz as coisas · últimas 4 semanas", 13f, ui.dim))
        card.addView(HeatView(host.activity, ui, done, dist, blue), ui.lp(top = 10))
        val leg = ui.row()
        leg.addView(ui.text("■ tarefas feitas", 11f, ui.accent), ui.lpWrap())
        val l2 = ui.lpWrap()
        l2.leftMargin = ui.dp(14)
        leg.addView(ui.text("■ celular distraindo", 11f, blue), l2)
        card.addView(leg, ui.lp(top = 8))
        col.addView(card, ui.lp(top = 10))

        val ins = ui.card(strong = true, padDp = 16)
        ins.addView(ui.text("O que o Foco percebeu", 13f, ui.dim))
        val hd = History.peakHour(done)
        val hp = History.peakHour(dist)
        if (hd >= 0) ins.addView(ui.text("• Você mais faz as coisas por volta das " + hd + "h.", 15f, ui.ink), ui.lp(top = 8))
        if (hp >= 0) ins.addView(ui.text("• O celular mais distrai por volta das " + hp + "h.", 15f, ui.ink), ui.lp(top = 8))
        if (hd < 0 && hp < 0) ins.addView(ui.text("Ainda sem dados suficientes.", 14f, ui.faint), ui.lp(top = 8))
        ins.addView(ui.text("Com 2 semanas de dados, aparecem aqui frases cruzando o que ficou para depois com o que estava no celular.", 12f, ui.faint), ui.lp(top = 10))
        col.addView(ins, ui.lp(top = 10))
    }

    // ---------- aba Apps ----------
    private fun apps(col: LinearLayout) {
        val s = start()
        val perDay = IntArray(7)
        val agg = HashMap<String, AppUse>()
        var any = false
        for (i in 0 until 7) {
            val u = UsageDay.get(host.activity, store, s.plusDays(i.toLong()), today.zone) ?: continue
            any = true
            perDay[i] = u.hours.sum()
            for ((p, x) in u.apps) {
                val a = agg.getOrPut(p) { AppUse(p) }
                a.goal += x.goal
                a.notif += x.notif
                a.out += x.out
                a.opens += x.opens
                a.nOpens += x.nOpens
            }
        }
        weekCard(col, perDay, Stats.formatMinutes(perDay.sum()) + " distraindo")

        val card = ui.card(padDp = 16)
        card.addView(ui.text("Como cada app entrou", 13f, ui.dim))
        if (!any) {
            val msg = if (!Watcher.accessOn(host.activity)) "Precisa do Acesso ao uso (em Ajustes)."
                else "Sem dados de uso nesta semana. O Android guarda poucos dias; daqui para frente o Foco guarda."
            card.addView(ui.text(msg, 14f, ui.faint), ui.lp(top = 8))
        } else {
            for (a in agg.values.sortedByDescending { it.total }.take(8)) {
                if (a.total < 60) continue
                card.addView(line(label(a.pkg), Stats.formatMinutes(a.total / 60) + " · " + a.opens + (if (a.opens == 1) " vez" else " vezes"), ui.ink), ui.lp(top = 12))
                card.addView(seg(a), ui.lp(top = 5))
            }
            val leg = ui.row()
            leg.addView(ui.text("■ com objetivo", 11f, ui.accent2), ui.lpWrap())
            val l2 = ui.lpWrap()
            l2.leftMargin = ui.dp(10)
            leg.addView(ui.text("■ depois de um aviso", 11f, ui.accent), l2)
            val l3 = ui.lpWrap()
            l3.leftMargin = ui.dp(10)
            leg.addView(ui.text("■ por fora", 11f, blue), l3)
            card.addView(leg, ui.lp(top = 12))
        }
        col.addView(card, ui.lp(top = 10))
    }

    private fun label(pkg: String): String = try {
        val pm = host.activity.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }

    /** Barra dividida: com objetivo, depois de um aviso, por fora. */
    private fun seg(a: AppUse): View {
        val r = LinearLayout(host.activity)
        r.orientation = LinearLayout.HORIZONTAL
        val bg = GradientDrawable()
        bg.cornerRadius = ui.dp(5).toFloat()
        bg.setColor(0x1FFFFFFF)
        r.background = bg
        r.clipToOutline = true
        fun part(v: Int, color: Int) {
            if (v <= 0) return
            val x = View(host.activity)
            x.setBackgroundColor(color)
            r.addView(x, LinearLayout.LayoutParams(0, ui.dp(9), v.toFloat()))
        }
        part(a.goal, ui.accent2)
        part(a.notif, ui.accent)
        part(a.out, blue)
        return r
    }

    // ---------- aba Objetivos ----------
    private fun goals(col: LinearLayout) {
        val s = start()
        val all = store.goals()
        val per = IntArray(7)
        for (g in all) {
            val i = (History.dayOf(g.start, today.zone).toEpochDay() - s.toEpochDay()).toInt()
            if (i in 0..6) per[i] += 1
        }
        weekCard(col, per, per.sum().toString() + (if (per.sum() == 1) " objetivo" else " objetivos"))

        val d = selDay()
        val list = all.filter { History.dayOf(it.start, today.zone) == d }.sortedBy { it.start }
        val now = System.currentTimeMillis()
        val card = ui.card(strong = true, padDp = 16)
        val hr = ui.row()
        hr.addView(ui.text("Objetivos · " + dayName(d) + ", " + dm(d), 13f, ui.dim), ui.lp(weight = 1f))
        if (list.isNotEmpty()) {
            val inTime = list.count { !History.over(it, now) }
            hr.addView(ui.text(list.size.toString() + " · " + inTime + " no tempo", 12f, ui.faint), ui.lpWrap())
        }
        card.addView(hr)
        if (list.isEmpty()) {
            card.addView(ui.text("Nenhum objetivo neste dia. Eles são guardados a partir da versão 6.6.", 14f, ui.faint), ui.lp(top = 8))
        }
        for (g in list) {
            val used = History.used(g, now)
            val r = ui.row()
            r.gravity = Gravity.CENTER_VERTICAL
            r.addView(ui.text(clock(g.start) + "  " + g.label, 14f, ui.ink), ui.lp(weight = 1f, end = 8))
            val txt: String
            val kind: Int
            if (g.source == "trabalho") {
                txt = "trabalho · " + used + " min"
                kind = 0
            } else if (History.over(g, now)) {
                txt = "passou · " + used + " de " + g.asked + (if (g.extra > 0) " (+" + g.extra + ")" else "")
                kind = 2
            } else {
                txt = "no tempo · " + used + " de " + g.asked + " min"
                kind = 1
            }
            r.addView(tag(txt, kind), ui.lpWrap())
            card.addView(r, ui.lp(top = 12))
            val note = if (g.source == "troca") " · trocou o objetivo" else if (g.source == "fora") " · aberto por fora" else ""
            card.addView(ui.text("“" + g.goal + "”" + note, 12f, ui.faint), ui.lp(top = 2))
        }
        col.addView(card, ui.lp(top = 10))
    }

    private fun tag(s: String, kind: Int): View {
        val t = ui.text(s, 11f, if (kind == 1) green else if (kind == 2) ui.accent else ui.dim)
        val g = GradientDrawable()
        g.cornerRadius = ui.dp(10).toFloat()
        g.setColor(if (kind == 1) 0x2E8CDCAA else if (kind == 2) 0x33F5A9C8 else 0x1FFFFFFF)
        t.background = g
        t.setPadding(ui.dp(8), ui.dp(3), ui.dp(8), ui.dp(3))
        return t
    }

    // ---------- peças comuns ----------
    /** Semana com setas (volta para semanas anteriores) e barras por dia; tocar num dia escolhe o dia. */
    private fun weekCard(col: LinearLayout, values: IntArray, what: String) {
        val s = start()
        val e = s.plusDays(6)
        val back = History.weeksBack(store.log(), day0(), today.zone)
        val card = ui.card(padDp = 16)
        val r = ui.row()
        r.gravity = Gravity.CENTER_VERTICAL
        val prev = ui.pill("‹", small = true) { if (offset < back) { offset += 1; sel = -1; host.reload() } }
        if (offset >= back) prev.alpha = 0.3f
        r.addView(prev, ui.lpWrap())
        val mid = ui.column()
        mid.gravity = Gravity.CENTER_HORIZONTAL
        val title = if (s.monthValue == e.monthValue)
            s.dayOfMonth.toString() + " a " + e.dayOfMonth + " de " + e.format(DateTimeFormatter.ofPattern("MMM", br)).replace(".", "")
            else dm(s) + " a " + dm(e)
        val tt = ui.text(title, 17f, ui.ink, true)
        tt.gravity = Gravity.CENTER
        mid.addView(tt, ui.lp())
        val ago = if (offset == 0) "esta semana" else if (offset == 1) "semana passada" else "há " + offset + " semanas"
        val st = ui.text(ago + " · " + what, 12f, ui.faint)
        st.gravity = Gravity.CENTER
        mid.addView(st, ui.lp(top = 2))
        r.addView(mid, ui.lp(weight = 1f))
        val next = ui.pill("›", small = true) { if (offset > 0) { offset -= 1; sel = -1; host.reload() } }
        if (offset == 0) next.alpha = 0.3f
        r.addView(next, ui.lpWrap())
        card.addView(r)
        card.addView(chart(values, selIndex()), ui.lp(top = 12))
        val hint = ui.text("toque num dia", 11f, ui.faint)
        hint.gravity = Gravity.CENTER
        card.addView(hint, ui.lp(top = 6))
        col.addView(card, ui.lp(top = 10))
    }

    /** Sete colunas (segunda a domingo). O dia escolhido em destaque. */
    private fun chart(values: IntArray, selected: Int): View {
        val names = listOf("S", "T", "Q", "Q", "S", "S", "D")
        val maxV = maxOf(1, values.maxOrNull() ?: 1)
        val row = LinearLayout(host.activity)
        row.orientation = LinearLayout.HORIZONTAL
        val full = ui.dp(80)
        for (i in 0 until 7) {
            val colv = LinearLayout(host.activity)
            colv.orientation = LinearLayout.VERTICAL
            colv.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            val h = if (values[i] <= 0) ui.dp(4) else (full * values[i].toFloat() / maxV).toInt().coerceAtLeast(ui.dp(6))
            val bar = View(host.activity)
            val g = if (i == selected) GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(ui.accent, ui.accent2))
                else GradientDrawable()
            g.cornerRadius = ui.dp(7).toFloat()
            if (i != selected) g.setColor(0x40FFFFFF)
            bar.background = g
            val holder = LinearLayout(host.activity)
            holder.gravity = Gravity.BOTTOM
            holder.addView(bar, LinearLayout.LayoutParams(ui.dp(22), h))
            colv.addView(holder, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, full))
            colv.addView(ui.text(names[i], 12f, if (i == selected) ui.accent else ui.faint, i == selected), ui.lpWrap(top = 6))
            colv.setOnClickListener { sel = i; host.reload() }
            row.addView(colv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        return row
    }

    private fun line(left: String, right: String, color: Int): View {
        val r = ui.row()
        r.addView(ui.text(left, 14f, color), ui.lp(weight = 1f, end = 8))
        if (right.isNotEmpty()) r.addView(ui.text(right, 12f, ui.faint), ui.lpWrap())
        return r
    }

    /** Marcos: mudança e Maria Flor. */
    private fun marks(col: LinearLayout) {
        val day = day0()
        val marks = ui.card(padDp = 18)
        marks.addView(ui.text("Marcos", 13f, ui.dim))
        val mv = Countdown.until("a mudança para Resende (28/11)", day, Countdown.moveDate(day))
        if (mv.isNotEmpty()) marks.addView(ui.text(mv, 16f, ui.ink, true), ui.lp(top = 8))
        val birth = store.birthDay
        if (birth <= 0L) {
            marks.addView(ui.text("Maria Flor chega no começo de dezembro.", 15f, ui.ink), ui.lp(top = 8))
            marks.addView(ui.pill("Ela nasceu: marcar a data", accent = true, small = true) {
                val c = java.util.Calendar.getInstance()
                android.app.DatePickerDialog(host.activity, { _, y, m, d ->
                    store.birthDay = LocalDate.of(y, m + 1, d).toEpochDay()
                    host.reload()
                }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show()
            }, ui.lp(top = 12))
        } else {
            val age = Countdown.age(LocalDate.ofEpochDay(birth), day)
            marks.addView(ui.text("Maria Flor tem " + age, 16f, ui.ink, true), ui.lp(top = 8))
            marks.addView(ui.pill("Corrigir a data", small = true) {
                store.birthDay = 0L
                host.reload()
            }, ui.lp(top = 12))
        }
        col.addView(marks, ui.lp(top = 12))
    }

    /** Tempo do mês, por atividade. */
    private fun month(col: LinearLayout) {
        val log = store.log()
        val todos = store.todos()
        val ym = YearMonth.from(today.now())
        val planned = Budget.totalPlanned(todos, ym)
        val doneM = Budget.totalDone(todos, log, ym, today.zone)
        val month = ui.card()
        month.addView(ui.text("Tempo do mês", 13f, ui.dim))
        month.addView(ui.text(Stats.formatMinutes(doneM) + " de " + Stats.formatMinutes(planned), 20f, ui.ink, true), ui.lp(top = 6))
        month.addView(ui.bar(if (planned <= 0) 0f else doneM.toFloat() / planned.toFloat()), ui.lp(top = 10))
        for (t in todos) {
            val pl = Budget.plannedMinutes(t, ym)
            if (pl <= 0) continue
            val dn = Budget.doneMinutes(log, t.id, ym, today.zone)
            month.addView(ui.text(t.title, 13f, ui.dim), ui.lp(top = 14))
            month.addView(ui.bar(dn.toFloat() / pl.toFloat(), 6), ui.lp(top = 6))
            month.addView(ui.text(Stats.formatMinutes(dn) + " de " + Stats.formatMinutes(pl), 11f, ui.faint), ui.lp(top = 4))
        }
        month.addView(ui.text("Abaixo do planejado não é falha: remarcar redistribui o tempo.", 12f, ui.faint), ui.lp(top = 16))
        col.addView(month, ui.lp(top = 12))
    }

    /** Revisão da semana para levar ao Claude. */
    private fun review(col: LinearLayout) {
        val log = store.log()
        val todos = store.todos()
        val now = today.now()
        val day = now.toLocalDate()
        val total = History.perDay(log, History.weekStart(day, 0), today.zone).sum()
        val counts = Stats.countsThisWeek(log, now, today.zone)
        val mv = Countdown.until("a mudança para Resende (28/11)", day, Countdown.moveDate(day))
        val rev = ui.card()
        rev.addView(ui.text("Revisão da semana", 13f, ui.dim))
        rev.addView(ui.text("Copia um resumo (tempo, o que fez, ideias) para conversar com o Claude e ajustar a próxima semana.", 14f, ui.ink), ui.lp(top = 8))
        rev.addView(ui.pill("Copiar revisão", accent = true, small = true) {
            val sb = StringBuilder("Revisão da semana — tempo total: " + Stats.formatMinutes(total) + "\n")
            for (t in todos) {
                val n = counts[t.id] ?: 0
                if (n > 0) sb.append("- " + t.title + " ×" + n + "\n")
            }
            for (i in store.ideas().takeLast(10)) sb.append("Ideia: " + i.second + "\n")
            val since = day.toEpochDay() - 6
            for ((k, v) in store.dayNotes().toSortedMap()) {
                if (k >= since) sb.append("Dia " + LocalDate.ofEpochDay(k).dayOfMonth + ": " + v + "\n")
            }
            if (mv.isNotEmpty()) sb.append(mv + "\n")
            Device.copyText(host.activity, sb.toString())
            host.toast("Copiado. Cole na conversa com o Claude.")
        }, ui.lp(top = 12))
        col.addView(rev, ui.lp(top = 12))
    }
}

/** Mapa de calor: dias (linhas) por hora das 6h às 23h. Rosa = o que você fez; azul = celular distraindo. */
private class HeatView(
    ctx: Context,
    private val ui: Ui,
    private val done: Array<IntArray>,
    private val dist: Array<IntArray>,
    private val blue: Int
) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (150 * d).toInt())
    }

    override fun onDraw(c: Canvas) {
        val left = 16f * d
        val top = 14f * d
        val cols = 18
        val rows = 7
        val cw = (width - left) / cols
        val ch = (height - top) / rows
        tp.textSize = 9.5f * d
        tp.color = ui.faint
        val names = listOf("S", "T", "Q", "Q", "S", "S", "D")
        var maxDone = 1
        var maxDist = 1
        for (r in 0 until rows) for (h in 6 until 24) {
            if (done[r][h] > maxDone) maxDone = done[r][h]
            if (dist[r][h] > maxDist) maxDist = dist[r][h]
        }
        for (k in 0 until cols) if ((k + 6) % 3 == 0) c.drawText((k + 6).toString(), left + k * cw, top - 4f * d, tp)
        for (r in 0 until rows) {
            c.drawText(names[r], 0f, top + r * ch + ch * 0.72f, tp)
            for (k in 0 until cols) {
                val hr = k + 6
                val dn = done[r][hr]
                val ds = dist[r][hr]
                p.color = when {
                    dn > 0 -> alpha(ui.accent, 0.35f + 0.65f * dn / maxDone)
                    ds >= 5 -> alpha(blue, 0.3f + 0.7f * ds / maxDist)
                    else -> 0x14FFFFFF
                }
                val x = left + k * cw
                val y = top + r * ch
                c.drawRoundRect(x + d, y + d, x + cw - d, y + ch - d, 3f * d, 3f * d, p)
            }
        }
    }

    private fun alpha(color: Int, a: Float): Int {
        val v = (a.coerceIn(0f, 1f) * 255).toInt()
        return (v shl 24) or (color and 0x00FFFFFF)
    }
}
