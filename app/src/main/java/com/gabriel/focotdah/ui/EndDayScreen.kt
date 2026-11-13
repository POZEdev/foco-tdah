package com.gabriel.focotdah.ui

import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import com.gabriel.focotdah.domain.EndDay
import com.gabriel.focotdah.domain.Planner
import com.gabriel.focotdah.domain.Postpone
import com.gabriel.focotdah.domain.Stats

/**
 * Fim de dia detalhado: o que foi feito, o que fica para amanhã (sem culpa), o tempo nos apps
 * e uma frase opcional. "Fechar o dia" remarca o que ficou e deixa a tela Hoje em descanso.
 */
class EndDayScreen(host: Host) : Screen(host) {
    private val today = Today(store)

    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Voltar", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text("  Fim de dia", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp())

        val day = today.now().toLocalDate()
        val lines = EndDay.doneOn(store.log(), store.todos(), day, today.zone)

        // o que foi feito
        val done = ui.card(strong = true, padDp = 18)
        done.addView(ui.text("O que você fez hoje · " + Stats.formatMinutes(EndDay.totalMinutes(lines)), 13f, ui.dim))
        if (lines.isEmpty()) {
            done.addView(ui.text("Nada marcado hoje. Tudo bem: amanhã é outro dia.", 15f, ui.ink), ui.lp(top = 8))
        }
        for (l in lines) {
            val r = ui.row()
            r.addView(ui.text("✓  " + l.title, 15f, ui.ink), ui.lp(weight = 1f))
            r.addView(ui.text(Stats.formatMinutes(l.minutes), 12f, ui.faint), ui.lpWrap())
            done.addView(r, ui.lp(top = 8))
        }
        root.addView(done, ui.lp(top = 16))

        // o que ficou: cada um vai para amanhã ou outro dia
        val pending = today.queue().take(5)
        val choice = HashMap<String, Postpone>()
        if (pending.isNotEmpty()) {
            val left = ui.card(padDp = 18)
            left.addView(ui.text("Ficou para depois (sem culpa) · toque para trocar", 13f, ui.dim))
            for (t in pending) {
                choice[t.id] = Postpone.TOMORROW
                val r = ui.row()
                r.addView(ui.text(t.title, 15f, ui.ink), ui.lp(weight = 1f))
                lateinit var p: android.widget.TextView
                p = ui.pill("amanhã", small = true) {
                    val next = if (choice[t.id] == Postpone.TOMORROW) Postpone.OTHER_DAY else Postpone.TOMORROW
                    choice[t.id] = next
                    p.text = if (next == Postpone.TOMORROW) "amanhã" else "outro dia"
                }
                r.addView(p, ui.lpWrap())
                left.addView(r, ui.lp(top = 8))
            }
            root.addView(left, ui.lp(top = 12))
        }

        // apps hoje
        val apps = ui.card(padDp = 18)
        apps.addView(ui.text("Apps hoje", 13f, ui.dim))
        apps.addView(line("Tempo extra (+5 min)", "+" + store.extraToday() + " min"), ui.lp(top = 8))
        apps.addView(line("Avisos guardados", store.held().size.toString()), ui.lp(top = 6))
        val startMs = day.atStartOfDay(today.zone).toInstant().toEpochMilli()
        apps.addView(line("Ideias guardadas hoje", store.ideas().count { it.first >= startMs }.toString()), ui.lp(top = 6))
        root.addView(apps, ui.lp(top = 12))

        // frase opcional
        val dayKey = day.toEpochDay()
        var note = store.dayNotes()[dayKey] ?: ""
        val noteCard = ui.card(padDp = 18)
        noteCard.addView(ui.text("Uma frase sobre hoje (opcional)", 13f, ui.dim))
        noteCard.addView(ui.input("O que deu certo, o que ajustar amanhã", note) { note = it }, ui.lp(top = 8))
        root.addView(noteCard, ui.lp(top = 12))

        root.addView(ui.pill("Fechar o dia e descansar", accent = true) {
            store.setDayNote(dayKey, note.trim())
            for ((id, p) in choice) store.setSkip(id, Planner.skipUntil(p, today.now(), today.zone))
            store.closedDay = dayKey
            com.gabriel.focotdah.device.EndDayAlarm.dismiss(host.activity)
            host.toast("Dia fechado. Bom descanso.")
            host.back()
        }, ui.lp(top = 16))
        root.addView(ui.text("O que ficou vai para o dia escolhido. A frase entra na revisão da semana.", 12f, ui.faint), ui.lp(top = 8, bottom = 20))

        if (animate) ui.appear(root)
        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        sv.addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return sv
    }

    private fun line(label: String, value: String): View {
        val r = ui.row()
        r.addView(ui.text(label, 15f, ui.ink), ui.lp(weight = 1f))
        r.addView(ui.text(value, 15f, ui.ink), ui.lpWrap())
        return r
    }
}
