package com.gabriel.focotdah.ui

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Timeline

/** Ideias guardadas: escrever ou falar uma nova, tocar para editar, ✕ para apagar, enviar ao Claude. */
class IdeasScreen(host: Host) : Screen(host) {
    private val today = Today(store)

    companion object {
        /** Ideia aberta para edição (pelo horário em que foi guardada). */
        var editing: Long = -1L
    }

    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.dp(34), ui.dp(20), ui.dp(16))
        val head = ui.row()
        head.addView(ui.pill("‹ Voltar", small = true) { editing = -1L; host.back() }, ui.lpWrap())
        head.addView(ui.text("  Ideias", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp())

        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        val col = ui.column()
        sv.addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val p = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        p.topMargin = ui.dp(12)
        root.addView(sv, p)

        val card = ui.card(padDp = 16)
        val r = ui.row()
        r.gravity = Gravity.CENTER_VERTICAL
        val et = ui.input("Nova ideia…")
        r.addView(et, ui.lp(weight = 1f, end = 8))
        r.addView(ui.pill("+", accent = true) {
            val t = et.text.toString().trim()
            if (t.isNotEmpty()) {
                store.addIdea(t, System.currentTimeMillis())
                host.reload()
            }
        }, ui.lpWrap())
        card.addView(r)
        card.addView(ui.pill("Falar a ideia", small = true) {
            host.voice { t ->
                if (t.isNotBlank()) {
                    store.addIdea(t.trim(), System.currentTimeMillis())
                    host.reload()
                }
            }
        }, ui.lp(top = 10))

        val ideas = store.ideas().reversed()
        if (ideas.isEmpty()) card.addView(ui.text("Nenhuma ideia guardada.", 14f, ui.faint), ui.lp(top = 14))
        for ((t, s) in ideas) {
            if (t == editing) {
                card.addView(editBox(t, s), ui.lp(top = 14))
                continue
            }
            val row = ui.row()
            row.gravity = Gravity.TOP
            val texts = ui.column()
            texts.addView(ui.text(s, 15f, ui.ink))
            texts.addView(ui.text(stamp(t) + " · toque para editar", 12f, ui.faint), ui.lp(top = 4))
            texts.setOnClickListener { editing = t; host.reload() }
            row.addView(texts, ui.lp(weight = 1f, end = 8))
            row.addView(ui.pill("✕", small = true) {
                store.removeIdea(t)
                host.toast("Ideia apagada.")
                host.reload()
            }, ui.lpWrap())
            card.addView(row, ui.lp(top = 16))
        }
        if (ideas.isNotEmpty()) {
            val b = ui.row()
            b.addView(ui.pill("Enviar ao Claude", accent = true, small = true) {
                Device.shareText(host.activity, "Minhas ideias:\n" + store.ideas().joinToString("\n") { "- " + it.second })
            }, ui.lp(weight = 1.4f, end = 8))
            b.addView(ui.pill("Limpar tudo", small = true) {
                ui.confirmDialog("Limpar ideias?", "Isso apaga todas as ideias guardadas. Envie ao Claude antes, se quiser.", "Limpar") {
                    store.clearIdeas()
                    host.reload()
                }
            }, ui.lp(weight = 1f))
            card.addView(b, ui.lp(top = 18))
        }
        col.addView(card)

        if (animate) ui.appear(col)
        return root
    }

    private fun editBox(t: Long, s: String): View {
        val box = ui.card(strong = true, padDp = 14)
        box.addView(ui.text("Editando", 13f, ui.dim))
        val et = ui.input("Ideia", s, multiline = true)
        box.addView(et, ui.lp(top = 8))
        val r = ui.row()
        r.addView(ui.pill("Salvar", accent = true, small = true) {
            val v = et.text.toString().trim()
            if (v.isEmpty()) store.removeIdea(t) else store.updateIdea(t, v)
            editing = -1L
            host.reload()
        }, ui.lp(weight = 1f, end = 8))
        r.addView(ui.pill("Apagar", small = true) {
            store.removeIdea(t)
            editing = -1L
            host.reload()
        }, ui.lp(weight = 1f, end = 8))
        r.addView(ui.pill("Cancelar", small = true) { editing = -1L; host.reload() }, ui.lp(weight = 1f))
        box.addView(r, ui.lp(top = 10))
        return box
    }

    private fun stamp(ms: Long): String {
        val z = java.time.Instant.ofEpochMilli(ms).atZone(today.zone)
        val hm = Timeline.clock(z.hour * 60 + z.minute)
        val d = z.toLocalDate()
        val now = today.now().toLocalDate()
        return if (d == now) "hoje " + hm
            else if (d == now.minusDays(1)) "ontem " + hm
            else d.dayOfMonth.toString() + "/" + d.monthValue + " " + hm
    }
}
