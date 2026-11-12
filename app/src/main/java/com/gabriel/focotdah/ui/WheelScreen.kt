package com.gabriel.focotdah.ui

import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Rules

/** Roda de apps: gire para escolher, filtre por grupo no alto. */
class WheelScreen(host: Host) : Screen(host) {
    private val today = Today(store)
    private var selected: String? = null

    override fun build(animate: Boolean): View {
        val apps: List<AppInfo> = Device.listApps(host.activity)
        val mode = today.mode()
        val work = today.work()
        val groups = Groups(store)
        val visible = apps.filter { !Rules.isHidden(groups.of(it.pkg).base, mode, work) }
        val present = groups.all().filter { gi -> visible.any { groups.of(it.pkg).key == gi.key } }
        val order = groups.all().map { it.key }

        val root = ui.column()
        root.setPadding(ui.dp(20), ui.dp(34), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Hoje", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text("  Roda", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp())
        root.addView(ui.text(today.modeLine(), 13f, ui.dim), ui.lp(top = 8))

        val wheel = WheelView(host.activity, ui, store.iconMode != 0)
        val chipRow = ui.row()

        fun load() {
            val list = visible
                .filter { selected == null || groups.of(it.pkg).key == selected }
                .sortedWith(compareBy({ order.indexOf(groups.of(it.pkg).key) }, { it.label.lowercase() }))
                .map { a ->
                    val gi = groups.of(a.pkg)
                    val lim = store.limit(a.pkg)
                    val tag = if (lim == null) "" else if (lim == 0) " · livre" else " · $lim min"
                    WheelItem(a.label, gi.label + tag, a.icon) { AppOpener.open(host, a, gi.base) }
                }
            wheel.setItems(list)
        }

        fun chips() {
            chipRow.removeAllViews()
            val all = ui.pill("Todos", accent = selected == null, small = true) { selected = null; chips(); load() }
            chipRow.addView(all, ui.lpWrap())
            for (gi in present) {
                val p = ui.pill(gi.label, accent = selected == gi.key, small = true) { selected = gi.key; chips(); load() }
                chipRow.addView(p, ui.lpWrap().also { it.leftMargin = ui.dp(8) })
            }
        }
        chips()
        val hs = HorizontalScrollView(host.activity)
        hs.isHorizontalScrollBarEnabled = false
        hs.addView(chipRow, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(hs, ui.lp(top = 12))

        val wp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        wp.topMargin = ui.dp(8)
        root.addView(wheel, wp)
        load()

        root.addView(ui.text("Gire no sentido horário. Toque no centro para abrir.", 12f, ui.faint), ui.lp(top = 4))
        if (animate) ui.appear(root)
        return root
    }
}
