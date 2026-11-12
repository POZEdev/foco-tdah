package com.gabriel.focotdah.ui

import android.content.ClipData
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.view.DragEvent
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.gabriel.focotdah.data.GroupInfo
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Rules

/** Lista de apps por grupo, com a regra de cada grupo (liberado, aviso ou propósito). */
class AppsScreen(host: Host) : Screen(host) {
    private val today = Today(store)
    private var filter = ""

    companion object {
        /** Onde a lista estava, para não voltar ao topo ao mover um app de grupo. */
        var keepY = 0

        /** Grupos escondidos que você pediu para ver mesmo assim (até sair do Foco). */
        val shown = HashSet<String>()
    }

    override fun build(animate: Boolean): View {
        val apps: List<AppInfo> = Device.listApps(host.activity)
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Voltar", small = true) { host.back() }, ui.lpWrap())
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
        val restoreY = if (animate) 0 else keepY
        keepY = restoreY
        sv.setOnScrollChangeListener { _, _, y, _, _ -> keepY = y }
        val list = ui.column()
        sv.addView(list, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val p = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        p.topMargin = ui.dp(10)
        root.addView(sv, p)
        listHolder = list
        appsCache = apps
        scrollHolder = sv

        fill(list, apps)
        root.addView(ui.text("Segure um app e arraste para outro grupo; solte sem mover para ajustar o limite.", 12f, ui.faint), ui.lp(top = 8))
        if (animate) {
            ui.appear(list)
        } else if (restoreY > 0) {
            sv.post { sv.scrollTo(0, restoreY) }
        }
        return root
    }

    private var listHolder: LinearLayout? = null
    private var appsCache: List<AppInfo> = emptyList()
    private var scrollHolder: ScrollView? = null

    // arrastar um app para outro grupo
    private var dragApp: AppInfo? = null
    private var dragFrom: String? = null
    private var dragging = false
    private var dragRawY = 0f
    private val dragHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val autoScroll = object : Runnable {
        override fun run() {
            if (!dragging) return
            val sv = scrollHolder ?: return
            val loc = IntArray(2)
            sv.getLocationOnScreen(loc)
            val y = dragRawY - loc[1]
            val edge = ui.dp(90).toFloat()
            if (y < edge) sv.scrollBy(0, -ui.dp(14))
            else if (y > sv.height - edge) sv.scrollBy(0, ui.dp(14))
            dragHandler.postDelayed(this, 16)
        }
    }

    private fun startDrag(a: AppInfo, from: GroupInfo, row: View) {
        dragApp = a
        dragFrom = from.key
        dragging = true
        row.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        dragHandler.post(autoScroll)
        row.startDragAndDrop(ClipData.newPlainText("app", a.pkg), View.DragShadowBuilder(row), null, 0)
    }

    private fun dropOn(gi: GroupInfo) {
        val a = dragApp ?: return
        if (gi.key == dragFrom) {
            AppMenus.open(host, a) { host.reload() }
        } else {
            store.setGroupKey(a.pkg, gi.key)
            host.toast(a.label + " → " + gi.label)
            val l = listHolder
            if (l != null) fill(l, appsCache)
        }
    }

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
        row.setOnLongClickListener {
            if (store.grouped) startDrag(a, gi, row) else AppMenus.open(host, a) { host.reload() }
            true
        }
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
            if (hidden && q.isEmpty() && items.isNotEmpty() && gi.key !in shown) {
                val c = ui.card(padDp = 14)
                val why = if (gi.base == com.gabriel.focotdah.domain.Group.WORK) "fora do horário de trabalho" else "escondido no modo foco"
                c.addView(ui.text(gi.label + " (" + items.size + "): " + why + " · toque para ver", 13f, ui.faint))
                ui.press(c)
                c.setOnClickListener {
                    shown.add(gi.key)
                    fill(list, apps)
                }
                c.setOnLongClickListener {
                    GroupDialogs.manage(host, gi) { host.reload() }
                    true
                }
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
                GroupDialogs.manage(host, gi) { host.reload() }
                true
            }
            c.addView(head, ui.lp())
            c.setOnDragListener { v, ev ->
                when (ev.action) {
                    DragEvent.ACTION_DRAG_STARTED -> true
                    DragEvent.ACTION_DRAG_ENTERED -> { v.alpha = 0.6f; true }
                    DragEvent.ACTION_DRAG_LOCATION -> {
                        val loc = IntArray(2)
                        v.getLocationOnScreen(loc)
                        dragRawY = loc[1] + ev.y
                        true
                    }
                    DragEvent.ACTION_DRAG_EXITED -> { v.alpha = 1f; true }
                    DragEvent.ACTION_DROP -> { v.alpha = 1f; dropOn(gi); true }
                    DragEvent.ACTION_DRAG_ENDED -> { v.alpha = 1f; dragging = false; true }
                    else -> true
                }
            }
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
}
