package com.gabriel.focotdah.ui

import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView

/** Menu "Mais": telas opcionais, para a principal continuar enxuta. */
class MoreScreen(host: Host) : Screen(host) {
    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.text("Mais", 22f, ui.ink, true), ui.lp(weight = 1f))
        root.addView(head, ui.lp(bottom = 8))

        val nHeld = store.held().size
        root.addView(item("Avisos", if (nHeld > 0) "Há avisos guardados para ver quando você decidir" else "Notificações guardadas em vez de interromper", "notices"), ui.lp(top = 12))
        root.addView(item("Fim de dia", "O que você fez hoje e o que fica para amanhã", "endday"), ui.lp(top = 12))
        root.addView(item("Tarefas", "Criar, editar, pausar e remarcar o que você planejou", "tasks"), ui.lp(top = 12))
        root.addView(item("Semana e mês", "O que você fez, o tempo do mês e as ideias guardadas", "week"), ui.lp(top = 12))
        root.addView(action("Atualizar o Foco", "Abre o Obtainium para baixar a versão nova", true, {
            if (!com.gabriel.focotdah.device.Device.openUpdater(host.activity)) host.toast("Obtainium não encontrado.")
        }), ui.lp(top = 12))
        root.addView(action("Conversar com o Claude", "Para editar o app. Sempre liberado, com o tempo contando", false, {
            (host.activity as? MainActivity)?.openClaudeGated()
        }), ui.lp(top = 12))
        root.addView(item("Configurações", "Horário de trabalho, modo e tela inicial", "settings"), ui.lp(top = 12))

        if (animate) ui.appear(root)
        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        sv.overScrollMode = View.OVER_SCROLL_NEVER
        sv.addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return sv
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
