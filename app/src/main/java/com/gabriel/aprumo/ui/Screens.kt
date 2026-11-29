package com.gabriel.aprumo.ui

import android.app.AlertDialog
import android.graphics.Color
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import com.gabriel.aprumo.device.Device
import com.gabriel.aprumo.device.HeldBox
import com.gabriel.aprumo.domain.Cat
import com.gabriel.aprumo.domain.Clock
import com.gabriel.aprumo.domain.Profile
import com.gabriel.aprumo.domain.Task
import java.util.Calendar

/** As telas do protótipo, uma função cada. */
object Screens {
    private fun page(a: MainActivity): LinearLayout {
        val c = a.ui.col()
        c.setPadding(a.ui.dp(24), a.ui.dp(16), a.ui.dp(24), a.ui.dp(16))
        return c
    }

    private fun dateLine(now: Long): String {
        val days = arrayOf("Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado")
        val c = Calendar.getInstance()
        c.timeInMillis = now
        return days[c.get(Calendar.DAY_OF_WEEK) - 1] + ", " + c.get(Calendar.DAY_OF_MONTH)
    }

    private fun parseHour(s: String): Int? {
        val t = s.trim().lowercase().replace("h", ":").replace(".", ":")
        val parts = t.split(":")
        val h = parts[0].trim().toIntOrNull() ?: return null
        val m = if (parts.size > 1 && parts[1].isNotBlank()) (parts[1].trim().toIntOrNull() ?: return null) else 0
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun addTaskDialog(a: MainActivity) {
        val u = a.ui
        val box = u.col()
        box.setPadding(u.dp(20), u.dp(8), u.dp(20), 0)
        val title = EditText(a); title.hint = "Tarefa (ex.: Piano)"
        val hour = EditText(a); hour.hint = "Hora (ex.: 19:10)"; hour.inputType = InputType.TYPE_CLASS_DATETIME
        val dur = EditText(a); dur.hint = "Minutos (ex.: 20)"; dur.inputType = InputType.TYPE_CLASS_NUMBER
        val first = EditText(a); first.hint = "Primeiro passo (opcional)"
        box.addView(title); box.addView(hour); box.addView(dur); box.addView(first)
        AlertDialog.Builder(a).setTitle("Nova tarefa").setView(box)
            .setPositiveButton("Adicionar") { _, _ ->
                val st = parseHour(hour.text.toString())
                val d = dur.text.toString().toIntOrNull() ?: 20
                if (title.text.isBlank() || st == null) {
                    a.toast("Preciso do nome e de uma hora válida.")
                } else {
                    a.store.addTask(Task(System.currentTimeMillis(), title.text.toString().trim(), st, d, first.text.toString().trim(), false, false))
                    a.show("agora")
                }
            }.setNegativeButton("Cancelar", null).show()
    }

    // ---------- Agora ----------
    fun agora(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val now = System.currentTimeMillis()
        val c = page(a)
        val top = u.row()
        top.addView(u.text("aprumo", 20f, u.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(u.chip("Perfil " + s.profile(now).label, u.accent) { a.show("perfis") })
        c.addView(top)
        c.addView(u.text(dateLine(now) + ", " + Clock.hhmm(Clock.minuteOfDay(now)), 13f, u.dim), u.lp(top = 18))
        c.addView(u.eyebrow("Agora"), u.lp(top = 2))

        val cur = s.current()
        val card = u.card(Color.parseColor("#1AFFFFFF"), Color.parseColor("#1FFFFFFF"), 32, 22)
        if (cur == null) {
            card.addView(u.text("Nada pendente", 30f, u.ink, true))
            card.addView(u.text("Adicione a próxima tarefa do seu dia.", 15f, u.dim), u.lp(top = 6))
            card.addView(u.pill("Nova tarefa", primary = true) { addTaskDialog(a) }, u.lp(top = 16))
        } else {
            card.addView(u.text(cur.title + ", " + cur.dur + " minutos", 30f, u.ink, true))
            val sub = if (cur.first.isNotEmpty()) "Primeiro passo: " + cur.first else "Às " + Clock.hhmm(cur.start)
            card.addView(u.text(sub, 15f, u.dim), u.lp(top = 6))
            val btns = u.row()
            if (!cur.started) {
                btns.addView(u.pill("Começar agora", primary = true) {
                    s.updateTask(cur.id) { it.copy(started = true) }
                    a.show("agora")
                }, u.lp(weight = 1f, right = 10))
                btns.addView(u.pill("Remarcar") {
                    s.updateTask(cur.id) { it.copy(start = (it.start + 30).coerceAtMost(23 * 60 + 59)) }
                    a.show("agora")
                })
            } else {
                btns.addView(u.pill("Terminei", primary = true) {
                    s.updateTask(cur.id) { it.copy(done = true) }
                    a.show("agora")
                }, u.lp(weight = 1f))
            }
            card.addView(btns, u.lp(top = 16))
        }
        c.addView(card, u.lp(top = 12))

        val next = s.tasks().filter { !it.done && it.id != cur?.id }.take(2)
        if (next.isNotEmpty()) {
            c.addView(u.text("A seguir", 13f, u.dim, true), u.lp(top = 20))
            for (t in next) {
                val r = u.row()
                r.background = u.shape(u.glass, 20, u.line)
                r.setPadding(u.dp(16), u.dp(14), u.dp(16), u.dp(14))
                r.addView(u.text(Clock.hhmm(t.start), 13f, u.dim), LinearLayout.LayoutParams(u.dp(56), -2))
                r.addView(u.text(t.title + ", " + t.dur + " min", 15f, u.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
                c.addView(r, u.lp(top = 8))
            }
        }

        val held = s.held().size
        val tiles = u.row()
        val avisos = u.card(u.glass, u.line, 20, 14)
        avisos.addView(u.text("Avisos", 14f, u.ink, true))
        avisos.addView(u.text(if (held == 0) "nada guardado" else held.toString() + " guardados", 11f, u.dim), u.lp(top = 2))
        avisos.setOnClickListener { a.show("avisos") }
        tiles.addView(avisos, u.lp(weight = 1f, right = 10))
        val blocked = now < s.blockUntil
        val block = u.card(if (blocked) Color.parseColor("#1F8E8BFF") else u.glass, if (blocked) u.work else u.line, 20, 14)
        block.addView(u.text(if (blocked) "Bloco travado" else "Travar 60 min", 14f, u.ink, true))
        block.addView(u.text(if (blocked) "toque para soltar" else "foco sem distração", 11f, u.dim), u.lp(top = 2))
        block.setOnClickListener {
            if (blocked) s.blockUntil = 0L else s.blockUntil = now + 60 * 60000L
            a.show("agora")
        }
        tiles.addView(block, u.lp(weight = 1f))
        c.addView(tiles, u.lp(top = 20))
        c.addView(u.pill("Nova tarefa", small = true) { addTaskDialog(a) }, u.lp(top = 14))
        return c
    }

    // ---------- Dia ----------
    fun dia(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val now = System.currentTimeMillis()
        val c = page(a)
        c.addView(u.eyebrow("Dia"))
        c.addView(u.title(dateLine(now)), u.lp(top = 4))
        val tasks = s.tasks()
        if (tasks.isEmpty()) c.addView(u.text("Sem tarefas. Adicione a primeira na tela Agora.", 14f, u.dim), u.lp(top = 16))
        for (t in tasks) {
            val isCur = !t.done && t.id == s.current()?.id
            val r = u.row()
            r.background = u.shape(if (isCur) Color.parseColor("#1AD4FF3F") else u.glass, 18, if (isCur) u.accent else u.line)
            r.setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12))
            r.addView(u.text(Clock.hhmm(t.start), 12f, if (isCur) u.accent else u.faint, true), LinearLayout.LayoutParams(u.dp(52), -2))
            val tx = u.col()
            val name = u.text(t.title, 15f, if (t.done) u.faint else u.ink, true)
            if (t.done) name.paintFlags = name.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
            tx.addView(name)
            tx.addView(u.text(t.dur.toString() + " min" + (if (t.done) ", feito" else if (t.started) ", em andamento" else ""), 12f, u.dim))
            r.addView(tx, LinearLayout.LayoutParams(0, -2, 1f))
            r.setOnClickListener {
                AlertDialog.Builder(a).setTitle(t.title).setItems(arrayOf("Concluir", "Remarcar +30 min", "Apagar")) { _, w ->
                    if (w == 0) s.updateTask(t.id) { it.copy(done = true) }
                    if (w == 1) s.updateTask(t.id) { it.copy(start = (it.start + 30).coerceAtMost(23 * 60 + 59)) }
                    if (w == 2) s.removeTask(t.id)
                    a.show("dia")
                }.show()
            }
            c.addView(r, u.lp(top = 10))
        }
        c.addView(u.pill("Nova tarefa", small = true) { addTaskDialog(a) }, u.lp(top = 14))
        val ideas = s.ideas()
        if (ideas.isNotEmpty()) {
            c.addView(u.text("Ideias guardadas", 13f, u.dim, true), u.lp(top = 22))
            for (i in ideas.takeLast(5).reversed()) {
                val card = u.card(u.glass, u.line, 16, 12)
                card.addView(u.text(i, 14f, u.ink))
                c.addView(card, u.lp(top = 8))
            }
        }
        c.addView(u.pill("Fim de dia", primary = true) { a.show("fimdia") }, u.lp(top = 22))
        return c
    }

    // ---------- Apps ----------
    fun apps(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val now = System.currentTimeMillis()
        val c = page(a)
        c.addView(u.eyebrow("Apps"))
        c.addView(u.title("Tudo aqui"), u.lp(top = 4))
        val search = EditText(a)
        search.hint = "Buscar app"
        search.setHintTextColor(u.faint)
        search.setTextColor(u.ink)
        search.background = u.shape(u.glass, 24, u.line)
        search.setPadding(u.dp(18), u.dp(12), u.dp(18), u.dp(12))
        search.inputType = InputType.TYPE_CLASS_TEXT
        c.addView(search, u.lp(top = 14))
        c.addView(u.text("Perfil " + s.profile(now).label + ". Toque no tipo para trocar: Ferramenta, Comunicação ou Distração.", 12f, u.dim), u.lp(top = 10))
        val list = u.col()
        c.addView(list, u.lp(top = 8))
        val all = Device.listApps(a)

        fun fill(q: String) {
            list.removeAllViews()
            val shown = all.filter { q.isBlank() || it.label.contains(q, ignoreCase = true) }
            for (cat in Cat.values()) {
                val group = shown.filter { s.cat(it.pkg) == cat }
                if (group.isEmpty()) continue
                val h = u.text(cat.label.uppercase(), 12f, u.faint, true)
                h.letterSpacing = 0.1f
                list.addView(h, u.lp(top = 14, bottom = 4, left = 2))
                for (app in group) {
                    val r = u.row()
                    r.background = u.shape(Color.parseColor("#0DFFFFFF"), 18)
                    r.setPadding(u.dp(12), u.dp(8), u.dp(12), u.dp(8))
                    r.minimumHeight = u.dp(56)
                    r.addView(u.initialSquare(app.label, u.colorFor(app.pkg)))
                    val tx = u.col()
                    tx.addView(u.text(app.label, 15f, u.ink, true))
                    val rule = when (cat) {
                        Cat.TOOL -> "passe de 2 min a cada 30 min"
                        Cat.COMM -> "avisos em lote, pessoas passam"
                        Cat.DISTRACTION -> if (s.inBlock(now)) "travado agora" else "pausa antes de abrir"
                    }
                    tx.addView(u.text(rule, 11f, u.dim))
                    r.addView(tx, u.lp(weight = 1f, left = 12))
                    val color = when (cat) { Cat.TOOL -> u.accent; Cat.COMM -> u.warn; Cat.DISTRACTION -> u.work }
                    r.addView(u.chip(cat.label, color) {
                        s.setCat(app.pkg, cat.next())
                        fill(search.text.toString())
                    })
                    r.setOnClickListener { Gates.open(a, app) }
                    list.addView(r, u.lp(top = 2))
                }
            }
        }
        fill("")
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable?) { fill(e?.toString() ?: "") }
            override fun beforeTextChanged(t: CharSequence?, st: Int, c: Int, af: Int) { }
            override fun onTextChanged(t: CharSequence?, st: Int, b: Int, c: Int) { }
        })
        return c
    }

    // ---------- Avisos ----------
    fun avisos(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val c = page(a)
        val held = s.held().sortedByDescending { it.ms }
        c.addView(u.eyebrow("Avisos"))
        c.addView(u.title(if (held.isEmpty()) "Nada guardado" else held.size.toString() + " avisos"), u.lp(top = 4))
        if (!Device.notifAccessOn(a)) {
            val card = u.card(Color.parseColor("#14FFB86B"), Color.parseColor("#4DFFB86B"), 20, 14)
            card.addView(u.text("Falta liberar o acesso às notificações", 14f, u.ink, true))
            card.addView(u.text("Sem ele o Aprumo não consegue guardar os avisos em lote.", 12f, u.dim), u.lp(top = 4))
            card.addView(u.pill("Liberar acesso", primary = true, small = true) { Device.openNotifAccess(a) }, u.lp(top = 10))
            c.addView(card, u.lp(top = 14))
        }
        val fast = u.card(Color.parseColor("#14FFB86B"), Color.parseColor("#4DFFB86B"), 20, 14)
        fast.addView(u.text("Passam na hora", 14f, u.ink, true))
        fast.addView(u.text(s.people().joinToString(", ") + ". Toque para editar.", 12f, u.dim), u.lp(top = 2))
        fast.setOnClickListener {
            val e = EditText(a)
            e.setText(s.people().joinToString(", "))
            AlertDialog.Builder(a).setTitle("Quem passa na hora (separe por vírgula)").setView(e)
                .setPositiveButton("Salvar") { _, _ ->
                    s.setPeople(e.text.toString().split(",").map { it.trim() }.filter { it.isNotEmpty() })
                    a.show("avisos")
                }.setNegativeButton("Cancelar", null).show()
        }
        c.addView(fast, u.lp(top = 14))
        c.addView(u.text("Tocar num aviso abre a conversa certa, não só o app.", 12f, u.dim), u.lp(top = 12))
        for (h in held) {
            val r = u.row()
            r.background = u.shape(u.glassStrong, 18, u.line)
            r.setPadding(u.dp(12), u.dp(10), u.dp(12), u.dp(10))
            r.addView(u.initialSquare(h.label, u.colorFor(h.pkg)))
            val tx = u.col()
            tx.addView(u.text(if (h.title.isNotEmpty()) h.title else h.label, 14f, u.ink, true))
            tx.addView(u.text(h.label + (if (h.text.isNotEmpty()) ": " + h.text else ""), 12f, u.dim))
            r.addView(tx, u.lp(weight = 1f, left = 12))
            val cal = Calendar.getInstance(); cal.timeInMillis = h.ms
            r.addView(u.text(Clock.hhmm(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)), 11f, u.faint))
            r.setOnClickListener {
                val pi = HeldBox.intents[h.id]
                var done = false
                if (pi != null) {
                    try { pi.send(); done = true } catch (e: Exception) { }
                }
                if (!done) Device.launch(a, h.pkg)
            }
            c.addView(r, u.lp(top = 8))
        }
        if (held.isNotEmpty()) {
            c.addView(u.pill("Tudo visto", primary = true) {
                s.clearHeld()
                HeldBox.intents.clear()
                Device.badge(a, 0)
                a.show("avisos")
            }, u.lp(top = 18))
        }
        return c
    }

    // ---------- Perfis ----------
    fun perfis(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val now = System.currentTimeMillis()
        val c = page(a)
        c.addView(u.eyebrow("Perfis"))
        c.addView(u.title("Um perfil por momento"), u.lp(top = 4))
        c.addView(u.text("O Aprumo troca sozinho pelo horário (trabalho em dia útil, das 8h às 17h). Você pode escolher na mão.", 13f, u.dim), u.lp(top = 8))
        val current = s.profile(now)
        val desc = mapOf(
            Profile.WORK to "Bloco travado: distrações só abrem com motivo e 1 min de espera. Mensagens em lote.",
            Profile.HOME to "Distrações com pausa curta. Avisos guardados, pessoas passam.",
            Profile.STUDY to "Foco em ferramentas. Pausa de distração e pessoas passam na hora."
        )
        for (p in Profile.values()) {
            val on = p == current
            val color = if (p == Profile.WORK) u.work else u.accent
            val card = u.card(if (on) (color and 0x00FFFFFF) or 0x1F000000 else u.glass, if (on) color else u.line, 24, 16)
            card.addView(u.text(p.label + (if (on) "  (ativo)" else ""), 18f, u.ink, true))
            card.addView(u.text(desc[p] ?: "", 13f, u.dim), u.lp(top = 6))
            card.setOnClickListener { s.manualProfile = p.name; a.show("perfis") }
            c.addView(card, u.lp(top = 12))
        }
        if (s.manualProfile.isNotEmpty()) {
            c.addView(u.pill("Voltar ao automático", small = true) { s.manualProfile = ""; a.show("perfis") }, u.lp(top = 12))
        }
        val blocked = now < s.blockUntil
        val block = u.card(Color.parseColor("#1A8E8BFF"), Color.parseColor("#668E8BFF"), 20, 14)
        block.addView(u.text("Bloco travado (você marca)", 14f, u.ink, true))
        block.addView(u.text(if (blocked) "Ativo. Toque para soltar." else "Toque para travar 60 min. Fora dos blocos, tudo flui.", 12f, u.dim), u.lp(top = 4))
        block.setOnClickListener {
            if (blocked) s.blockUntil = 0L else s.blockUntil = now + 60 * 60000L
            a.show("perfis")
        }
        c.addView(block, u.lp(top = 16))
        return c
    }

    // ---------- Fim de dia ----------
    fun fimDia(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val now = System.currentTimeMillis()
        val c = page(a)
        val tasks = s.tasks()
        val done = tasks.count { it.done }
        val left = tasks.filter { !it.done }
        c.addView(u.eyebrow("Fim de dia"))
        c.addView(u.title(dateLine(now)), u.lp(top = 4))
        val msg = u.card(Color.parseColor("#1AD4FF3F"), Color.parseColor("#66D4FF3F"), 28, 22)
        msg.addView(u.text(if (tasks.isNotEmpty() && left.isEmpty()) "Você terminou tudo hoje." else "Dia fechado.", 28f, u.ink, true))
        msg.addView(u.text("Sem cobrança. O que ficou é só ponto de partida para amanhã.", 14f, u.dim), u.lp(top = 8))
        c.addView(msg, u.lp(top = 16))
        val tiles = u.row()
        val t1 = u.card(u.glass, u.line, 20, 14)
        t1.addView(u.text(done.toString() + " de " + tasks.size, 26f, u.ink, true))
        t1.addView(u.text("tarefas feitas", 12f, u.dim))
        tiles.addView(t1, u.lp(weight = 1f, right = 10))
        val t2 = u.card(u.glass, u.line, 20, 14)
        t2.addView(u.text(s.opensToday(now).toString(), 26f, u.ink, true))
        t2.addView(u.text("aberturas de app", 12f, u.dim))
        tiles.addView(t2, u.lp(weight = 1f))
        c.addView(tiles, u.lp(top = 14))
        if (left.isNotEmpty()) {
            val card = u.card(u.glass, u.line, 22, 16)
            card.addView(u.text("Fica para amanhã", 13f, u.dim, true))
            for (t in left) card.addView(u.text(t.title + ", " + t.dur + " min", 15f, u.ink, true), u.lp(top = 8))
            c.addView(card, u.lp(top = 14))
        }
        c.addView(u.pill("Encerrar o dia", primary = true) { a.show("agora") }, u.lp(top = 20))
        return c
    }
}
