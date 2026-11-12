package com.gabriel.focotdah.ui

import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.device.AppInfo

/** Menu de um app (grupo e limite), usado pela lista e pela roda. */
object AppMenus {
    fun open(host: Host, a: AppInfo, onChange: () -> Unit) {
        host.ui.listDialog(a.label, listOf("Mudar grupo", "Limite de tempo")) { i ->
            if (i == 0) changeGroup(host, a, onChange) else changeLimit(host, a, onChange)
        }
    }

    private fun changeLimit(host: Host, a: AppInfo, onChange: () -> Unit) {
        val values: List<Int?> = listOf(null, 0, 5, 10, 15, 20, 30, 45, 60)
        val labels = listOf("Padrão do grupo", "Livre: abre direto, sem limite") + values.drop(2).map { "$it min" }
        val now = host.store.limit(a.pkg)
        val cur = if (now == null) "padrão do grupo" else if (now == 0) "livre" else "$now min"
        host.ui.listDialog("Limite de " + a.label + " (agora: " + cur + ")", labels) { i ->
            host.store.setLimit(a.pkg, values[i])
            onChange()
        }
    }

    private fun changeGroup(host: Host, a: AppInfo, onChange: () -> Unit) {
        val all = Groups(host.store).all()
        val labels = all.map { it.label + " · " + (if (it.custom) "seu grupo" else it.base.hint) } + "＋ Novo grupo"
        host.ui.listDialog("Grupo de " + a.label, labels) { i ->
            if (i < all.size) {
                host.store.setGroupKey(a.pkg, all[i].key)
                onChange()
            } else {
                GroupDialogs.create(host) { key ->
                    host.store.setGroupKey(a.pkg, key)
                    onChange()
                }
            }
        }
    }
}
