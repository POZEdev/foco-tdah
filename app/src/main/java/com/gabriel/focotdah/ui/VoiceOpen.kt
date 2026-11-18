package com.gabriel.focotdah.ui

import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Entry
import com.gabriel.focotdah.domain.Rules
import com.gabriel.focotdah.domain.Said
import com.gabriel.focotdah.domain.Voice

/**
 * Microfone único: fale o app e para quê ("YouTube, culto de hoje"), ou "ideia, ..." para a lâmpada.
 * Se falar só o app, o microfone abre de novo para o objetivo, sem precisar tocar.
 */
object VoiceOpen {
    fun start(host: Host) {
        host.voice { t -> handle(host, t) }
    }

    fun handle(host: Host, text: String) {
        val apps = Device.listApps(host.activity)
        val said = Voice.parse(text, apps.map { Pair(it.pkg, it.label) })
        if (said is Said.Idea) {
            host.store.addIdea(said.text, System.currentTimeMillis())
            host.toast("Ideia guardada: " + said.text)
            return
        }
        if (said is Said.App) {
            val a = apps.firstOrNull { it.pkg == said.pkg } ?: return
            val g = Groups(host.store).of(a.pkg).base
            val lim = host.store.limit(a.pkg)
            val today = Today(host.store)
            val needs = Rules.gate(a.pkg, Rules.entryFor(g, host.store.purposeAll, lim), lim, host.store.commLiberated(), today.work()) == Entry.PURPOSE && host.store.recentGoal(a.pkg) == null
            if (needs) {
                Dialogs.purpose(host, a, g, Rules.isHidden(g, today.mode(), today.work()), lim,
                    prefill = said.purpose, auto = true, listen = said.purpose.isBlank(), noSearch = said.justOpen)
            } else {
                AppOpener.open(host, a, g)
            }
            return
        }
        val ui = host.ui
        ui.dialog { box, d ->
            box.addView(ui.text("Não entendi qual app", 20f, ui.ink, true))
            box.addView(ui.text("Ouvi: “" + text.trim() + "”", 15f, ui.dim), ui.lp(top = 8))
            box.addView(ui.pill("Guardar como ideia", accent = true) {
                d.dismiss()
                host.store.addIdea(text.trim(), System.currentTimeMillis())
                host.toast("Ideia guardada.")
            }, ui.lp(top = 16))
            box.addView(ui.pill("Falar de novo") { d.dismiss(); start(host) }, ui.lp(top = 10))
            box.addView(ui.pill("Cancelar", small = true) { d.dismiss() }, ui.lp(top = 10))
        }
    }
}
