package com.gabriel.focotdah.ui

import android.content.Intent
import android.net.Uri
import com.gabriel.focotdah.domain.Rules
import java.time.LocalDateTime

/** Botão Estudar: só fora do horário de trabalho; abre a conversa de estudos do Claude. */
object StudyUi {
    fun open(host: Host) {
        val store = host.store
        val work = Rules.isWorkTime(LocalDateTime.now(), store.workStartHour, store.workEndHour)
        if (work) { host.toast("Estudar só fora do horário de trabalho."); return }
        val link = store.studyLink
        if (link.isBlank()) { chooseLink(host); return }
        try {
            host.activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            host.toast("Não consegui abrir o link.")
        }
    }

    fun chooseLink(host: Host) {
        val ui = host.ui
        val store = host.store
        ui.dialog { box, d ->
            box.addView(ui.text("Conversa de estudos", 20f, ui.ink, true))
            box.addView(ui.text("Crie uma conversa nova no Claude só para estudar, copie o link (https://claude.ai/chat/...) e cole aqui.", 14f, ui.dim), ui.lp(top = 8))
            var typed = store.studyLink
            box.addView(ui.input("https://claude.ai/chat/...", typed) { typed = it }, ui.lp(top = 12))
            val r = ui.row()
            r.addView(ui.pill("Limpar", small = true) { store.studyLink = ""; d.dismiss(); host.reload() }, ui.lp(weight = 1f, end = 8))
            r.addView(ui.pill("Salvar", accent = true, small = true) {
                val t = typed.trim()
                if (t.startsWith("https://claude.ai/")) { store.studyLink = t; d.dismiss(); host.reload() }
                else host.toast("O link precisa começar com https://claude.ai/")
            }, ui.lp(weight = 1f))
            box.addView(r, ui.lp(top = 16))
        }
    }
}
