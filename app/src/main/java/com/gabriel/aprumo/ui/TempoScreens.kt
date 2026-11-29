package com.gabriel.aprumo.ui

import android.app.AlertDialog
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.gabriel.aprumo.device.WxFetch
import com.gabriel.aprumo.domain.Place
import com.gabriel.aprumo.domain.Wx
import com.gabriel.aprumo.domain.WxText

/** Previsão: um local em detalhe (próximas horas e dias) e a comparação entre locais. */
object TempoScreens {
    private fun addPlaceDialog(a: MainActivity, back: String) {
        val e = EditText(a)
        e.hint = "Cidade (ex.: Resende)"
        AlertDialog.Builder(a).setTitle("Novo local").setView(e)
            .setPositiveButton("Buscar") { _, _ ->
                val q = e.text.toString().trim()
                if (q.isEmpty()) return@setPositiveButton
                WxFetch.search(q) { p ->
                    if (p == null) a.toast("Não achei essa cidade.")
                    else {
                        val l = a.store.places()
                        if (l.none { it.name == p.name }) a.store.savePlaces(l + p)
                        a.store.mainPlace = p.name
                        if (a.currentScreen() == back) a.show(back)
                    }
                }
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun placeChips(a: MainActivity, selected: (Place) -> Boolean, onTap: (Place) -> Unit, back: String): View {
        val u = a.ui
        val hs = HorizontalScrollView(a)
        hs.isHorizontalScrollBarEnabled = false
        val row = u.row()
        for (p in a.store.places()) {
            val chip = u.chip(p.name, u.accent, selected(p)) { onTap(p) }
            chip.setOnLongClickListener {
                AlertDialog.Builder(a).setTitle(p.name).setItems(arrayOf("Remover local")) { _, _ ->
                    a.store.savePlaces(a.store.places().filter { it.name != p.name })
                    a.show(back)
                }.show()
                true
            }
            row.addView(chip, u.lp(right = 8, width = LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        row.addView(u.chip("+ local", u.dim) { addPlaceDialog(a, back) }, u.lp(width = LinearLayout.LayoutParams.WRAP_CONTENT))
        hs.addView(row)
        return hs
    }

    fun tempo(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val c = Screens.page(a)
        val head = u.row()
        val ht = u.col()
        ht.addView(u.eyebrow("Tempo"))
        ht.addView(u.title("Próximas horas"), u.lp(top = 4))
        head.addView(ht, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(u.chip("Comparar", u.ink) { a.show("comparar") })
        c.addView(head)
        val place = s.mainPlaceOrFirst()
        c.addView(placeChips(a, { it.name == place?.name }, { s.mainPlace = it.name; a.show("tempo") }, "tempo"), u.lp(top = 12))
        if (place == null) {
            c.addView(u.text("Adicione um local com + local.", 14f, u.dim), u.lp(top = 16))
            return c
        }
        val body = u.col()
        c.addView(body, u.lp(top = 12))
        fun fill(w: Wx?) {
            body.removeAllViews()
            if (w == null) {
                body.addView(u.text("Buscando a previsão de " + place.name + "...", 14f, u.dim))
                return
            }
            val card = u.card(Color.parseColor("#1AFFFFFF"), Color.parseColor("#1FFFFFFF"), 28, 20)
            card.addView(u.text(WxText.icon(w.code) + " " + w.temp + "°", 40f, u.ink, true))
            card.addView(u.text(place.name + ", " + WxText.name(w.code).lowercase() + ", sensação " + w.feels + "°", 14f, u.dim), u.lp(top = 4))
            card.addView(u.text(WxText.rainChip(w), 13f, u.accent, true), u.lp(top = 6))
            body.addView(card)
            body.addView(u.text("Próximas horas", 13f, u.dim, true), u.lp(top = 16))
            val hs = HorizontalScrollView(a)
            hs.isHorizontalScrollBarEnabled = false
            val row = u.row()
            for (h in w.hours.take(14)) {
                val col = u.col()
                col.gravity = Gravity.CENTER_HORIZONTAL
                col.background = u.shape(u.glass, 16, u.line)
                col.setPadding(u.dp(10), u.dp(10), u.dp(10), u.dp(10))
                col.addView(u.text(h.hour.toString() + "h", 12f, u.dim))
                col.addView(u.text(WxText.icon(h.code), 18f, u.ink))
                col.addView(u.text(h.temp.toString() + "°", 14f, u.ink, true))
                col.addView(u.text(h.rain.toString() + "%", 11f, if (h.rain >= 50) u.accent else u.faint))
                row.addView(col, u.lp(right = 8, width = LinearLayout.LayoutParams.WRAP_CONTENT))
            }
            hs.addView(row)
            body.addView(hs, u.lp(top = 8))
            body.addView(u.text("Próximos dias", 13f, u.dim, true), u.lp(top = 16))
            for (d in w.days.take(5)) {
                val r = u.row()
                r.background = u.shape(u.glass, 16, u.line)
                r.setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12))
                r.addView(u.text(d.label, 14f, u.ink, true), LinearLayout.LayoutParams(u.dp(60), -2))
                r.addView(u.text(WxText.icon(d.code), 16f, u.ink), LinearLayout.LayoutParams(u.dp(36), -2))
                r.addView(u.text(d.rain.toString() + "% chuva", 12f, if (d.rain >= 50) u.accent else u.faint), LinearLayout.LayoutParams(0, -2, 1f))
                r.addView(u.text(d.min.toString() + "° / " + d.max + "°", 14f, u.ink, true))
                body.addView(r, u.lp(top = 8))
            }
            body.addView(u.text("Dados: Open-Meteo. Segure um local para removê-lo.", 11f, u.faint), u.lp(top = 14))
        }
        fill(WxFetch.cached(s, place))
        WxFetch.refresh(s, place, false) { w -> if (a.currentScreen() == "tempo") fill(w) }
        return c
    }

    private fun selectedNames(a: MainActivity): List<String> {
        val raw = a.store.comparePlaces
        val all = a.store.places().map { it.name }
        val sel = raw.split("|").filter { it in all }
        return if (sel.isEmpty()) all.take(2) else sel
    }

    fun comparar(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val c = Screens.page(a)
        val head = u.row()
        val ht = u.col()
        ht.addView(u.eyebrow("Tempo"))
        ht.addView(u.title("Comparar locais"), u.lp(top = 4))
        head.addView(ht, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(u.chip("Voltar", u.ink) { a.show("tempo") })
        c.addView(head)
        val sel = selectedNames(a)
        c.addView(placeChips(a, { it.name in sel }, { p ->
            val now = selectedNames(a)
            val nxt = if (p.name in now) now - p.name else now + p.name
            s.comparePlaces = nxt.joinToString("|")
            a.show("comparar")
        }, "comparar"), u.lp(top = 12))
        c.addView(u.text("Toque para escolher quais locais comparar.", 12f, u.faint), u.lp(top = 8))
        val places = s.places().filter { it.name in sel }
        val body = u.col()
        c.addView(body, u.lp(top = 12))
        fun fill() {
            body.removeAllViews()
            val data = places.map { Pair(it, WxFetch.cached(s, it)) }
            val hdr = u.row()
            hdr.addView(u.text("", 12f, u.dim), LinearLayout.LayoutParams(u.dp(52), -2))
            for ((p, _) in data) hdr.addView(u.text(p.name, 13f, u.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
            body.addView(hdr)
            fun line(label: String, f: (Wx) -> String) {
                val r = u.row()
                r.background = u.shape(u.glass, 14, u.line)
                r.setPadding(u.dp(12), u.dp(10), u.dp(12), u.dp(10))
                r.addView(u.text(label, 12f, u.dim, true), LinearLayout.LayoutParams(u.dp(52), -2))
                for ((_, w) in data) r.addView(u.text(if (w == null) "..." else f(w), 13f, u.ink), LinearLayout.LayoutParams(0, -2, 1f))
                body.addView(r, u.lp(top = 8))
            }
            line("Agora") { WxText.icon(it.code) + " " + it.temp + "°" }
            line("Chuva") { WxText.rainChip(it) }
            line("Hoje") { w -> w.days.firstOrNull()?.let { it.min.toString() + "° / " + it.max + "°" } ?: "-" }
            for (i in 1..4) {
                val lbl = data.firstNotNullOfOrNull { it.second?.days?.getOrNull(i)?.label } ?: ""
                line(lbl) { w -> w.days.getOrNull(i)?.let { WxText.icon(it.code) + " " + it.min + "°/" + it.max + "°" } ?: "-" }
            }
        }
        fill()
        for (p in places) WxFetch.refresh(s, p, false) { _ -> if (a.currentScreen() == "comparar") fill() }
        return c
    }
}
