package com.gabriel.focotdah.ui

import android.os.Handler
import android.os.Looper
import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Mode
import com.gabriel.focotdah.domain.Rules

/** Diálogos compartilhados entre telas. */
object Dialogs {

    /** Propósito + tempo antes de abrir um app que distrai. Mostra de onde o tempo sai. */
    fun purpose(host: Host, app: AppInfo, group: Group, hidden: Boolean, limit: Int? = null) {
        val ui = host.ui
        val next = Today(host.store).queue().firstOrNull()
        val handler = Handler(Looper.getMainLooper())
        ui.dialog { box, d ->
            box.addView(ui.text(app.label, 22f, ui.ink, true))
            val status = ui.text("", 14f, ui.dim)
            box.addView(status, ui.lp(top = 8))
            if (hidden) {
                box.addView(ui.text("Você está em modo foco. Vale mesmo abrir agora?", 13f, ui.faint), ui.lp(top = 6))
            }
            if (next != null) {
                box.addView(ui.text("Esse tempo sai de: " + next.title, 13f, ui.faint), ui.lp(top = 6))
            }
            val et = ui.input("Para quê? (uma frase)")
            box.addView(et, ui.lp(top = 14))

            var left = Rules.purposeDelaySeconds(group)

            fun go(minutes: Int, search: Boolean = false) {
                if (left > 0) return
                if (et.text.toString().trim().isEmpty()) {
                    host.toast("Escreva o propósito primeiro.")
                    return
                }
                Device.scheduleTimeUp(host.activity, app.label, minutes)
                host.store.sessionApp = app.label
                host.store.sessionStart = System.currentTimeMillis()
                host.store.sessionPkg = app.pkg
                host.store.sessionGoal = et.text.toString().trim()
                host.store.sessionNext = next?.title
                host.store.setRecentGoal(app.pkg, et.text.toString().trim(), System.currentTimeMillis() + minutes * 60_000L)
                val goalText = et.text.toString().trim()
                host.store.startGoal(com.gabriel.focotdah.domain.GoalEntry(System.currentTimeMillis(), app.pkg, app.label, goalText, minutes,
                    source = if (goalText.startsWith("Trabalho")) "trabalho" else "foco"))
                com.gabriel.focotdah.device.Live.show(host.activity, app.pkg, app.label, et.text.toString().trim(), minutes)
                d.dismiss()
                if (search) {
                    if (app.pkg == com.gabriel.focotdah.device.Links.ML) com.gabriel.focotdah.device.Links.mlSearch(host.activity, et.text.toString().trim())
                    else com.gabriel.focotdah.device.Links.youtubeSearch(host.activity, et.text.toString().trim())
                } else {
                    Device.launch(host.activity, app.pkg)
                }
            }

            val short = if (limit != null && limit > 0) limit else if (Rules.needsPurpose(group, false)) 10 else 5
            val p10 = ui.pill("Abrir " + short + " min", accent = true) { go(short) }
            val p20 = ui.pill("Abrir " + (short * 2) + " min") { go(short * 2) }
            p10.alpha = 0.4f
            p20.alpha = 0.4f
            val r = ui.row()
            r.addView(p10, ui.lp(weight = 1f, end = 8))
            r.addView(p20, ui.lp(weight = 1f))
            box.addView(r, ui.lp(top = 14))
            // no expediente: um toque para "Trabalho: <principal>", com tempo maior
            val tdy = Today(host.store)
            if (tdy.work()) {
                val wmin = com.gabriel.focotdah.domain.Timeline.WORK_GOAL_MINUTES
                val main = host.store.mainWorkToday(tdy.now().toLocalDate().toEpochDay())
                val pw = ui.pill(if (main != null) "Trabalho: " + main + " · " + wmin + " min" else "É trabalho · " + wmin + " min", small = true) {
                    val cur = et.text.toString().trim()
                    if (main != null) et.setText("Trabalho: " + main)
                    else if (cur.isNotEmpty() && !cur.startsWith("Trabalho")) et.setText("Trabalho: " + cur)
                    go(wmin)
                }
                box.addView(pw, ui.lp(top = 10))
            }
            if (app.pkg == com.gabriel.focotdah.device.Links.ML) {
                box.addView(ui.pill("Buscar isso direto no Mercado Livre", small = true) { go(short, true) }, ui.lp(top = 10))
            }
            if (app.pkg == "com.google.android.youtube") {
                val ps = ui.pill("Buscar isso direto (pula o início e os Shorts)", small = true) { go(short, true) }
                box.addView(ps, ui.lp(top = 10))
            }
            box.addView(ui.pill("Voltar", small = true) { d.dismiss() }, ui.lp(top = 10))

            val tick = object : Runnable {
                override fun run() {
                    if (!d.isShowing) return
                    if (left > 0) {
                        status.text = "Respire. Libera em " + left + " s."
                        left -= 1
                        handler.postDelayed(this, 1000)
                    } else {
                        status.text = "Escreva o propósito e escolha o tempo."
                        p10.alpha = 1f
                        p20.alpha = 1f
                    }
                }
            }
            handler.post(tick)
        }
    }

    /**
     * Trava forte do fim do tempo: o Foco cobre o app. Voltar fica no Foco; "+5 min" estende,
     * mostra de onde o tempo sai e volta para o app.
     */
    fun timeUp(host: Host, pkg: String, label: String) {
        val ui = host.ui
        val s = host.store
        val goal = s.sessionGoal ?: ""
        val next = s.sessionNext
        ui.dialog { box, d ->
            box.addView(ui.text("O tempo acabou", 13f, ui.dim))
            box.addView(ui.text(label, 22f, ui.ink, true), ui.lp(top = 4))
            if (goal.isNotBlank() && goal != "aberto por fora") box.addView(ui.text("Objetivo: " + goal, 14f, ui.dim), ui.lp(top = 8))
            box.addView(ui.text(if (next.isNullOrBlank()) "Sem culpa: volte quando terminar." else "Estender tira tempo de: " + next, 13f, ui.faint), ui.lp(top = 6))
            val r = ui.row()
            r.addView(ui.pill("Voltar ao Foco", accent = true) {
                d.dismiss()
                com.gabriel.focotdah.device.Device.cancelTimeUp(host.activity, label)
            }, ui.lp(weight = 1.2f, end = 8))
            r.addView(ui.pill("+5 min") {
                d.dismiss()
                s.sessionApp = label
                s.sessionStart = System.currentTimeMillis()
                s.sessionPkg = pkg
                com.gabriel.focotdah.device.Live.extend(host.activity, label)
                Device.launch(host.activity, pkg)
            }, ui.lp(weight = 1f))
            box.addView(r, ui.lp(top = 16))
        }
    }

    /** Captura rápida de ideia: só guarda e devolve ao foco. */
    fun idea(host: Host) {
        val ui = host.ui
        ui.dialog { box, d ->
            box.addView(ui.text("Ideia", 22f, ui.ink, true))
            val count = host.store.ideas().size
            box.addView(ui.text("Anote e volte ao que fazia. Guardadas: " + count, 13f, ui.faint), ui.lp(top = 4))
            val et = ui.input("O que veio à cabeça?", multiline = true)
            box.addView(et, ui.lp(top = 12))
            val r = ui.row()
            r.addView(ui.pill("Voz") {
                host.voice { text -> et.setText(text) }
            }, ui.lp(weight = 1f, end = 8))
            r.addView(ui.pill("Guardar", accent = true) {
                val s = et.text.toString().trim()
                if (s.isNotEmpty()) {
                    host.store.addIdea(s, System.currentTimeMillis())
                    host.toast("Guardado. Volte ao que fazia.")
                }
                d.dismiss()
            }, ui.lp(weight = 1f))
            box.addView(r, ui.lp(top = 12))
            box.addView(ui.pill("Fechar", small = true) { d.dismiss() }, ui.lp(top = 10))
        }
    }

    fun mode(host: Host) {
        val modes = listOf(Mode.AUTO, Mode.FOCUS, Mode.FREE)
        val labels = listOf(
            "Automático: foco no trabalho, livre fora",
            "Foco: esconde o que distrai",
            "Livre: com um pouco de fricção"
        )
        host.ui.listDialog("Modo", labels) { i ->
            host.store.mode = modes[i]
            host.reload()
        }
    }
}
