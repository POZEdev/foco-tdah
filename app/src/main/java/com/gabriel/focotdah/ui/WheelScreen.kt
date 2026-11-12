package com.gabriel.focotdah.ui

import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Rules

/**
 * Roda de apps: gire para escolher, filtre por grupo, segure o centro para ajustar grupo e limite.
 * Deslize fora da roda para trocar de tela. Deitado, o menu fica ao lado da roda.
 */
class WheelScreen(host: Host) : Screen(host) {
    private val today = Today(store)

    companion object {
        /** Lembra o filtro e o app em foco ao voltar para a roda. */
        var selectedKey: String? = null
        var lastPkg: String? = null
    }

    override fun build(animate: Boolean): View {
        val apps: List<AppInfo> = Device.listApps(host.activity)
        val mode = today.mode()
        val work = today.work()
        val groups = Groups(store)
        val visible = apps.filter { !Rules.isHidden(groups.of(it.pkg).base, mode, work) }
        val present = groups.all().filter { gi -> visible.any { groups.of(it.pkg).key == gi.key } }
        val order = groups.all().map { it.key }
        val land = ui.landscape()
        if (selectedKey != null && present.none { it.key == selectedKey }) selectedKey = null

        val root = if (land) ui.row() else ui.column()
        root.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(16))
        val side = if (land) ui.column() else root

        val title = ui.row()
        title.addView(ui.text("Roda", 22f, ui.ink, true), ui.lp(weight = 1f))
        if (!land) title.addView(ui.text(today.modeLine(), 13f, ui.dim), ui.lpWrap())
        side.addView(title, ui.lp())

        val wheel = WheelView(host.activity, ui, store.iconMode != 0)
        val chipRow = if (land) ui.column() else ui.row()

        fun load(restore: Boolean) {
            val list = visible
                .filter { selectedKey == null || groups.of(it.pkg).key == selectedKey }
                .sortedWith(compareBy({ order.indexOf(groups.of(it.pkg).key) }, { it.label.lowercase() }))
            val items = list.map { a ->
                val gi = groups.of(a.pkg)
                val lim = store.limit(a.pkg)
                val tag = if (lim == null) "" else if (lim == 0) " · livre" else " · $lim min"
                WheelItem(a.label, gi.label + tag, a.icon,
                    { lastPkg = a.pkg; AppOpener.open(host, a, gi.base) },
                    { lastPkg = a.pkg; AppMenus.open(host, a) { host.reload() } })
            }
            val start = if (restore) list.indexOfFirst { it.pkg == lastPkg }.coerceAtLeast(0) else 0
            wheel.setItems(items, start)
        }

        fun chipLp(): LinearLayout.LayoutParams =
            if (land) ui.lp(top = 8) else ui.lpWrap().also { it.leftMargin = ui.dp(8) }

        fun chips() {
            chipRow.removeAllViews()
            val all = ui.pill("Todos", accent = selectedKey == null, small = true) { selectedKey = null; chips(); load(false) }
            chipRow.addView(all, if (land) ui.lp(top = 8) else ui.lpWrap())
            for (gi in present) {
                val p = ui.pill(gi.label, accent = selectedKey == gi.key, small = true) { selectedKey = gi.key; chips(); load(false) }
                chipRow.addView(p, chipLp())
            }
        }
        chips()

        if (land) {
            side.addView(ui.pill("‹ Hoje", small = true) { host.back() }, ui.lp(top = 8))
            side.addView(ui.pill("Lista de apps", small = true) { host.open("apps") }, ui.lp(top = 8))
            side.addView(ui.pill("Ajustes", small = true) { host.open("settings") }, ui.lp(top = 8))
            val sv = ScrollView(host.activity)
            sv.isVerticalScrollBarEnabled = false
            sv.tag = "noswipe"
            sv.addView(chipRow, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            side.addView(sv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            root.addView(side, LinearLayout.LayoutParams(ui.dp(190), ViewGroup.LayoutParams.MATCH_PARENT))
            val wp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            wp.leftMargin = ui.dp(12)
            root.addView(wheel, wp)
        } else {
            val hs = HorizontalScrollView(host.activity)
            hs.isHorizontalScrollBarEnabled = false
            hs.tag = "noswipe"
            hs.addView(chipRow, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(hs, ui.lp(top = 12))
            val wp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            wp.topMargin = ui.dp(8)
            root.addView(wheel, wp)
            root.addView(ui.text("Gire a roda · deslize fora dela para trocar de tela", 12f, ui.faint), ui.lp(top = 4))
            val dock = ui.row()
            dock.addView(ui.pill("‹ Hoje") { host.back() }, ui.lp(weight = 1f, end = 8))
            dock.addView(ui.pill("Lista") { host.open("apps") }, ui.lp(weight = 1f, end = 8))
            dock.addView(ui.pill("Ajustes") { host.open("settings") }, ui.lp(weight = 1f))
            root.addView(dock, ui.lp(top = 10))
        }
        load(true)

        if (animate) ui.appear(root)
        return root
    }
}
