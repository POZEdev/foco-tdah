package com.gabriel.focotdah.ui

import android.view.View

/** Menu "Mais": telas opcionais, para a principal continuar enxuta. */
class MoreScreen(host: Host) : Screen(host) {
    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.dp(34), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Hoje", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text("  Mais", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp(bottom = 8))

        root.addView(item("Tarefas", "Criar, editar, pausar e remarcar o que você planejou", "tasks"), ui.lp(top = 12))
        root.addView(item("Semana e mês", "O que você fez, o tempo do mês e as ideias guardadas", "week"), ui.lp(top = 12))
        root.addView(action("Atualizar o Foco", "Abre o Obtainium para baixar a versão nova", true, {
            if (!com.gabriel.focotdah.device.Device.openUpdater(host.activity)) host.toast("Obtainium não encontrado.")
        }), ui.lp(top = 12))
        root.addView(item("Configurações", "Horário de trabalho, modo e tela inicial", "settings"), ui.lp(top = 12))

        if (animate) ui.appear(root)
        return root
    }

    private fun action(title: String, subtitle: String, accent: Boolean, onTap: () -> Unit): View {
        val c = ui.card(strong = true, padDp = 20)
        if (accent) c.background = ui.accentBg(24)
        c.addView(ui.text(title, 20f, if (accent) ui.dark else ui.ink, true))
        c.addView(ui.text(subtitle, 13f, if (accent) ui.dark else ui.dim), ui.lp(top = 4))
        ui.press(c)
        c.setOnClickListener { onTap() }
        return c
    }

    private fun item(title: String, subtitle: String, target: String): View {
        val c = ui.card(strong = true, padDp = 20)
        c.addView(ui.text(title, 20f, ui.ink, true))
        c.addView(ui.text(subtitle, 13f, ui.dim), ui.lp(top = 4))
        ui.press(c)
        c.setOnClickListener { host.open(target) }
        return c
    }
}
