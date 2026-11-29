package com.gabriel.aprumo.ui

import android.app.AlertDialog
import android.content.ClipData
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.DragEvent
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.gabriel.aprumo.device.AppInfo
import com.gabriel.aprumo.device.Device
import com.gabriel.aprumo.domain.Cat
import com.gabriel.aprumo.domain.Group
import com.gabriel.aprumo.domain.Profile

/**
 * Biblioteca de apps no estilo do iPhone: ícones de verdade, grupos como pastas.
 * Segurar um app e soltar em cima de outro cria um grupo; segurar e soltar no mesmo lugar abre o menu do app.
 * Segurar uma pasta abre o menu do grupo.
 */
object AppsGrid {
    private var dragging: String? = null
    private var query = ""

    private fun catColor(u: Ui, c: Cat): Int = when (c) {
        Cat.ESSENTIAL -> u.accent
        Cat.TOOL -> u.work
        Cat.COMM -> Color.parseColor("#25D366")
        Cat.DISTRACTION -> u.warn
    }

    fun screen(a: MainActivity): View {
        val u = a.ui
        val c = Screens.page(a)
        c.addView(u.eyebrow("Apps"))
        c.addView(u.title("Biblioteca"), u.lp(top = 4))
        val search = EditText(a)
        search.hint = "Buscar app"
        search.setHintTextColor(u.faint)
        search.setTextColor(u.ink)
        search.maxLines = 1
        search.inputType = android.text.InputType.TYPE_CLASS_TEXT
        search.background = u.shape(u.glass, 20, u.line)
        search.setPadding(u.dp(16), u.dp(10), u.dp(16), u.dp(10))
        search.setText(query)
        c.addView(search, u.lp(top = 12))
        val gridHost = u.col()
        c.addView(gridHost, u.lp(top = 12))
        val legend = u.row()
        for (cat in Cat.values()) {
            val d = u.text("● ", 12f, catColor(u, cat))
            legend.addView(d)
            legend.addView(u.text(cat.label + "  ", 11f, u.dim))
        }
        c.addView(legend, u.lp(top = 12))
        c.addView(u.text("Segure e arraste um app sobre outro para agrupar. Segure e solte no lugar para ver o tipo e o tempo.", 11f, u.faint), u.lp(top = 6))

        fun build() {
            gridHost.removeAllViews()
            gridHost.addView(grid(a, query.trim().lowercase()))
        }
        build()
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { query = s?.toString() ?: ""; build() }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, af: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
        return c
    }

    private fun grid(a: MainActivity, q: String): View {
        val u = a.ui
        val s = a.store
        val now = System.currentTimeMillis()
        val atWork = s.profile(now) == Profile.WORK
        val apps = Device.listApps(a).filter { !(atWork && s.hiddenAtWork(it.pkg)) }
        val groups = s.groups()
        val inGroup = HashSet<String>()
        for (g in groups) inGroup.addAll(g.members)
        val g = GridLayout(a)
        g.columnCount = 4
        val items = ArrayList<View>()
        if (q.isEmpty()) {
            for (grp in groups) {
                val members = apps.filter { grp.members.contains(it.pkg) }
                if (members.isNotEmpty()) items.add(folderTile(a, grp, members))
            }
            for (app in apps) if (!inGroup.contains(app.pkg)) items.add(appTile(a, app))
        } else {
            for (app in apps) if (app.label.lowercase().contains(q)) items.add(appTile(a, app))
        }
        for (v in items) {
            val lp = GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f))
            lp.width = 0
            lp.setMargins(0, u.dp(6), 0, u.dp(6))
            g.addView(v, lp)
        }
        return g
    }

    private fun tile(a: MainActivity, icon: View, label: String, dot: Int?): LinearLayout {
        val u = a.ui
        val t = u.col()
        t.gravity = Gravity.CENTER_HORIZONTAL
        t.addView(icon, LinearLayout.LayoutParams(u.dp(52), u.dp(52)))
        val tv = u.text(label, 11f, u.ink)
        tv.maxLines = 1
        tv.ellipsize = android.text.TextUtils.TruncateAt.END
        tv.gravity = Gravity.CENTER
        t.addView(tv, u.lp(top = 4))
        if (dot != null) {
            val d = View(a)
            d.background = u.shape(dot, 3)
            val lp = LinearLayout.LayoutParams(u.dp(14), u.dp(4))
            lp.topMargin = u.dp(3)
            t.addView(d, lp)
        }
        t.setPadding(u.dp(2), u.dp(2), u.dp(2), u.dp(2))
        return t
    }

    private fun appTile(a: MainActivity, app: AppInfo): View {
        val u = a.ui
        val iv = ImageView(a)
        val ic = Device.icon(a, app.pkg)
        if (ic != null) iv.setImageDrawable(ic) else iv.setImageDrawable(u.shape(u.colorFor(app.pkg), 12))
        val t = tile(a, iv, app.label, catColor(u, a.store.cat(app.pkg)))
        t.setOnClickListener { Gates.open(a, app) }
        t.setOnLongClickListener {
            dragging = app.pkg
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            val data = ClipData.newPlainText("app", app.pkg)
            it.startDragAndDrop(data, View.DragShadowBuilder(it), null, 0)
            true
        }
        t.setOnDragListener { v, e ->
            when (e.action) {
                DragEvent.ACTION_DRAG_STARTED -> true
                DragEvent.ACTION_DRAG_ENTERED -> { if (dragging != app.pkg) v.alpha = 0.5f; true }
                DragEvent.ACTION_DRAG_EXITED -> { v.alpha = 1f; true }
                DragEvent.ACTION_DROP -> {
                    v.alpha = 1f
                    val src = dragging
                    if (src != null && src != app.pkg) { dragging = null; dropOnApp(a, src, app) }
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    v.alpha = 1f
                    // soltou fora de qualquer alvo: abre o menu do app que estava sendo arrastado
                    if (dragging == app.pkg && !e.result) { dragging = null; appMenu(a, app) }
                    else if (dragging == app.pkg) dragging = null
                    true
                }
                else -> true
            }
        }
        return t
    }

    private fun folderTile(a: MainActivity, grp: Group, members: List<AppInfo>): View {
        val u = a.ui
        val box = GridLayout(a)
        box.columnCount = 2
        box.background = u.shape(Color.parseColor("#26FFFFFF"), 14)
        box.setPadding(u.dp(4), u.dp(4), u.dp(4), u.dp(4))
        for (m in members.take(4)) {
            val iv = ImageView(a)
            val ic = Device.icon(a, m.pkg)
            if (ic != null) iv.setImageDrawable(ic)
            val lp = GridLayout.LayoutParams()
            lp.width = u.dp(21); lp.height = u.dp(21)
            lp.setMargins(u.dp(1), u.dp(1), u.dp(1), u.dp(1))
            box.addView(iv, lp)
        }
        var catDot: Int? = null
        if (grp.cat.isNotEmpty()) {
            try { catDot = catColor(u, Cat.valueOf(grp.cat)) } catch (e: Exception) { }
        }
        val t = tile(a, box, grp.name, catDot)
        t.setOnClickListener { openFolder(a, grp) }
        t.setOnLongClickListener { groupMenu(a, grp); true }
        t.setOnDragListener { v, e ->
            when (e.action) {
                DragEvent.ACTION_DRAG_STARTED -> true
                DragEvent.ACTION_DRAG_ENTERED -> { v.alpha = 0.5f; true }
                DragEvent.ACTION_DRAG_EXITED -> { v.alpha = 1f; true }
                DragEvent.ACTION_DROP -> {
                    v.alpha = 1f
                    val src = dragging
                    if (src != null) { dragging = null; addToGroup(a, grp.id, src) }
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> { v.alpha = 1f; true }
                else -> true
            }
        }
        return t
    }

    // ---------- agrupar ----------
    private fun removeFromAll(list: List<Group>, pkg: String): List<Group> =
        list.map { it.copy(members = it.members.filter { m -> m != pkg }) }

    private fun addToGroup(a: MainActivity, id: Long, pkg: String) {
        val l = removeFromAll(a.store.groups(), pkg).map { if (it.id == id) it.copy(members = it.members + pkg) else it }
        a.store.saveGroups(l)
        a.show("apps")
    }

    private fun dropOnApp(a: MainActivity, src: String, target: AppInfo) {
        val existing = a.store.groupOf(target.pkg)
        if (existing != null) { addToGroup(a, existing.id, src); return }
        val e = EditText(a)
        e.setText("Grupo")
        e.selectAll()
        AlertDialog.Builder(a).setTitle("Nome do grupo").setView(e)
            .setPositiveButton("Criar") { _, _ ->
                val name = e.text.toString().trim().ifEmpty { "Grupo" }
                val base = removeFromAll(removeFromAll(a.store.groups(), src), target.pkg)
                a.store.saveGroups(base + Group(System.currentTimeMillis(), name, "", false, listOf(target.pkg, src)))
                a.show("apps")
            }.setNegativeButton("Cancelar", null).show()
    }

    // ---------- menus ----------
    private fun appMenu(a: MainActivity, app: AppInfo) {
        val s = a.store
        val cat = s.cat(app.pkg)
        val own = s.hasOwnCat(app.pkg)
        val lim = s.limit(app.pkg)
        val grp = s.groupOf(app.pkg)
        val labels = ArrayList<String>()
        val acts = ArrayList<() -> Unit>()
        labels.add("Tipo: " + cat.label + (if (own) "" else " (do grupo ou palpite)") + ". Trocar")
        acts.add { typeDialog(a, app.label, cat) { c -> s.setCat(app.pkg, c); a.show("apps") } }
        labels.add("Tempo: " + (if (lim > 0) lim.toString() + " min" else "padrão do tipo") + ". Trocar")
        acts.add { limitDialog(a, app) }
        labels.add(if (s.hiddenAtWork(app.pkg)) "Mostrar no trabalho" else "Esconder no trabalho")
        acts.add { s.setHiddenAtWork(app.pkg, !s.hiddenAtWork(app.pkg)); a.show("apps") }
        if (own) { labels.add("Voltar à regra do grupo"); acts.add { s.setCat(app.pkg, null); a.show("apps") } }
        if (grp != null) {
            labels.add("Tirar do grupo " + grp.name)
            acts.add { a.store.saveGroups(removeFromAll(a.store.groups(), app.pkg)); a.show("apps") }
        }
        AlertDialog.Builder(a).setTitle(app.label).setItems(labels.toTypedArray()) { _, w -> acts[w]() }.show()
    }

    private fun typeDialog(a: MainActivity, title: String, current: Cat, done: (Cat) -> Unit) {
        val cats = Cat.values()
        val names = cats.map { it.label + ": " + it.hint }.toTypedArray()
        AlertDialog.Builder(a).setTitle("Tipo de " + title).setSingleChoiceItems(names, cats.indexOf(current)) { d, w ->
            done(cats[w]); d.dismiss()
        }.show()
    }

    private fun limitDialog(a: MainActivity, app: AppInfo) {
        val opts = intArrayOf(0, 2, 5, 10, 15, 20, 30)
        val names = opts.map { if (it == 0) "Padrão do tipo" else it.toString() + " min" }.toTypedArray()
        AlertDialog.Builder(a).setTitle("Tempo de " + app.label).setItems(names) { _, w ->
            a.store.setLimit(app.pkg, opts[w]); a.show("apps")
        }.show()
    }

    private fun groupMenu(a: MainActivity, grp: Group) {
        val s = a.store
        val labels = arrayOf(
            "Tipo do grupo: " + (if (grp.cat.isEmpty()) "cada app com o seu" else try { Cat.valueOf(grp.cat).label } catch (e: Exception) { "?" }),
            if (grp.hideWork) "Mostrar no trabalho" else "Esconder no trabalho",
            "Renomear",
            "Desfazer grupo"
        )
        AlertDialog.Builder(a).setTitle(grp.name).setItems(labels) { _, w ->
            fun upd(f: (Group) -> Group) { s.saveGroups(s.groups().map { if (it.id == grp.id) f(it) else it }); a.show("apps") }
            when (w) {
                0 -> {
                    val cats = Cat.values()
                    val nl = ArrayList<String>()
                    nl.add("Cada app com o seu")
                    for (ct in cats) nl.add(ct.label + ": " + ct.hint)
                    val names = nl.toTypedArray()
                    AlertDialog.Builder(a).setTitle("Tipo do grupo").setItems(names) { d, i ->
                        upd { it.copy(cat = if (i == 0) "" else cats[i - 1].name) }
                        d.dismiss()
                    }.show()
                }
                1 -> upd { it.copy(hideWork = !it.hideWork) }
                2 -> {
                    val e = EditText(a); e.setText(grp.name)
                    AlertDialog.Builder(a).setTitle("Novo nome").setView(e)
                        .setPositiveButton("Salvar") { _, _ -> upd { it.copy(name = e.text.toString().trim().ifEmpty { grp.name }) } }
                        .setNegativeButton("Cancelar", null).show()
                }
                else -> { s.saveGroups(s.groups().filter { it.id != grp.id }); a.show("apps") }
            }
        }.show()
    }

    private fun openFolder(a: MainActivity, grp: Group) {
        val u = a.ui
        val apps = Device.listApps(a).filter { grp.members.contains(it.pkg) }
        val c = u.col()
        c.setPadding(u.dp(24), u.dp(36), u.dp(24), u.dp(24))
        c.addView(u.eyebrow("Grupo"))
        c.addView(u.title(grp.name), u.lp(top = 4))
        val g = GridLayout(a)
        g.columnCount = 4
        for (app in apps) {
            val lp = GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f))
            lp.width = 0
            lp.setMargins(0, u.dp(6), 0, u.dp(6))
            val iv = ImageView(a)
            val ic = Device.icon(a, app.pkg)
            if (ic != null) iv.setImageDrawable(ic)
            val t = tile(a, iv, app.label, catColor(u, a.store.cat(app.pkg)))
            t.setOnClickListener { a.closeOverlay(); Gates.open(a, app) }
            t.setOnLongClickListener { a.closeOverlay(); appMenu(a, app); true }
            g.addView(t, lp)
        }
        c.addView(g, u.lp(top = 16))
        c.addView(u.pill("Menu do grupo", small = true) { a.closeOverlay(); groupMenu(a, grp) }, u.lp(top = 14))
        c.addView(u.pill("Fechar", primary = true) { a.closeOverlay() }, u.lp(top = 10))
        a.overlay(c)
    }
}
