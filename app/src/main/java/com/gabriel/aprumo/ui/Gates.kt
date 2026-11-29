package com.gabriel.aprumo.ui

import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.gabriel.aprumo.device.AppInfo
import com.gabriel.aprumo.device.Device
import com.gabriel.aprumo.domain.Clock
import com.gabriel.aprumo.domain.Gate
import com.gabriel.aprumo.domain.Rules

/** O que acontece ao tocar num app: as regras de uso, na tela. */
object Gates {
    fun open(a: MainActivity, app: AppInfo) {
        val now = System.currentTimeMillis()
        val s = a.store
        val cat = s.cat(app.pkg)
        val cur = s.current()
        val pending = if (cur != null && !cur.started && cur.start <= Clock.minuteOfDay(now)) cur.title else null
        val g = Rules.decide(cat, now, s.inBlock(now), pending, s.recentOpens(now), s.lastToolPass)
        when (g) {
            is Gate.Free -> go(a, app, 0)
            is Gate.ToolPass -> {
                s.lastToolPass = now
                go(a, app, g.minutes)
            }
            is Gate.ToolChoice -> choice(a, app)
            is Gate.NotStarted -> notStarted(a, app, g)
            is Gate.Pause -> pause(a, app, g.seconds)
            is Gate.Locked -> locked(a, app, g.seconds)
        }
    }

    /** Abre o app, registra a troca (sem culpa) e, se tiver tempo, avisa quando acabar. */
    private fun go(a: MainActivity, app: AppInfo, minutes: Int) {
        val now = System.currentTimeMillis()
        a.store.addOpen(now)
        a.store.logOpen(app.label, now)
        a.closeOverlay()
        if (minutes > 0) Device.scheduleTimeUp(a, app.label, minutes, a.store.current()?.title)
        if (!Device.launch(a, app.pkg)) a.toast("Não consegui abrir " + app.label)
    }

    private fun head(a: MainActivity, eyebrow: String, color: Int, title: String, body: String): LinearLayout {
        val u = a.ui
        val c = u.col()
        c.setPadding(u.dp(24), u.dp(36), u.dp(24), u.dp(24))
        val e = u.text(eyebrow.uppercase(), 12f, color, true)
        e.letterSpacing = 0.12f
        c.addView(e)
        c.addView(u.text(title, 28f, u.ink, true), u.lp(top = 14))
        if (body.isNotEmpty()) c.addView(u.text(body, 14f, u.dim), u.lp(top = 8))
        return c
    }

    /** Ferramenta de novo dentro de 30 min: um toque escolhe o que você vai fazer. */
    private fun choice(a: MainActivity, app: AppInfo) {
        val u = a.ui
        val c = head(a, "Ferramenta", u.accent, app.label, "O que você vai fazer aí? Um toque basta, sem digitar.")
        fun option(title: String, sub: String, strong: Boolean, onClick: () -> Unit) {
            val card = u.card(if (strong) Color.parseColor("#1FD4FF3F") else u.glass, if (strong) u.accent else u.line, 22, 16)
            card.addView(u.text(title, 16f, u.ink, true))
            card.addView(u.text(sub, 12f, u.dim), u.lp(top = 2))
            card.setOnClickListener { onClick() }
            c.addView(card, u.lp(top = 12))
        }
        option("Consulta rápida", "2 min, passe livre. Aviso suave quando acabar.", true) { go(a, app, Rules.TOOL_PASS_MIN) }
        option("Anotar uma ideia", "Fala, salva e volta pra o que estava fazendo.", false) { Capture.show(a, true) }
        option("Abrir por mais tempo", "10 min, depois de respirar 5 segundos.", false) {
            countdown(a, app, "Ferramenta", u.accent, app.label, "Respire uma vez. Você escolhe se abre.", 5, false) { go(a, app, Rules.LONG_OPEN_MIN) }
        }
        c.addView(u.pill("Deixar pra lá", small = true) { a.closeOverlay() }, u.lp(top = 16))
        a.overlay(c)
    }

    private fun notStarted(a: MainActivity, app: AppInfo, g: Gate.NotStarted) {
        val u = a.ui
        val c = head(a, "Distração", u.warn, "Você ainda não começou " + g.taskTitle + ".", app.label + " fica pra depois dos primeiros 5 minutos.")
        val num = u.text(g.seconds.toString(), 40f, u.warn, true)
        c.addView(num, u.lp(top = 18))
        c.addView(u.pill("Começar 5 min de " + g.taskTitle, primary = true) {
            val cur = a.store.current()
            if (cur != null) a.store.updateTask(cur.id) { it.copy(started = true) }
            a.closeOverlay()
            a.show("agora")
            a.toast("Boa. 5 minutos.")
        }, u.lp(top = 18))
        c.addView(u.pill("Anotar ideia e começar") { Capture.show(a, true) }, u.lp(top = 10))
        val open = u.pill("Abrir " + app.label + " mesmo assim (espera)", small = true) { }
        open.alpha = 0.4f
        c.addView(open, u.lp(top = 10))
        a.overlay(c)
        var left = g.seconds + 50
        val tick = object : Runnable {
            override fun run() {
                left--
                if (left > 0) {
                    num.text = left.toString() + " s"
                    a.handler.postDelayed(this, 1000)
                } else {
                    num.text = ""
                    open.alpha = 1f
                    open.setOnClickListener { go(a, app, 0) }
                }
            }
        }
        a.handler.postDelayed(tick, 1000)
    }

    private fun pause(a: MainActivity, app: AppInfo, seconds: Int) {
        val u = a.ui
        countdown(a, app, "Distração", u.warn, app.label, "Respire uma vez. Você escolhe se abre.", seconds, false) { go(a, app, 0) }
    }

    /** Bloco travado: espera de 1 min e um motivo digitado. Fica registrado, sem bronca. */
    private fun locked(a: MainActivity, app: AppInfo, seconds: Int) {
        val u = a.ui
        val c = head(a, "Bloco travado", u.work, app.label, "Agora é hora de foco. Se precisar mesmo, escreva o motivo e espere.")
        val reason = EditText(a)
        reason.hint = "Motivo"
        reason.setHintTextColor(u.faint)
        reason.setTextColor(u.ink)
        reason.background = u.shape(u.glass, 16, u.line)
        reason.setPadding(u.dp(16), u.dp(12), u.dp(16), u.dp(12))
        reason.inputType = InputType.TYPE_CLASS_TEXT
        c.addView(reason, u.lp(top = 18))
        val num = u.text(seconds.toString() + " s", 28f, u.work, true)
        c.addView(num, u.lp(top = 16))
        val open = u.pill("Abrir " + app.label, small = true) { }
        open.alpha = 0.4f
        c.addView(open, u.lp(top = 14))
        c.addView(u.pill("Voltar ao foco", primary = true) { a.closeOverlay() }, u.lp(top = 10))
        a.overlay(c)
        var left = seconds
        val tick = object : Runnable {
            override fun run() {
                left--
                if (left > 0) {
                    num.text = left.toString() + " s"
                    a.handler.postDelayed(this, 1000)
                } else {
                    num.text = "pode abrir"
                    open.alpha = 1f
                    open.setOnClickListener {
                        if (reason.text.toString().isBlank()) a.toast("Escreva o motivo primeiro.") else go(a, app, 0)
                    }
                }
            }
        }
        a.handler.postDelayed(tick, 1000)
    }

    /** Contagem de respiro; no fim aparecem "Abrir" e "Deixar pra lá". */
    private fun countdown(a: MainActivity, app: AppInfo, eyebrow: String, color: Int, title: String, body: String, seconds: Int, locked: Boolean, onOpen: () -> Unit) {
        val u = a.ui
        val c = head(a, eyebrow, color, title, body)
        val num = u.text(seconds.toString(), 56f, color, true)
        num.gravity = Gravity.CENTER
        c.addView(num, u.lp(top = 24))
        val open = u.pill("Abrir " + app.label, primary = true) { }
        open.alpha = 0.4f
        c.addView(open, u.lp(top = 24))
        c.addView(u.pill("Deixar pra lá") { a.closeOverlay() }, u.lp(top = 10))
        a.overlay(c)
        var left = seconds
        val tick = object : Runnable {
            override fun run() {
                left--
                if (left > 0) {
                    num.text = left.toString()
                    a.handler.postDelayed(this, 1000)
                } else {
                    num.text = "pronto"
                    open.alpha = 1f
                    open.setOnClickListener { onOpen() }
                }
            }
        }
        a.handler.postDelayed(tick, 1000)
    }
}

/** Anotar ideia por voz e mandar para uma conversa nova no Claude. */
object Capture {
    fun show(a: MainActivity, listen: Boolean) {
        val u = a.ui
        val c = u.col()
        c.setPadding(u.dp(24), u.dp(36), u.dp(24), u.dp(24))
        c.addView(u.eyebrow("Assistente"))
        c.addView(u.title("Anotar ideia"), u.lp(top = 6))
        val box = EditText(a)
        box.hint = "Fale ou escreva a ideia"
        box.setHintTextColor(u.faint)
        box.setTextColor(u.ink)
        box.textSize = 16f
        box.minLines = 3
        box.gravity = Gravity.TOP
        box.background = u.shape(u.glass, 20, Color.parseColor("#59D4FF3F"))
        box.setPadding(u.dp(16), u.dp(14), u.dp(16), u.dp(14))
        val mic = u.pill("Tocar e falar", primary = true) {
            a.startVoice { t -> box.setText(t) }
        }
        c.addView(mic, u.lp(top = 18))
        c.addView(box, u.lp(top = 14))
        val note = u.card(Color.parseColor("#14FFB86B"), Color.parseColor("#4DFFB86B"), 20, 14)
        note.addView(u.text("Vai para uma conversa nova no Claude", 14f, u.ink, true))
        note.addView(u.text("O texto já chega na caixa. Você só toca em enviar.", 12f, u.dim), u.lp(top = 4))
        c.addView(note, u.lp(top = 14))
        c.addView(u.pill("Enviar ao Claude", primary = true) {
            val t = box.text.toString().trim()
            if (t.isEmpty()) {
                a.toast("Nada para enviar.")
            } else {
                a.store.addIdea(t)
                a.closeOverlay()
                a.show("agora")
                val cur = a.store.current()
                a.toast(if (cur != null) "Ideia salva. Volta pra " + cur.title + "?" else "Ideia salva.")
                a.sendToClaude(t)
            }
        }, u.lp(top = 14))
        c.addView(u.pill("Só salvar") {
            val t = box.text.toString().trim()
            if (t.isNotEmpty()) a.store.addIdea(t)
            a.closeOverlay()
            a.toast("Ideia salva.")
        }, u.lp(top = 10))
        c.addView(u.pill("Cancelar", small = true) { a.closeOverlay() }, u.lp(top = 10))
        a.overlay(c)
        if (listen) a.startVoice { t -> box.setText(t) }
    }
}
