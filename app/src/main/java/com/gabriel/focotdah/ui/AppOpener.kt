package com.gabriel.focotdah.ui

import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.device.Live
import com.gabriel.focotdah.domain.Entry
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Rules

/** Abre um app respeitando o grupo e o limite escolhido. Usado pela lista, pela roda e pelos avisos. */
object AppOpener {
    fun open(host: Host, a: AppInfo, g: Group) {
        val today = Today(host.store)
        val hiddenNow = Rules.isHidden(g, today.mode(), today.work())
        val lim = host.store.limit(a.pkg)
        // nada começa sozinho: ligar para alguém é uma tarefa da linha do dia, e o "Começar agora" libera o WhatsApp
        byRule(host, a, g, hiddenNow, lim, today)
    }

    /** Abre pela regra do grupo: direto, com aviso de tempo ou pedindo o objetivo. */
    private fun byRule(host: Host, a: AppInfo, g: Group, hiddenNow: Boolean, lim: Int?, today: Today) {
        val entry = Rules.gate(a.pkg, Rules.entryFor(g, host.store.purposeAll, lim), lim, host.store.commLiberated(), today.work())
        when (entry) {
            Entry.DIRECT -> Device.launch(host.activity, a.pkg)
            Entry.DIRECT_WITH_LIMIT -> {
                val min = Rules.limitMinutes(today.work(), lim)
                startSession(host, a, "", min, today.queue().firstOrNull()?.title)
                host.toast(a.label + ": aviso em " + min + " min.")
                Device.launch(host.activity, a.pkg)
            }
            Entry.WAIT -> {
                // WhatsApp no expediente: espera de 1 minuto, sem frase. Sem "Aparecer por cima", pede o objetivo como antes
                if (android.provider.Settings.canDrawOverlays(host.activity)) {
                    com.gabriel.focotdah.device.Cover.showWait(host.activity, a.pkg, a.label, 60, 5, true)
                } else {
                    Dialogs.purpose(host, a, g, hiddenNow, lim)
                }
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
