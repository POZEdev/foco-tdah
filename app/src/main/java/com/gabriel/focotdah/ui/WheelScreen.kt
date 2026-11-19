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
        // ordem: alfabética (padrão) ou mais usados e mais recentes (Ajustes › Grupos e apps)
        val byUse = store.groupOrder == 1
        val score: Map<String, Double> = if (byUse) com.gabriel.focotdah.device.UsageRank.scores(host.activity) else emptyMap()
        val collator = java.text.Collator.getInstance(java.util.Locale("pt", "BR"))
        val found = groups.all().filter { gi -> visible.any { groups.of(it.pkg).key == gi.key } }
        val present = if (byUse) {
            found.sortedByDescending { gi -> visible.filter { groups.of(it.pkg).key == gi.key }.sumOf { score[it.pkg] ?: 0.0 } }
        } else {
            found.sortedWith(compareBy(collator) { it.label })
        }
        val order = present.map { it.key }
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
        var onLens: () -> Unit = {}
        // seletor roda / lista e a lupa (o microfone e os Ajustes saíram: o assistente fica no menu)
        title.addView(AppsSeg.view(host, false), ui.lpWrap().also { it.rightMargin = ui.dp(8) })
        title.addView(ui.iconButton(Icons(ui).view("lens", ui.ink), size = 20, pad = 8) { onLens() }, ui.lpWrap())
        side.addView(title, ui.lp())

        val wheel = WheelView(host.activity, ui, store.iconMode != 0)
        val chipRow = if (land) ui.column() else ui.row()
        var query = ""

        // seletor de grupo no centro da roda (em pé): setas trocam, tocar no nome abre a lista
        fun groupSync() {
            val idx = present.indexOfFirst { it.key == selectedKey }
            if (!land && query.isBlank() && idx >= 0) wheel.setGroup(present[idx].label, idx, present.size)
            else wheel.setGroup("", 0, 0)
        }

        fun load(restore: Boolean) {
            val q = query.trim().lowercase()
            val list = if (q.isNotEmpty()) {
                // busca: a roda mostra os apps de todos os grupos com esse nome
                visible.filter { it.label.lowercase().contains(q) }.sortedBy { it.label.lowercase() }
            } else visible
                .filter { selectedKey == null || groups.of(it.pkg).key == selectedKey }
                .sortedWith(compareBy({ order.indexOf(groups.of(it.pkg).key) }, { -(score[it.pkg] ?: 0.0) }, { it.label.lowercase() }))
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
            groupSync()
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

        // campo de busca: aparece ao tocar na lupa e filtra a própria roda
        var dialView: View? = null
        val sbox = ui.input("Buscar app") { t -> query = t; load(false) }
        sbox.visibility = View.GONE
        side.addView(sbox, ui.lp(top = 10))
        onLens = {
            val imm = host.activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            if (sbox.visibility == View.VISIBLE) {
                sbox.setText("")
                query = ""
                sbox.visibility = View.GONE
                dialView?.visibility = View.VISIBLE
                imm.hideSoftInputFromWindow(sbox.windowToken, 0)
                load(true)
            } else {
                sbox.visibility = View.VISIBLE
                dialView?.visibility = View.GONE
                sbox.requestFocus()
                imm.showSoftInput(sbox, 0)
            }
        }

        if (land) {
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
            // a roda ocupa a largura toda; o grupo fica no centro dela
            fun pickGroup(i: Int) {
                val gi = present.getOrNull(i) ?: return
                selectedKey = gi.key
                store.wheelGroup = gi.key
                load(false)
            }
            wheel.onGroup = { dir ->
                val idx = present.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
                if (dir == 0) ui.listDialog("Grupo", present.map { it.label }) { i -> pickGroup(i) }
                else pickGroup(idx + dir)
            }
            val wp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            wp.topMargin = ui.dp(6)
            root.addView(wheel, wp)

            // recentes: só os ícones dos últimos apps usados, embaixo da roda (as mesmas regras valem ao abrir)
            val recApps = com.gabriel.focotdah.device.UsageRank.recent(host.activity, 14)
                .mapNotNull { p -> visible.firstOrNull { it.pkg == p && it.icon != null && it.pkg != host.activity.packageName } }
                .take(5)
            if (recApps.isNotEmpty()) {
                val rr = ui.row()
                rr.gravity = android.view.Gravity.CENTER
                for (a in recApps) {
                    val iv = android.widget.ImageView(host.activity)
                    // cópia própria do ícone: o mesmo Drawable usado na roda ficava sem desenhar aqui
                    val dr = a.icon
                    iv.setImageDrawable(dr?.constantState?.newDrawable(host.activity.resources)?.mutate() ?: dr)
                    iv.scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                    iv.setOnClickListener { lastPkg = a.pkg; AppOpener.open(host, a, groups.of(a.pkg).base) }
                    val ilp = LinearLayout.LayoutParams(ui.dp(48), ui.dp(48))
                    ilp.leftMargin = ui.dp(9)
                    ilp.rightMargin = ui.dp(9)
                    rr.addView(iv, ilp)
                }
                root.addView(rr, ui.lp(top = 8, bottom = 10))
            }
        }

        load(true)

        if (animate) ui.appear(root)
        return root
    }
}
