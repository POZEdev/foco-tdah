package com.gabriel.focotdah.ui

import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.device.Live
import com.gabriel.focotdah.domain.Entry
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Kind
import com.gabriel.focotdah.domain.Rules

/** Abre um app respeitando o grupo e o limite escolhido. Usado pela lista, pela roda e pelos avisos. */
object AppOpener {
    fun open(host: Host, a: AppInfo, g: Group) {
        val today = Today(host.store)
        val hiddenNow = Rules.isHidden(g, today.mode(), today.work())
        val lim = host.store.limit(a.pkg)

        // contato planejado para agora (ligar para os pais, os avós): pergunta antes; só começa se você confirmar
        if (Rules.classify(a.pkg) == Group.COMM && lim != 0) {
            val contact = today.queue().take(3).firstOrNull { it.kind == Kind.CONTACT }
            if (contact != null) {
                val ui = host.ui
                ui.dialog { box, d ->
                    box.addView(ui.text(a.label, 20f, ui.ink, true))
                    box.addView(ui.text("Está na hora de: " + contact.title + ". É isso que você vai fazer agora?", 15f, ui.dim), ui.lp(top = 8))
                    box.addView(ui.pill("Sim, fazer agora (" + contact.minutes + " min)", accent = true) {
                        d.dismiss()
                        host.store.activeId = contact.id
                        host.store.activeUntil = System.currentTimeMillis() + contact.minutes * 60_000L
                        startSession(host, a, contact.title, contact.minutes, null)
                        Device.launch(host.activity, a.pkg)
                    }, ui.lp(top = 16))
                    box.addView(ui.pill("Não, é outra coisa") {
                        d.dismiss()
                        byRule(host, a, g, hiddenNow, lim, today)
                    }, ui.lp(top = 10))
                    box.addView(ui.pill("Voltar", small = true) { d.dismiss() }, ui.lp(top = 10))
                }
                return
            }
        }
        byRule(host, a, g, hiddenNow, lim, today)
    }

    /** Abre pela regra do grupo: direto, com aviso de tempo ou pedindo o objetivo. */
    private fun byRule(host: Host, a: AppInfo, g: Group, hiddenNow: Boolean, lim: Int?, today: Today) {
        when (Rules.entryFor(g, host.store.purposeAll, lim)) {
            Entry.DIRECT -> Device.launch(host.activity, a.pkg)
            Entry.DIRECT_WITH_LIMIT -> {
                val min = Rules.limitMinutes(today.work(), lim)
                startSession(host, a, "", min, today.queue().firstOrNull()?.title)
                host.toast(a.label + ": aviso em " + min + " min.")
                Device.launch(host.activity, a.pkg)
            }
            Entry.PURPOSE -> {
                // objetivo ainda valendo (indo e voltando entre apps): continua sem pedir a frase de novo
                val recent = host.store.recentGoal(a.pkg)
                if (recent != null) {
                    val left = (((recent.second - System.currentTimeMillis()) / 60000L) + 1).toInt()
                    startSession(host, a, recent.first, left, today.queue().firstOrNull()?.title)
                    host.toast("Continuando: " + recent.first)
                    Device.launch(host.activity, a.pkg)
                } else {
                    Dialogs.purpose(host, a, g, hiddenNow, lim)
                }
            }
        }
    }

    /** Começa a contar o tempo do app: aviso de fim, aviso ao vivo e de onde o tempo sai. */
    private fun startSession(host: Host, a: AppInfo, goal: String, minutes: Int, next: String?) {
        val s = host.store
        Device.scheduleTimeUp(host.activity, a.label, minutes)
        s.sessionApp = a.label
        s.sessionStart = System.currentTimeMillis()
        s.sessionPkg = a.pkg
        s.sessionGoal = goal
        s.sessionNext = next
        Live.show(host.activity, a.pkg, a.label, goal, minutes)
    }
}
