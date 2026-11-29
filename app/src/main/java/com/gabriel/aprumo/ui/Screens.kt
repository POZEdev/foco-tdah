package com.gabriel.aprumo.ui

import android.app.AlertDialog
import android.graphics.Color
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import com.gabriel.aprumo.device.Device
import com.gabriel.aprumo.device.HeldBox
import com.gabriel.aprumo.device.WxFetch
import com.gabriel.aprumo.domain.Clock
import com.gabriel.aprumo.domain.DayItem
import com.gabriel.aprumo.domain.Profile
import com.gabriel.aprumo.domain.Task
import com.gabriel.aprumo.domain.WxText
import com.gabriel.focotdah.domain.Water
import java.util.Calendar

/** As telas do protótipo, uma função cada. */
object Screens {
    fun page(a: MainActivity): LinearLayout {
        val c = a.ui.col()
        c.setPadding(a.ui.dp(24), a.ui.dp(16), a.ui.dp(24), a.ui.dp(16))
        return c
    }

    fun dateLine(now: Long): String {
        val days = arrayOf("Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado")
        val c = Calendar.getInstance()
        c.timeInMillis = now
        return days[c.get(Calendar.DAY_OF_WEEK) - 1] + ", " + c.get(Calendar.DAY_OF_MONTH)
    }

    fun addTaskDialog(a: MainActivity, presetTitle: String = "") {
        val u = a.ui
        val box = u.col()
        box.setPadding(u.dp(20), u.dp(8), u.dp(20), 0)
        val title = EditText(a); title.hint = "Tarefa (ex.: Piano)"; title.setText(presetTitle)
        val hour = EditText(a); hour.hint = "Hora (ex.: 19:10)"; hour.inputType = InputType.TYPE_CLASS_DATETIME
        val dur = EditText(a); dur.hint = "Minutos (ex.: 20)"; dur.inputType = InputType.TYPE_CLASS_NUMBER
        val first = EditText(a); first.hint = "Primeiro passo (opcional)"
        box.addView(title); box.addView(hour); box.addView(dur); box.addView(first)
        AlertDialog.Builder(a).setTitle("Nova tarefa").setView(box)
            .setPositiveButton("Adicionar") { _, _ ->
                val st = Clock.parse(hour.text.toString())
                val d = dur.text.toString().toIntOrNull() ?: 20
                if (title.text.isBlank() || st == null) {
                    a.toast("Preciso do nome e de uma hora válida.")
                } else {
                    a.store.addTask(Task(System.currentTimeMillis(), title.text.toString().trim(), st, d, first.text.toString().trim(), false, false))
                    a.show("agora")
                }
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun wxLine(w: com.gabriel.aprumo.domain.Wx): String = WxText.icon(w.code) + " " + w.temp + "° " + WxText.rainChip(w)

    // ---------- Agora ----------
    fun agora(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val now = System.currentTimeMillis()
        val nowMin = Clock.minuteOfDay(now)
        val c = page(a)
        val top = u.row()
        top.addView(u.text("aprumo", 20f, u.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(u.chip("Perfil " + s.profile(now).label, u.accent) { a.show("perfis") })
        c.addView(top)

        val dateRow = u.row()
        dateRow.addView(u.text(dateLine(now) + ", " + Clock.hhmm(nowMin), 13f, u.dim), LinearLayout.LayoutParams(0, -2, 1f))
        val wx = u.chip("Tempo", u.dim) { a.show("tempo") }
        dateRow.addView(wx)
        c.addView(dateRow, u.lp(top = 12))
        val place = s.mainPlaceOrFirst()
        if (place != null) {
            val cached = WxFetch.cached(s, place)
            if (cached != null) wx.text = wxLine(cached)
            WxFetch.refresh(s, place, false) { w -> wx.text = wxLine(w) }
        }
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

        // uma frase de insight, sem relatório: só quando uma distração já foi aberta 3 vezes ou mais hoje
        val top1 = s.topDistractionToday(now)
        if (top1 != null && top1.second >= 3) {
            val extra = if (cur != null && !cur.started) " Que tal começar " + cur.title + "?" else ""
            val ins = u.card(Color.parseColor("#1A8E8BFF"), Color.parseColor("#598E8BFF"), 16, 10)
            ins.addView(u.text("Hoje você abriu " + top1.first + " " + top1.second + " vezes." + extra, 12f, Color.parseColor("#C9C7FF")))
            c.addView(ins, u.lp(top = 12))
        }

        // a seguir: o próximo item, de tarefa ou de rotina
        val nextTask = s.tasks().filter { !it.done && it.id != cur?.id }.map { Triple(it.start, it.title + ", " + it.dur + " min", false) }
        val nextRoutine = s.routineItemsToday(now).filter { !it.done && it.time >= nowMin - 30 }.map { Triple(it.time, it.title, true) }
        val next = (nextTask + nextRoutine).sortedBy { it.first }.firstOrNull()
        if (next != null) {
            c.addView(u.text("A seguir", 13f, u.dim, true), u.lp(top = 16))
            val r = u.row()
            r.background = u.shape(u.glass, 20, u.line)
            r.setPadding(u.dp(16), u.dp(14), u.dp(16), u.dp(14))
            r.addView(u.text(Clock.hhmm(next.first), 13f, u.dim), LinearLayout.LayoutParams(u.dp(56), -2))
            r.addView(u.text(next.second, 15f, u.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
            if (next.third) r.addView(u.text("↻", 13f, u.faint))
            c.addView(r, u.lp(top = 8))
        }

        val tiles = u.row()
        val ml = s.waterMl(now)
        val water = u.card(Color.parseColor("#1AFFB86B"), Color.parseColor("#4DFFB86B"), 20, 14)
        water.addView(u.text(Water.fmt(ml) + " de 2 L", 14f, u.ink, true))
        water.addView(u.text("toque: +1 copo", 11f, u.dim), u.lp(top = 2))
        water.setOnClickListener {
            s.addWater(System.currentTimeMillis())
            a.show("agora")
        }
        tiles.addView(water, u.lp(weight = 1f, right = 10))
        val avisos = u.card(u.glass, u.line, 20, 14)
        avisos.addView(u.text("Avisos", 14f, u.ink, true))
        val lot = s.nextNoticeLot(now)
        avisos.addView(u.text(if (lot != null) "próximo lote às " + Clock.hhmm(lot) else "sem mais lotes hoje", 11f, u.dim), u.lp(top = 2))
        avisos.setOnClickListener { a.show("avisos") }
        tiles.addView(avisos, u.lp(weight = 1f))
        c.addView(tiles, u.lp(top = 16))

        val quick = u.row()
        val baby = s.baby(now)
        val blocked = now < s.blockUntil
        val study = u.pill("Estudar", small = true) {
            if (s.profile(System.currentTimeMillis()) == Profile.WORK && !s.baby(System.currentTimeMillis())) {
                a.toast("Estudar fica para depois das 17h.")
            } else {
                a.sendToClaude("Quero estudar IA e vibe coding agora. Me guie numa sessão ativa de 20 minutos: explique um conceito curto, me peça para praticar e corrija.")
            }
        }
        quick.addView(study, u.lp(weight = 1f, right = 8))
        val babyBtn = u.pill(if (baby) "Bebê: voltar" else "Bebê, pausar", small = true) {
            val t = System.currentTimeMillis()
            s.babyUntil = if (s.baby(t)) 0L else t + 60 * 60000L
            a.show("agora")
        }
        quick.addView(babyBtn, u.lp(weight = 1f, right = 8))
        val lock = u.pill(if (blocked) "Soltar bloco" else "Travar 60", small = true) {
            val t = System.currentTimeMillis()
            s.blockUntil = if (t < s.blockUntil) 0L else t + 60 * 60000L
            a.show("agora")
        }
        quick.addView(lock, u.lp(weight = 1f))
        c.addView(quick, u.lp(top = 12))
        return c
    }

    // ---------- Dia ----------
    private class Entry(val time: Int, val task: Task?, val item: DayItem?)

    fun dia(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val now = System.currentTimeMillis()
        val nowMin = Clock.minuteOfDay(now)
        val c = page(a)
        val head = u.row()
        val ht = u.col()
        ht.addView(u.eyebrow("Dia"))
        ht.addView(u.title(dateLine(now)), u.lp(top = 4))
        head.addView(ht, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(u.chip("↻ Rotinas", u.ink) { a.show("rotinas") })
        c.addView(head)

        val entries = ArrayList<Entry>()
        for (t in s.tasks()) entries.add(Entry(t.start, t, null))
        for (i in s.routineItemsToday(now)) entries.add(Entry(i.time, null, i))
        entries.sortBy { it.time }
        val curId = s.current()?.id
        if (entries.isEmpty()) c.addView(u.text("Sem nada hoje. Adicione uma tarefa ou uma rotina.", 14f, u.dim), u.lp(top = 16))
        for (e in entries) {
            val t = e.task
            val it2 = e.item
            val r = u.row()
            val isCur = t != null && !t.done && t.id == curId
            val done = if (t != null) t.done else (it2?.done ?: false)
            val tint = when {
                isCur -> Color.parseColor("#1AD4FF3F")
                it2 != null && it2.kind == "agua" -> Color.parseColor("#14FFB86B")
                it2 != null && it2.kind == "avisos" -> Color.parseColor("#14FFB86B")
                else -> u.glass
            }
            r.background = u.shape(tint, 18, if (isCur) u.accent else u.line)
            r.setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12))
            r.addView(u.text(Clock.hhmm(e.time), 12f, if (isCur) u.accent else u.faint, true), LinearLayout.LayoutParams(u.dp(52), -2))
            val tx = u.col()
            val title = if (t != null) t.title else (it2?.title ?: "")
            val name = u.text(title, 15f, if (done) u.faint else u.ink, true)
            if (done) name.paintFlags = name.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
            tx.addView(name)
            val sub = if (t != null) t.dur.toString() + " min" + (if (t.done) ", feito" else if (t.started) ", em andamento" else "")
            else (if (done) "feito" else (it2?.sub ?: ""))
            if (sub.isNotEmpty()) tx.addView(u.text(sub, 12f, u.dim))
            r.addView(tx, LinearLayout.LayoutParams(0, -2, 1f))
            if (it2 != null) r.addView(u.text("↻", 13f, u.faint))
            if (t != null) {
                r.setOnClickListener {
                    AlertDialog.Builder(a).setTitle(t.title).setItems(arrayOf("Concluir", "Remarcar +30 min", "Apagar")) { _, w ->
                        if (w == 0) s.updateTask(t.id) { it.copy(done = true) }
                        if (w == 1) s.updateTask(t.id) { it.copy(start = (it.start + 30).coerceAtMost(23 * 60 + 59)) }
                        if (w == 2) s.removeTask(t.id)
                        a.show("dia")
                    }.show()
                }
            } else if (it2 != null) {
                r.setOnClickListener { routineMenu(a, it2) }
            }
            c.addView(r, u.lp(top = 10))
        }
        if (nowMin >= 23 * 60) c.addView(u.text("Passou das 23h. Hora de dormir.", 13f, u.work, true), u.lp(top = 12))
        c.addView(u.text("↻ marca rotina: repete sozinha. Segure em Rotinas para mudar horário, dias ou apagar.", 11f, u.faint), u.lp(top = 12))
        c.addView(u.pill("Nova tarefa", small = true) { addTaskDialog(a) }, u.lp(top = 14))
        c.addView(u.pill("Fim de dia", primary = true) { a.show("fimdia") }, u.lp(top = 14))
        return c
    }

    /** Toque numa rotina da linha do Dia: fazer, marcar ou editar. */
    private fun routineMenu(a: MainActivity, it: DayItem) {
        val s = a.store
        val now = System.currentTimeMillis()
        val labels = ArrayList<String>()
        val acts = ArrayList<() -> Unit>()
        when (it.kind) {
            "agua" -> { labels.add("Bebi 1 copo (160 ml)"); acts.add { s.addWater(now) } }
            "bomdia" -> { labels.add("Mandar o bom dia"); acts.add { a.show("familia") } }
            "ligar" -> { labels.add("Abrir a família"); acts.add { a.show("familia") } }
            "avisos" -> { labels.add("Ver os avisos"); acts.add { a.show("avisos") } }
        }
        labels.add(if (it.done) "Desmarcar" else "Marcar como feito")
        acts.add { s.setDone(it.routineId, it.time, now, !it.done) }
        labels.add("Editar rotina")
        acts.add { val r = s.routines().firstOrNull { x -> x.id == it.routineId }; if (r != null) Screens2.editRoutine(a, r) }
        AlertDialog.Builder(a).setTitle(it.title).setItems(labels.toTypedArray()) { _, w ->
            acts[w]()
            if (w != labels.size - 1) a.show(a.currentScreen())
        }.show()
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
