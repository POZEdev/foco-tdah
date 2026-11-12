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
        val visible = apps.filter {
            val gi = groups.of(it.pkg)
            !Rules.isHidden(gi.base, mode, work) || gi.key in AppsScreen.shown
        }
        val present = groups.all().filter { gi -> visible.any { groups.of(it.pkg).key == gi.key } }
        val order = groups.all().map { it.key }
        val land = ui.landscape()
        // sem "Todos" em pé: abre no último grupo usado (ou no primeiro)
        if (selectedKey == null) selectedKey = store.wheelGroup
        if (selectedKey == null || present.none { it.key == selectedKey }) {
            selectedKey = if (land) null else present.firstOrNull()?.key
        }

        val root = if (land) ui.row() else ui.column()
        root.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(6))
        val side = if (land) ui.column() else root

        val title = ui.row()
        title.addView(ui.text("Apps", 22f, ui.ink, true), ui.lp(weight = 1f))
        val lensBtn = ui.iconButton(ui.lens()) { search(apps, groups) }
        val lensLp = ui.lpWrap()
        lensLp.rightMargin = ui.dp(8)
        title.addView(lensBtn, lensLp)
        if (!land) {
            title.addView(ui.pill("Lista", small = true) { host.open("apps") }, ui.lpWrap())
            val aj = ui.lpWrap()
            aj.leftMargin = ui.dp(8)
            title.addView(ui.pill("Ajustes", small = true) { host.open("settings") }, aj)
        }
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
            // roda pequena dos grupos em cima; a roda grande dos apps embaixo
            val dial = GroupDial(host.activity, ui)
            val startIdx = present.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
            dial.setLabels(present.map { it.label }, startIdx) { i ->
                selectedKey = present[i].key
                store.wheelGroup = present[i].key
                load(false)
            }
            root.addView(dial, ui.lp(top = 6))
            val wp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            wp.topMargin = ui.dp(8)
            root.addView(wheel, wp)
            root.addView(ui.text("Arraste os grupos em cima · gire a roda dos apps", 12f, ui.faint), ui.lp(top = 4))
        }
        load(true)

        if (animate) ui.appear(root)
        return root
    }

    /** Busca pelo nome: digite e toque no app para abrir (respeitando a trava do grupo). */
    private fun search(apps: List<AppInfo>, groups: Groups) {
        ui.dialog { box, d ->
            box.addView(ui.text("Buscar app", 20f, ui.ink, true))
            val results = ui.column()
            fun show(q: String) {
                results.removeAllViews()
                val t = q.trim().lowercase()
                if (t.isEmpty()) return
                val found = apps.filter { it.label.lowercase().contains(t) }.take(8)
                if (found.isEmpty()) {
                    results.addView(ui.text("Nenhum app com esse nome.", 13f, ui.faint), ui.lp(top = 8))
                }
                for (a in found) {
                    val gi = groups.of(a.pkg)
                    results.addView(ui.pill(a.label + "  ·  " + gi.label, small = true) {
                        d.dismiss()
                        lastPkg = a.pkg
                        AppOpener.open(host, a, gi.base)
                    }, ui.lp(top = 8))
                }
            }
            val et = ui.input("Nome do app") { show(it) }
            box.addView(et, ui.lp(top = 12))
            box.addView(results, ui.lp(top = 4))
            box.addView(ui.pill("Fechar", small = true) { d.dismiss() }, ui.lp(top = 14))
            et.requestFocus()
            d.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        }
    }
}
