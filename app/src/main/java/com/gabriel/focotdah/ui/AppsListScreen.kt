package com.gabriel.focotdah.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Rules

/** Seletor roda / lista no topo de Apps. Lembra o último modo escolhido. */
object AppsSeg {
    fun view(host: Host, list: Boolean): View {
        val ui = host.ui
        val icons = Icons(ui)
        val box = ui.row()
        box.background = ui.glass(22)
        box.setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3))
        fun cell(kind: String, on: Boolean, toList: Boolean): View =
            ui.iconButton(icons.view(kind, if (on) ui.dark else ui.dim), accent = on, bare = !on, size = 20, pad = 7) {
                if (!on) (host.activity as? MainActivity)?.setAppsList(toList)
            }
        box.addView(cell("wheel", !list, false), ui.lpWrap())
        box.addView(cell("list", list, true), ui.lpWrap())
        return box
    }
}

/** Apps em lista: grupos em ordem alfabética de um lado e, do outro, os apps do grupo (também A–Z). */
class AppsListScreen(host: Host) : Screen(host) {
    private val today = Today(store)

    companion object {
        var selected: String? = null
    }

    override fun build(animate: Boolean): View {
        val apps: List<AppInfo> = Device.listApps(host.activity)
        val mode = today.mode()
        val work = today.work()
        val groups = Groups(store)
        val collator = java.text.Collator.getInstance(java.util.Locale("pt", "BR"))
        val visible = apps.filter {
            val gi = groups.of(it.pkg)
            !Rules.isHidden(gi.base, mode, work) || gi.key in AppsScreen.shown
        }
        val present = groups.all()
            .filter { gi -> visible.any { groups.of(it.pkg).key == gi.key } }
            .sortedWith(compareBy(collator) { it.label })
        if (selected == null || present.none { it.key == selected }) selected = present.firstOrNull()?.key

        val land = ui.landscape()
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(6))

        var query = ""
        var onLens: () -> Unit = {}
        val title = ui.row()
        title.addView(ui.text("Apps", 22f, ui.ink, true), ui.lp(weight = 1f))
        title.addView(AppsSeg.view(host, true), ui.lpWrap().also { it.rightMargin = ui.dp(8) })
        title.addView(ui.iconButton(Icons(ui).view("lens", ui.ink), size = 20, pad = 8) { onLens() }, ui.lpWrap())
        root.addView(title, ui.lp())

        val groupsCol = ui.column()
        val appsCol = ui.column()

        fun fillApps() {
            appsCol.removeAllViews()
            val q = query.trim().lowercase()
            val list = (if (q.isNotEmpty()) visible.filter { it.label.lowercase().contains(q) }
                else visible.filter { groups.of(it.pkg).key == selected })
                .sortedWith(compareBy(collator) { it.label })
            for (a in list) {
                val gi = groups.of(a.pkg)
                val row = ui.row()
                row.setPadding(ui.dp(10), ui.dp(9), ui.dp(10), ui.dp(9))
                row.background = ui.glass(16)
                if (store.iconMode != 2 && a.icon != null) {
                    val iv = ImageView(host.activity)
                    iv.setImageDrawable(a.icon)
                    if (store.iconMode == 1) {
                        val cm = ColorMatrix()
                        cm.setSaturation(0f)
                        iv.colorFilter = ColorMatrixColorFilter(cm)
                    }
                    val ilp = LinearLayout.LayoutParams(ui.dp(30), ui.dp(30))
                    ilp.rightMargin = ui.dp(10)
                    row.addView(iv, ilp)
                }
                row.addView(ui.text(a.label, 15f, ui.ink), ui.lp(weight = 1f))
                val lim = store.limit(a.pkg)
                val tag = if (lim == null) "" else if (lim == 0) "livre" else lim.toString() + " min"
                if (tag.isNotEmpty()) row.addView(ui.text(tag, 11f, ui.faint), ui.lpWrap())
                ui.press(row)
                row.setOnClickListener { AppOpener.open(host, a, gi.base) }
                row.setOnLongClickListener { AppMenus.open(host, a) { host.reload() }; true }
                appsCol.addView(row, ui.lp(bottom = 6))
            }
        }

        fun fillGroups() {
            groupsCol.removeAllViews()
            for (gi in present) {
                val p = ui.pill(gi.label, accent = selected == gi.key, small = true) {
                    selected = gi.key
                    query = ""
                    fillGroups()
                    fillApps()
                }
                p.setPadding(ui.dp(10), ui.dp(12), ui.dp(10), ui.dp(12))
                p.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                groupsCol.addView(p, ui.lp(bottom = 6))
            }
        }

        val sbox = ui.input("Buscar app") { t -> query = t; fillApps() }
        sbox.visibility = View.GONE
        root.addView(sbox, ui.lp(top = 10))
        onLens = {
            val imm = host.activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            if (sbox.visibility == View.VISIBLE) {
                sbox.setText("")
                query = ""
                sbox.visibility = View.GONE
                imm.hideSoftInputFromWindow(sbox.windowToken, 0)
                fillApps()
            } else {
                sbox.visibility = View.VISIBLE
                sbox.requestFocus()
                imm.showSoftInput(sbox, 0)
            }
        }

        fillGroups()
        fillApps()
        val gsv = ScrollView(host.activity)
        gsv.isVerticalScrollBarEnabled = false
        gsv.addView(groupsCol, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val asv = ScrollView(host.activity)
        asv.isVerticalScrollBarEnabled = false
        asv.addView(appsCol, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val body = ui.row()
        body.gravity = Gravity.TOP
        body.addView(gsv, LinearLayout.LayoutParams(ui.dp(if (land) 150 else 122), ViewGroup.LayoutParams.MATCH_PARENT))
        val alp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        alp.leftMargin = ui.dp(10)
        body.addView(asv, alp)
        val blp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        blp.topMargin = ui.dp(12)
        root.addView(body, blp)
        root.addView(ui.pill("Gerenciar grupos e apps", small = true) { host.open("appsgroups") }, ui.lp(top = 8))

        if (animate) ui.appear(root)
        return root
    }
}
