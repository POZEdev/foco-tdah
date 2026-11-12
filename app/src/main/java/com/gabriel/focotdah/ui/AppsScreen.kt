package com.gabriel.focotdah.ui

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Entry
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Rules

/** Lista de apps por grupo, com a regra de cada grupo (liberado, aviso ou propósito). */
class AppsScreen(host: Host) : Screen(host) {
    private val today = Today(store)
    private var filter = ""

    override fun build(animate: Boolean): View {
        val apps: List<AppInfo> = Device.listApps(host.activity)
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.dp(34), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Hoje", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text("  Apps", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp())
        root.addView(ui.text(today.modeLine(), 13f, ui.dim), ui.lp(top = 8))

        val search = ui.input("Buscar app") { s ->
            filter = s
            refill(root, apps)
        }
        root.addView(search, ui.lp(top = 12))

        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        val list = ui.column()
        sv.addView(list, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val p = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        p.topMargin = ui.dp(10)
        root.addView(sv, p)
        listHolder = list

        fill(list, apps)
        root.addView(ui.text("Toque longo em um app para mudar o grupo.", 12f, ui.faint), ui.lp(top = 8))
        if (animate) ui.appear(list)
        return root
    }

    private var listHolder: LinearLayout? = null

    private fun refill(root: View, apps: List<AppInfo>) {
        val l = listHolder ?: return
        fill(l, apps)
    }

    private fun groupOf(pkg: String): Group = store.groupOverride(pkg) ?: Rules.classify(pkg)

    private fun fill(list: LinearLayout, apps: List<AppInfo>) {
        list.removeAllViews()
        val mode = today.mode()
        val work = today.work()
        val q = filter.trim().lowercase()
        for (g in Group.values()) {
            val hidden = Rules.isHidden(g, mode, work)
            val items = apps.filter { groupOf(it.pkg) == g && (q.isEmpty() || it.label.lowercase().contains(q)) }
            if (items.isEmpty()) continue
            if (hidden && q.isEmpty()) {
                val c = ui.card(padDp = 14)
                c.addView(ui.text(g.label + ": escondido no modo atual (" + items.size + ")", 13f, ui.faint))
                list.addView(c, ui.lp(top = 10))
                continue
            }
            val c = ui.card(padDp = 16)
            c.addView(ui.text(g.label, 12f, ui.accent, true))
            val hint = if (Rules.needsPurpose(g, store.purposeAll) && !Rules.needsPurpose(g, false)) "propósito rápido antes de abrir" else g.hint
            c.addView(ui.text(hint, 11f, ui.faint), ui.lp(top = 2))
            val counts = items.groupingBy { it.label }.eachCount()
            for (a in items) {
                val shown = if ((counts[a.label] ?: 1) > 1) a.label + " (" + a.pkg.split(".").getOrElse(1) { a.pkg } + ")" else a.label
                val t = ui.text(shown, 18f, if (hidden) ui.faint else ui.ink)
                t.setPadding(0, ui.dp(11), 0, ui.dp(11))
                t.setOnClickListener { openApp(a, g) }
                t.setOnLongClickListener { changeGroup(a); true }
                c.addView(t, ui.lp())
            }
            list.addView(c, ui.lp(top = 10))
        }
    }

    private fun openApp(a: AppInfo, g: Group) {
        val hiddenNow = Rules.isHidden(g, today.mode(), today.work())
        when (Rules.entryFor(g, store.purposeAll)) {
            Entry.DIRECT -> Device.launch(host.activity, a.pkg)
            Entry.DIRECT_WITH_LIMIT -> {
                val min = Rules.commLimitMinutes(today.work())
                Device.scheduleTimeUp(host.activity, a.label, min)
                store.sessionApp = a.label
                store.sessionStart = System.currentTimeMillis()
                host.toast(a.label + ": aviso em " + min + " min.")
                Device.launch(host.activity, a.pkg)
            }
            Entry.PURPOSE -> Dialogs.purpose(host, a, g, hiddenNow)
        }
    }

    private fun changeGroup(a: AppInfo) {
        val groups = Group.values().toList()
        val labels = groups.map { it.label + " · " + it.hint }
        ui.listDialog("Grupo de " + a.label, labels) { i ->
            store.setGroup(a.pkg, groups[i])
            host.reload()
        }
    }
}
