package com.gabriel.focotdah.ui

import com.gabriel.focotdah.domain.Water

/** A gota no Hoje: registra a água à mão (copo de 160 ml, dois copos ou outra quantidade) e mostra o total do dia. */
object WaterUi {
    fun show(host: Host) {
        val s = host.store
        val ui = host.ui
        val day = java.time.LocalDate.now().toEpochDay()
        val hour = java.time.LocalDateTime.now().hour
        ui.dialog { box, d ->
            box.addView(ui.text("Água de hoje", 20f, ui.ink, true))
            box.addView(ui.text(Water.message(hour, s.waterToday(day)), 14f, ui.dim), ui.lp(top = 8))
            fun add(ml: Int) {
                s.addWater(day, ml)
                d.dismiss()
                host.toast("Água hoje: " + Water.fmt(s.waterToday(day)))
            }
            val r = ui.row()
            r.addView(ui.pill("+" + Water.GLASS + " ml", accent = true, small = true) { add(Water.GLASS) }, ui.lp(weight = 1f, end = 8))
            r.addView(ui.pill("+" + (Water.GLASS * 2) + " ml", small = true) { add(Water.GLASS * 2) }, ui.lp(weight = 1f))
            box.addView(r, ui.lp(top = 16))
            var typed = ""
            box.addView(ui.input("Outra quantidade em ml (ex.: 250)", "") { typed = it }, ui.lp(top = 12))
            box.addView(ui.pill("Somar", small = true) {
                val v = typed.trim().toIntOrNull()
                if (v != null && v in 1..2000) add(v) else host.toast("Digite só os ml, por exemplo 250.")
            }, ui.lp(top = 8))
            box.addView(ui.pill("Corrigir: tirar " + Water.GLASS + " ml", small = true) { add(-Water.GLASS) }, ui.lp(top = 8))
        }
    }
}
