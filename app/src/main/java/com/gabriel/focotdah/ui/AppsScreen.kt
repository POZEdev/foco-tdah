package com.gabriel.focotdah.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.gabriel.focotdah.data.GroupInfo
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Rules

/** Lista de apps por grupo, com a regra de cada grupo (liberado, aviso ou propósito). */
class AppsScreen(host: Host) : Screen(host) {
    private val today = Today(store)
    private var filter = ""

    override fun build(animate: Boolean): View {
        val apps: List<AppInfo> = Device.listApps(host.activity)
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Hoje", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text("  Apps", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp())
        if (!ui.landscape()) root.addView(ui.text(today.modeLine(), 13f, ui.dim), ui.lp(top = 8))

        val tools = ui.row()
        tools.addView(ui.pill(if (store.grouped) "Ver A–Z" else "Ver grupos", small = true) {
            store.grouped = !store.grouped
            host.reload()
        }, ui.lpWrap())
        tools.addView(ui.pill("Roda", small = true) { host.open("wheel") }, ui.lpWrap().also { it.leftMargin = ui.dp(8) })
        if (store.grouped) {
            val keys = Groups(store).all().map { it.key }
            tools.addView(ui.pill(if (keys.all { store.isCollapsed(it) }) "Abrir tudo" else "Recolher tudo", small = true) {
                val collapse = !keys.all { store.isCollapsed(it) }
                for (k in keys) store.setCollapsed(k, collapse)
                host.reload()
            }, ui.lpWrap().also { it.leftMargin = ui.dp(8) })
        }
        root.addView(tools, ui.lp(top = 10))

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
        root.addView(ui.text("Toque longo em um app: grupo ou limite. Em um grupo seu: renomear ou excluir.", 12f, ui.faint), ui.lp(top = 8))
        if (animate) ui.appear(list)
        return root
    }

    private var listHolder: LinearLayout? = null

    private fun refill(root: View, apps: List<AppInfo>) {
        val l = listHolder ?: return
        fill(l, apps)
    }

    private var groups = Groups(store)

    private fun limitTag(pkg: String): String {
        val l = store.limit(pkg) ?: return ""
        return if (l == 0) "livre" else "$l min"
    }

    private fun appRow(a: AppInfo, gi: GroupInfo, hidden: Boolean, counts: Map<String, Int>, showGroup: Boolean): View {
        val row = ui.row()
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, ui.dp(8), 0, ui.dp(8))
        if (store.iconMode != 2 && a.icon != null) {
            val iv = ImageView(host.activity)
            iv.setImageDrawable(a.icon)
            if (store.iconMode == 1) {
                val cm = ColorMatrix()
                cm.setSaturation(0f)
                iv.colorFilter = ColorMatrixColorFilter(cm)
            }
            iv.alpha = if (hidden) 0.4f else 0.85f
            val lp = LinearLayout.LayoutParams(ui.dp(26), ui.dp(26))
            lp.rightMargin = ui.dp(12)
            row.addView(iv, lp)
        }
        val shown = if ((counts[a.label] ?: 1) > 1) a.label + " (" + a.pkg.split(".").getOrElse(1) { a.pkg } + ")" else a.label
        val t = ui.text(shown, 17f, if (hidden) ui.faint else ui.ink)
        row.addView(t, ui.lp(weight = 1f))
        val tag = (if (showGroup) gi.label else "") + (if (limitTag(a.pkg).isNotEmpty()) (if (showGroup) " · " else "") + limitTag(a.pkg) else "")
        if (tag.isNotEmpty()) row.addView(ui.text(tag, 11f, ui.faint), ui.lpWrap())
        row.setOnClickListener { AppOpener.open(host, a, gi.base) }
        row.setOnLongClickListener { appMenu(a); true }
        return row
    }

    private fun fill(list: LinearLayout, apps: List<AppInfo>) {
        list.removeAllViews()
        groups = Groups(store)
        val mode = today.mode()
        val work = today.work()
        val q = filter.trim().lowercase()
        val matches = apps.filter { q.isEmpty() || it.label.lowercase().contains(q) }
        val counts = matches.groupingBy { it.label }.eachCount()

        if (!store.grouped) {
            if (matches.isEmpty()) return
            val c = ui.card(padDp = 16)
            for (a in matches) {
                val gi = groups.of(a.pkg)
                c.addView(appRow(a, gi, Rules.isHidden(gi.base, mode, work), counts, true), ui.lp())
            }
            list.addView(c, ui.lp(top = 10))
            return
        }

        for (gi in groups.all()) {
            val hidden = Rules.isHidden(gi.base, mode, work)
            val items = matches.filter { groups.of(it.pkg).key == gi.key }
            if (items.isEmpty() && (!gi.custom || q.isNotEmpty())) continue
            if (hidden && q.isEmpty() && items.isNotEmpty()) {
                val c = ui.card(padDp = 14)
                c.addView(ui.text(gi.label + ": escondido no modo atual (" + items.size + ")", 13f, ui.faint))
                list.addView(c, ui.lp(top = 10))
                continue
            }
            val collapsed = q.isEmpty() && store.isCollapsed(gi.key)
            val c = ui.card(padDp = 16)
            val head = ui.row()
            head.addView(ui.text(gi.label + " (" + items.size + ")", 13f, ui.accent, true), ui.lp(weight = 1f))
            head.addView(ui.text(if (collapsed) "▸" else "▾", 14f, ui.dim), ui.lpWrap())
            head.setPadding(0, ui.dp(2), 0, ui.dp(2))
            head.setOnClickListener {
                store.setCollapsed(gi.key, !store.isCollapsed(gi.key))
                fill(list, apps)
            }
            head.setOnLongClickListener {
                if (gi.custom) GroupDialogs.manage(host, gi) { host.reload() }
                else host.toast("Grupos de fábrica não podem ser alterados.")
                true
            }
            c.addView(head, ui.lp())
            if (!collapsed) {
                val g = gi.base
                val hint = if (items.isEmpty()) "vazio: mova apps para cá com toque longo no app"
                    else if (Rules.needsPurpose(g, store.purposeAll) && !Rules.needsPurpose(g, false)) "propósito rápido antes de abrir"
                    else g.hint
                c.addView(ui.text(hint, 11f, ui.faint), ui.lp(top = 2, bottom = 4))
                for (a in items) c.addView(appRow(a, gi, hidden, counts, false), ui.lp())
            }
            list.addView(c, ui.lp(top = 10))
        }
    }

    private fun appMenu(a: AppInfo) {
        ui.listDialog(a.label, listOf("Mudar grupo", "Limite de tempo")) { i ->
            if (i == 0) changeGroup(a) else changeLimit(a)
        }
    }

    private fun changeLimit(a: AppInfo) {
        val values: List<Int?> = listOf(null, 0, 5, 10, 15, 20, 30, 45, 60)
        val labels = listOf("Padrão do grupo", "Livre: abre direto, sem limite") + values.drop(2).map { "$it min" }
        val now = store.limit(a.pkg)
        val cur = if (now == null) "padrão do grupo" else if (now == 0) "livre" else "$now min"
        ui.listDialog("Limite de " + a.label + " (agora: " + cur + ")", labels) { i ->
            store.setLimit(a.pkg, values[i])
            host.reload()
        }
    }

    private fun changeGroup(a: AppInfo) {
        val all = Groups(store).all()
        val labels = all.map { it.label + " · " + (if (it.custom) "seu grupo" else it.base.hint) } + "＋ Novo grupo"
        ui.listDialog("Grupo de " + a.label, labels) { i ->
            if (i < all.size) {
                store.setGroupKey(a.pkg, all[i].key)
                host.reload()
            } else {
                GroupDialogs.create(host) { key ->
                    store.setGroupKey(a.pkg, key)
                    host.reload()
                }
            }
        }
    }
}
