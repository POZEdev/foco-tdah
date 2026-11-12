package com.gabriel.focotdah.ui

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Budget
import com.gabriel.focotdah.domain.Stats
import java.time.YearMonth

/** Revisão da semana e do mês. Só mostra; não julga. Remarcar é decisão, não falha. */
class WeekScreen(host: Host) : Screen(host) {
    private val today = Today(store)

    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.dp(34), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Voltar", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text("  Semana e mês", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp())

        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        val col = ui.column()
        sv.addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val p = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        p.topMargin = ui.dp(12)
        root.addView(sv, p)

        val log = store.log()
        val todos = store.todos()
        val now = today.now()

        // semana
        val perDay = Stats.minutesByWeekday(log, now, today.zone)
        var total = 0
        var maxDay = 1
        for (m in perDay) { total += m; if (m > maxDay) maxDay = m }
        val week = ui.card(strong = true, padDp = 20)
        week.addView(ui.text("Esta semana · " + Stats.formatMinutes(total), 15f, ui.ink, true))
        week.addView(chart(perDay, maxDay, now.dayOfWeek.value - 1), ui.lp(top = 14))
        col.addView(week, ui.lp(top = 4))

        // o que foi feito
        val counts = Stats.countsThisWeek(log, now, today.zone)
        val done = ui.card()
        done.addView(ui.text("O que você fez", 13f, ui.dim))
        if (counts.isEmpty()) {
            done.addView(ui.text("Ainda nada registrado nesta semana. Tudo bem: a semana ainda está aberta.", 14f, ui.faint), ui.lp(top = 8))
        } else {
            for (t in todos) {
                val n = counts[t.id] ?: 0
                if (n > 0) {
                    done.addView(ui.text(t.title + "  ×" + n, 15f, ui.ink), ui.lp(top = 8))
                }
            }
        }
        col.addView(done, ui.lp(top = 12))

        // mês
        val ym = YearMonth.from(now)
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

        // ideias
        val ideas = store.ideas()
        val box = ui.card()
        box.addView(ui.text("Ideias guardadas · " + ideas.size, 13f, ui.dim))
        if (ideas.isEmpty()) {
            box.addView(ui.text("Nenhuma por enquanto.", 14f, ui.faint), ui.lp(top = 8))
        } else {
            for (i in ideas.takeLast(5)) {
                box.addView(ui.text("• " + i.second, 14f, ui.ink), ui.lp(top = 8))
            }
            val r = ui.row()
            r.addView(ui.pill("Enviar ao Claude", accent = true, small = true) {
                val text = ideas.joinToString("\n") { "- " + it.second }
                Device.shareText(host.activity, "Minhas ideias da semana:\n" + text)
            }, ui.lp(weight = 1.4f, end = 8))
            r.addView(ui.pill("Limpar", small = true) {
                ui.confirmDialog("Limpar ideias?", "Isso apaga as ideias guardadas. Envie ao Claude antes, se quiser.", "Limpar") {
                    store.clearIdeas()
                    host.reload()
                }
            }, ui.lp(weight = 1f))
            box.addView(r, ui.lp(top = 14))
        }
        col.addView(box, ui.lp(top = 12, bottom = 24))

        if (animate) ui.appear(col)
        return root
    }

    /** Sete colunas (segunda a domingo). Hoje em destaque. */
    private fun chart(values: IntArray, maxValue: Int, todayIndex: Int): View {
        val names = listOf("S", "T", "Q", "Q", "S", "S", "D")
        val row = LinearLayout(host.activity)
        row.orientation = LinearLayout.HORIZONTAL
        val full = ui.dp(90)
        for (i in 0 until 7) {
            val colv = LinearLayout(host.activity)
            colv.orientation = LinearLayout.VERTICAL
            colv.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            val h = if (values[i] <= 0) ui.dp(4) else {
                val f = values[i].toFloat() / maxValue.toFloat()
                (full * f).toInt().coerceAtLeast(ui.dp(6))
            }
            val bar = View(host.activity)
            val g = GradientDrawable()
            g.cornerRadius = ui.dp(6).toFloat()
            g.setColor(if (i == todayIndex) ui.accent else 0x40FFFFFF)
            bar.background = g
            val holder = LinearLayout(host.activity)
            holder.gravity = Gravity.BOTTOM
            holder.addView(bar, LinearLayout.LayoutParams(ui.dp(18), h))
            colv.addView(holder, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, full))
            colv.addView(ui.text(names[i], 11f, if (i == todayIndex) ui.ink else ui.faint), ui.lpWrap(top = 6))
            row.addView(colv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        return row
    }
}
