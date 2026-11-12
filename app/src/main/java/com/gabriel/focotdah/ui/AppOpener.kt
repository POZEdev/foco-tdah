package com.gabriel.focotdah.ui

import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Entry
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Rules

/** Abre um app respeitando o grupo e o limite escolhido. Usado pela lista e pela roda. */
object AppOpener {
    fun open(host: Host, a: AppInfo, g: Group) {
        val today = Today(host.store)
        val hiddenNow = Rules.isHidden(g, today.mode(), today.work())
        val lim = host.store.limit(a.pkg)
        when (Rules.entryFor(g, host.store.purposeAll, lim)) {
            Entry.DIRECT -> Device.launch(host.activity, a.pkg)
            Entry.DIRECT_WITH_LIMIT -> {
                val min = Rules.limitMinutes(today.work(), lim)
                Device.scheduleTimeUp(host.activity, a.label, min)
                host.store.sessionApp = a.label
                host.store.sessionStart = System.currentTimeMillis()
                com.gabriel.focotdah.device.Live.show(host.activity, a.pkg, a.label, "", min)
                host.toast(a.label + ": aviso em " + min + " min.")
                Device.launch(host.activity, a.pkg)
            }
            Entry.PURPOSE -> Dialogs.purpose(host, a, g, hiddenNow, lim)
        }
    }
}
