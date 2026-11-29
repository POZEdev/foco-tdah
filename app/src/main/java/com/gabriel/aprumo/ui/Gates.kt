package com.gabriel.aprumo.ui

import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import com.gabriel.aprumo.device.AppInfo
import com.gabriel.aprumo.device.Device
import com.gabriel.aprumo.domain.Cat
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
            is Gate.Free -> go(a, app, -1)
            is Gate.ToolPass -> {
                s.lastToolPass = now
                go(a, app, -1)
            }
            is Gate.ToolChoice -> choice(a, app)
            is Gate.NotStarted -> notStarted(a, app, g)
            is Gate.Pause -> pause(a, app, g.seconds)
            is Gate.Locked -> locked(a, app, g.seconds)
        }
    }

    /** Abertura pedida por voz: já vale como motivo e tempo, então não pergunta de novo. Bloco travado continua valendo. */
    fun voiceOpen(a: MainActivity, app: AppInfo, minutes: Int?): Boolean {
        val now = System.currentTimeMillis()
        val cat = a.store.cat(app.pkg)
        if (cat == Cat.DISTRACTION && a.store.inBlock(now)) {
            a.toast("Bloco travado: abra " + app.label + " pela tela Apps.")
            return false
        }
        go(a, app, minutes ?: -1)
        return true
    }

    /** Minutos de uso do app, pela regra do tipo (ou o limite que você pôs no app). */
    private fun minutesFor(a: MainActivity, app: AppInfo, cat: Cat): Int {
        val now = System.currentTimeMillis()
        val own = a.store.limit(app.pkg)
        val block = a.store.inBlock(now)
        return when (cat) {
            Cat.ESSENTIAL -> 0
            Cat.COMM -> if (own > 0) own else Rules.commMinutes(block)
            Cat.TOOL -> if (own > 0) own else Rules.TOOL_PASS_MIN
            Cat.DISTRACTION -> if (own > 0) own else if (block) Rules.DIST_LOCKED_MIN else Rules.DIST_MIN
        }
    }

    /** Abre o app, registra a troca (sem culpa) e agenda o aviso de fim. minutes -1 = regra do tipo. */
    private fun go(a: MainActivity, app: AppInfo, minutes: Int) {
        val now = System.currentTimeMillis()
        val cat = a.store.cat(app.pkg)
        val m = if (minutes >= 0) minutes else minutesFor(a, app, cat)
        a.store.addOpen(now)
        a.store.logOpen(app.label, now, cat == Cat.DISTRACTION)
        a.closeOverlay()
        if (m > 0) Device.scheduleTimeBox(a, app.pkg, app.label, m, cat, a.store.current()?.title) else Device.cancelTimeBox(a)
        if (!Device.launch(a, app.pkg)) a.toast("Não consegui abrir " + app.label)
    }

    /** "Fechar" do aviso: volta para o Aprumo e encerra o app (perde o que estava aberto lá). */
    fun kill(a: MainActivity, pkg: String) {
        Device.cancelTimeBox(a)
        a.closeOverlay()
        a.show("agora")
        Device.killLater(a, pkg)
        val cur = a.store.current()
        a.toast(if (cur != null) "Fechado. Volta pra " + cur.title + "?" else "Fechado.")
    }

    /** "+5 min" do aviso: pausa curta mostrando o custo, no máximo 2 por hora. */
    fun extend(a: MainActivity, pkg: String, label: String) {
        val u = a.ui
        val s = a.store
        val now = System.currentTimeMillis()
        val cat = s.cat(pkg)
        val app = AppInfo(pkg, label)
        val next = s.current()?.title
        if (s.extensionsLastHour(now) >= Rules.MAX_EXTENSIONS_PER_HOUR) {
            val c = head(a, "Limite", u.warn, "Já foram 2 extensões nesta hora", "Hora de fechar " + label + ". Se for importante, escolha-o pela tela Apps com um motivo.")
            c.addView(u.pill("Fechar " + label, primary = true) { kill(a, pkg) }, u.lp(top = 24))
            c.addView(u.pill("Voltar ao foco") { a.closeOverlay(); a.show("agora") }, u.lp(top = 10))
            a.overlay(c)
            return
        }
        val body = if (next != null) "Isso tira " + Rules.EXTEND_MIN + " min de " + next + "." else "Respire uma vez. Você escolhe se continua."
        countdown(a, app, "Mais " + Rules.EXTEND_MIN + " minutos", u.warn, label, body, 5, "Fechar " + label, { kill(a, pkg) }) {
            s.addExtension(System.currentTimeMillis())
            Device.scheduleTimeBox(a, pkg, label, Rules.EXTEND_MIN, cat, next)
            a.closeOverlay()
            Device.launch(a, pkg)
        }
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
        option("Consulta rápida", "2 min, passe livre. No fim, pergunta se quer mais.", true) { go(a, app, Rules.TOOL_PASS_MIN) }
        option("Anotar uma ideia", "Fala, salva e volta pra o que estava fazendo.", false) { Capture.show(a, true) }
        option("Abrir por mais tempo", "10 min, depois de respirar 5 segundos.", false) {
            countdown(a, app, "Ferramenta", u.accent, app.label, "Respire uma vez. Você escolhe se abre.", 5, "Deixar pra lá", { a.closeOverlay() }) { go(a, app, Rules.LONG_OPEN_MIN) }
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
                    open.setOnClickListener { go(a, app, -1) }
                }
            }
        }
        a.handler.postDelayed(tick, 1000)
    }

    private fun pause(a: MainActivity, app: AppInfo, seconds: Int) {
        val u = a.ui
        val n = a.store.distOpensToday(app.label, System.currentTimeMillis())
        val body = if (n >= 2) "Você já abriu " + app.label + " " + n + " vezes hoje." else "Respire uma vez. Você escolhe se abre."
        countdown(a, app, "Distração", u.warn, app.label, body, seconds, "Deixar pra lá", { a.closeOverlay() }) { go(a, app, -1) }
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
                        if (reason.text.toString().isBlank()) a.toast("Escreva o motivo primeiro.") else go(a, app, -1)
                    }
                }
            }
        }
        a.handler.postDelayed(tick, 1000)
    }

    /** Contagem de respiro; no fim o botão "Abrir" liga. closeLabel/onClose é a saída (deixar pra lá ou fechar o app). */
    private fun countdown(a: MainActivity, app: AppInfo, eyebrow: String, color: Int, title: String, body: String, seconds: Int,
                          closeLabel: String, onClose: () -> Unit, onOpen: () -> Unit) {
        val u = a.ui
        val c = head(a, eyebrow, color, title, body)
        val num = u.text(seconds.toString(), 56f, color, true)
        num.gravity = Gravity.CENTER
        c.addView(num, u.lp(top = 24))
        val open = u.pill("Abrir " + app.label, primary = true) { }
        open.alpha = 0.4f
        c.addView(open, u.lp(top = 24))
        c.addView(u.pill(closeLabel) { onClose() }, u.lp(top = 10))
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
                val idea = a.store.addIdea(t)
                a.store.markIdeaSent(idea.id)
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
