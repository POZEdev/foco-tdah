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

    /**
     * Propósito + tempo antes de abrir um app que distrai. Mostra de onde o tempo sai.
     * Por voz: [prefill] já traz o objetivo e [auto] abre sozinho depois da respiração; [listen] abre o
     * microfone para o objetivo. No YouTube e no Mercado Livre o objetivo vira a pesquisa (menos com [noSearch]).
     */
    fun purpose(host: Host, app: AppInfo, group: Group, hidden: Boolean, limit: Int? = null,
                prefill: String = "", auto: Boolean = false, listen: Boolean = false, noSearch: Boolean = false, autoMin: Int? = null) {
        val ui = host.ui
        val next = Today(host.store).queue().firstOrNull()
        val handler = Handler(Looper.getMainLooper())
        val searchApp = app.pkg == "com.google.android.youtube" || app.pkg == com.gabriel.focotdah.device.Links.ML
        // tempo que sobrou da última vez (só de hoje, só deste app): entra além do tempo escolhido
        val day = java.time.LocalDate.now().toEpochDay()
        val saved = host.store.savedMinutes(app.pkg, day)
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
            if (saved > 0) {
                box.addView(ui.text("⏳ " + saved + " min guardados de hoje. Entram além do tempo escolhido.", 13f, ui.ok), ui.lp(top = 6))
            }
            val inRow = ui.row()
            inRow.gravity = android.view.Gravity.CENTER_VERTICAL
            val et = ui.input(if (searchApp && !noSearch) "O que pesquisar? (vira o objetivo)" else "Para quê? (uma frase)", prefill)
            inRow.addView(et, ui.lp(weight = 1f, end = 8))
            inRow.addView(ui.pill("🎙", small = true) {
                host.voice { t ->
                    et.setText(t.trim())
                    et.setSelection(et.text.length)
                }
            }, ui.lpWrap())
            box.addView(inRow, ui.lp(top = 14))

            var left = Rules.purposeDelaySeconds(group)
            var autoOn = auto
            val doSearch = searchApp && !noSearch

            fun go(base: Int, search: Boolean = false) {
                if (left > 0) return
                if (et.text.toString().trim().isEmpty()) {
                    host.toast("Escreva o propósito primeiro.")
                    return
                }
                val minutes = base + saved
                host.store.setSavedMinutes(app.pkg, day, 0)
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
                com.gabriel.focotdah.device.Live.show(host.activity, app.pkg, app.label, goalText, minutes)
                d.dismiss()
                if (search) {
                    val q = com.gabriel.focotdah.domain.Voice.query(goalText)
                    if (app.pkg == com.gabriel.focotdah.device.Links.ML) com.gabriel.focotdah.device.Links.mlSearch(host.activity, q)
                    else com.gabriel.focotdah.device.Links.youtubeSearch(host.activity, q)
                } else {
                    Device.launch(host.activity, app.pkg)
                }
            }

            val short = autoMin ?: (if (limit != null && limit > 0) limit else if (Rules.needsPurpose(group, false)) 10 else 5)
            // 5, 10, 15 ou 20 min: tocar num deles já abre; o padrão do app fica em destaque
            val chips = ArrayList<android.view.View>()
            val r = ui.row()
            for ((i, m) in listOf(5, 10, 15, 20).withIndex()) {
                val chip = ui.pill(if (m == short) m.toString() + " min" else m.toString(), accent = m == short) { autoOn = false; go(m, doSearch) }
                chip.alpha = 0.4f
                chips.add(chip)
                r.addView(chip, ui.lp(weight = 1f, end = if (i < 3) 8 else 0))
            }
            box.addView(r, ui.lp(top = 14))
            // no expediente: um toque para "Trabalho: <principal>", com tempo maior
            val tdy = Today(host.store)
            if (tdy.work()) {
                val wmin = com.gabriel.focotdah.domain.Timeline.WORK_GOAL_MINUTES
                val main = host.store.mainWorkToday(tdy.now().toLocalDate().toEpochDay())
                val pw = ui.pill(if (main != null) "Trabalho: " + main + " · " + wmin + " min" else "É trabalho · " + wmin + " min", small = true) {
                    autoOn = false
                    val cur = et.text.toString().trim()
                    if (main != null) et.setText("Trabalho: " + main)
                    else if (cur.isNotEmpty() && !cur.startsWith("Trabalho")) et.setText("Trabalho: " + cur)
                    go(wmin)
                }
                box.addView(pw, ui.lp(top = 10))
            }
            // YouTube e Mercado Livre: o objetivo já é a pesquisa; dá para só abrir
            if (searchApp) {
                box.addView(ui.pill(if (doSearch) "Só abrir (sem pesquisar)" else "Pesquisar isso direto", small = true) {
                    autoOn = false
                    go(short, !doSearch)
                }, ui.lp(top = 10))
            }
            box.addView(ui.pill(if (auto) "Cancelar" else "Voltar", small = true) { autoOn = false; d.dismiss() }, ui.lp(top = 10))

            val tick = object : Runnable {
                override fun run() {
                    if (!d.isShowing) return
                    if (left > 0) {
                        status.text = if (autoOn && et.text.toString().isNotBlank())
                            "Respire. Abre sozinho em " + left + " s com " + short + " min." else "Respire. Libera em " + left + " s."
                        left -= 1
                        handler.postDelayed(this, 1000)
                    } else {
                        for (c in chips) c.alpha = 1f
                        if (autoOn && et.text.toString().isNotBlank()) {
                            autoOn = false
                            go(short, doSearch)
                        } else {
                            status.text = "Escreva o propósito e escolha o tempo."
                        }
                    }
                }
            }
            handler.post(tick)
            // falou só o app: o microfone abre de novo para o objetivo
            if (listen) {
                handler.postDelayed({
                    if (d.isShowing) host.voice { t ->
                        et.setText(t.trim())
                        if (auto && left <= 0 && d.isShowing && t.isNotBlank()) {
                            autoOn = false
                            go(short, doSearch)
                        }
                    }
                }, 350)
            }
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
