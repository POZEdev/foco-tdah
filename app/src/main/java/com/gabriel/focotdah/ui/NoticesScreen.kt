package com.gabriel.focotdah.ui

import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.device.Notif
import com.gabriel.focotdah.domain.Held

/** Central de avisos: o que foi guardado em vez de interromper. Você olha quando decidir. */
class NoticesScreen(host: Host) : Screen(host) {
    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Voltar", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text("  Avisos", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp())

        if (!Notif.accessOn(host.activity)) {
            val c = ui.card(strong = true, padDp = 20)
            c.addView(ui.text("Central desligada", 15f, ui.ink, true))
            c.addView(ui.text("Com o acesso às notificações, o Foco guarda aqui os avisos de todos os apps em vez de deixar interromper, e só mostra quantos são. Ligações e alarmes continuam passando. Nada sai do aparelho.", 14f, ui.dim), ui.lp(top = 8))
            c.addView(ui.pill("Permitir acesso", accent = true, small = true) { Notif.openAccess(host.activity) }, ui.lp(top = 12))
            root.addView(c, ui.lp(top = 16))
        }

        val held = store.held()
        if (held.isEmpty()) {
            root.addView(ui.text("Nada guardado agora.", 14f, ui.faint), ui.lp(top = 20))
        } else {
            val apps = Device.listApps(host.activity)
            val groups = Groups(store)
            val byPkg = LinkedHashMap<String, ArrayList<Held>>()
            for (h in held.reversed()) byPkg.getOrPut(h.pkg) { ArrayList() }.add(h)
            for ((pkg, list) in byPkg) {
                val app = apps.firstOrNull { it.pkg == pkg }
                val c = ui.card(padDp = 18)
                val top = ui.row()
                val icon = app?.icon ?: Device.appIcon(host.activity, pkg)
                if (icon != null) {
                    val iv = android.widget.ImageView(host.activity)
                    iv.setImageDrawable(icon)
                    val ip = android.widget.LinearLayout.LayoutParams(ui.dp(32), ui.dp(32))
                    ip.rightMargin = ui.dp(12)
                    top.addView(iv, ip)
                }
                top.addView(ui.text((app?.label ?: pkg) + " · " + list.size, 15f, ui.ink, true), ui.lp(weight = 1f))
                c.addView(top)
                for (h in list.take(3)) {
                    val line = if (h.title.isBlank()) h.text else if (h.text.isBlank()) h.title else h.title + ": " + h.text
                    val t = ui.text(line, 13f, ui.dim)
                    t.maxLines = 2
                    t.ellipsize = TextUtils.TruncateAt.END
                    c.addView(t, ui.lp(top = 6))
                }
                val r = ui.row()
                if (app != null) {
                    r.addView(ui.pill("Abrir", accent = true, small = true) {
                        store.clearHeld(pkg)
                        AppOpener.open(host, app, groups.of(pkg).base)
                    }, ui.lp(weight = 1f, end = 8))
                }
                r.addView(ui.pill("Dispensar", small = true) {
                    store.clearHeld(pkg)
                    host.reload()
                }, ui.lp(weight = 1f))
                c.addView(r, ui.lp(top = 12))
                c.addView(ui.pill("Este app sempre passa", small = true) {
                    store.setAppPass(pkg, true)
                    store.clearHeld(pkg)
                    host.toast((app?.label ?: "App") + ": avisos aparecem na hora.")
                    host.reload()
                }, ui.lp(top = 8))
                root.addView(c, ui.lp(top = 12))
            }
            root.addView(ui.pill("Dispensar todos", small = true) {
                store.clearHeld(null)
                host.reload()
            }, ui.lp(top = 16, bottom = 16))
        }

        if (animate) ui.appear(root)
        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        sv.addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return sv
    }
}
