package com.gabriel.aprumo.ui

import android.app.AlertDialog
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import com.gabriel.aprumo.domain.Clock
import com.gabriel.aprumo.domain.Routine
import com.gabriel.aprumo.domain.Task
import com.gabriel.focotdah.domain.Family

/** Falar (ideias e voz), Rotinas e Família. */
object Screens2 {
    private fun page(a: MainActivity): LinearLayout = Screens.page(a)

    // ---------- Falar ----------
    fun falar(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val c = page(a)
        c.addView(u.eyebrow("Falar"))
        c.addView(u.title("O que você precisa?"), u.lp(top = 4))
        c.addView(u.text("Diga ou escreva: anotar ideia, rota para um lugar, timer, criar tarefa, abrir app, bom dia à família, tempo.", 13f, u.dim), u.lp(top = 8))
        val box = EditText(a)
        box.hint = "Fale ou escreva"
        box.setHintTextColor(u.faint)
        box.setTextColor(u.ink)
        box.textSize = 16f
        box.minLines = 2
        box.gravity = Gravity.TOP
        box.background = u.shape(u.glass, 20, Color.parseColor("#59D4FF3F"))
        box.setPadding(u.dp(16), u.dp(12), u.dp(16), u.dp(12))
        c.addView(box, u.lp(top = 14))
        val btns = u.row()
        btns.addView(u.pill("Falar", primary = true) { a.startVoice { t -> box.setText(t); VoiceExec.run(a, t) } }, u.lp(weight = 1f, right = 10))
        btns.addView(u.pill("Enviar") {
            val t = box.text.toString().trim()
            if (t.isNotEmpty()) VoiceExec.run(a, t)
        }, u.lp(weight = 1f))
        c.addView(btns, u.lp(top = 12))
        c.addView(u.pill("Anotar ideia", small = true) { Capture.show(a, false) }, u.lp(top = 10))

        val ideas = s.ideas().sortedByDescending { it.ms }
        c.addView(u.text("Ideias guardadas", 13f, u.dim, true), u.lp(top = 22))
        if (ideas.isEmpty()) c.addView(u.text("Nenhuma ainda. Fale uma e ela fica aqui.", 13f, u.faint), u.lp(top = 8))
        for (i in ideas) {
            val card = u.card(u.glass, u.line, 18, 14)
            card.addView(u.text(i.text, 15f, u.ink))
            if (i.sent) card.addView(u.text("já enviada ao Claude", 11f, u.faint), u.lp(top = 4))
            val row = u.row()
            row.addView(u.pill("Enviar ao Claude", small = true) {
                a.store.markIdeaSent(i.id)
                a.sendToClaude(i.text)
                a.show("falar")
            }, u.lp(weight = 1f, right = 8))
            row.addView(u.pill("Virar tarefa", small = true) { Screens.addTaskDialog(a, i.text); }, u.lp(weight = 1f, right = 8))
            row.addView(u.pill("Apagar", small = true) { a.store.removeIdea(i.id); a.show("falar") }, u.lp(weight = 1f))
            card.addView(row, u.lp(top = 10))
            c.addView(card, u.lp(top = 8))
        }
        return c
    }

    // ---------- Rotinas ----------
    private val DAY_NAMES = arrayOf("D", "S", "T", "Q", "Q", "S", "S")

    private fun daysText(mask: Int): String {
        if (mask == 127) return "todo dia"
        if (mask == 62) return "dias úteis"
        val names = arrayOf("dom", "seg", "ter", "qua", "qui", "sex", "sáb")
        return (0..6).filter { (mask and (1 shl it)) != 0 }.joinToString(", ") { names[it] }
    }

    fun rotinas(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val now = System.currentTimeMillis()
        val c = page(a)
        val head = u.row()
        val ht = u.col()
        ht.addView(u.eyebrow("Rotinas"))
        ht.addView(u.title("Hábitos do dia"), u.lp(top = 4))
        head.addView(ht, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(u.chip("Dia", u.ink) { a.show("dia") })
        c.addView(head)
        c.addView(u.text("Aparecem sozinhas na linha do Dia. Toque para mudar horário, dias ou apagar.", 13f, u.dim), u.lp(top = 8))
        for (r in s.routines()) {
            val card = u.card(u.glass, u.line, 20, 14)
            card.addView(u.text(r.title, 15f, u.ink, true))
            card.addView(u.text(r.times.sorted().joinToString(" e ") { Clock.hhmm(it) } + ", " + daysText(r.days), 12f, u.dim), u.lp(top = 2))
            val dots = u.row()
            val w = s.week(r.id, now)
            for (hit in w) {
                val d = View(a)
                d.background = u.shape(if (hit) u.accent else Color.parseColor("#26FFFFFF"), 6)
                dots.addView(d, u.lp(width = u.dp(12), right = 6).also { it.height = u.dp(12) })
            }
            dots.addView(u.text("  últimos 7 dias", 11f, u.faint))
            card.addView(dots, u.lp(top = 10))
            card.setOnClickListener { editRoutine(a, r) }
            c.addView(card, u.lp(top = 10))
        }
        c.addView(u.pill("Nova rotina", primary = true) {
            editRoutine(a, Routine(System.currentTimeMillis(), "", "normal", listOf(8 * 60), 127))
        }, u.lp(top = 16))
        return c
    }

    fun editRoutine(a: MainActivity, r: Routine) {
        val u = a.ui
        val box = u.col()
        box.setPadding(u.dp(20), u.dp(8), u.dp(20), 0)
        val title = EditText(a); title.hint = "Nome da rotina"; title.setText(r.title)
        val times = EditText(a); times.hint = "Horários (ex.: 8:00, 14:30)"
        times.setText(r.times.sorted().joinToString(", ") { (it / 60).toString() + ":" + (if (it % 60 < 10) "0" else "") + (it % 60) })
        box.addView(title); box.addView(times)
        val days = ArrayList<CheckBox>()
        val dr = u.row()
        for (i in 0..6) {
            val cb = CheckBox(a)
            cb.text = DAY_NAMES[i]
            cb.setTextColor(u.ink)
            cb.isChecked = (r.days and (1 shl i)) != 0
            days.add(cb)
            dr.addView(cb, LinearLayout.LayoutParams(0, -2, 1f))
        }
        box.addView(dr, u.lp(top = 8))
        val exists = a.store.routines().any { it.id == r.id }
        val b = AlertDialog.Builder(a).setTitle(if (exists) "Editar rotina" else "Nova rotina").setView(box)
            .setPositiveButton("Salvar") { _, _ ->
                val ts = times.text.toString().split(",", " e ").mapNotNull { Clock.parse(it) }
                var mask = 0
                for (i in 0..6) if (days[i].isChecked) mask = mask or (1 shl i)
                if (title.text.isBlank() || ts.isEmpty() || mask == 0) {
                    a.toast("Preciso do nome, de um horário e de um dia.")
                } else {
                    a.store.upsertRoutine(Routine(r.id, title.text.toString().trim(), r.kind, ts.sorted(), mask))
                    a.show(a.currentScreen())
                }
            }.setNegativeButton("Cancelar", null)
        if (exists) b.setNeutralButton("Apagar") { _, _ -> a.store.removeRoutine(r.id); a.show(a.currentScreen()) }
        b.show()
    }

    // ---------- Família ----------
    fun familia(a: MainActivity): View {
        val u = a.ui
        val s = a.store
        val c = page(a)
        val head = u.row()
        val ht = u.col()
        ht.addView(u.eyebrow("Família"))
        ht.addView(u.title("Bom dia"), u.lp(top = 4))
        head.addView(ht, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(u.chip("Dia", u.ink) { a.show("dia") })
        c.addView(head)
        c.addView(u.text("O Aprumo abre a conversa com a mensagem pronta; você só toca em enviar. Ao voltar, ele abre a próxima pessoa.", 13f, u.dim), u.lp(top = 8))
        val contacts = s.contacts()
        for (ct in contacts) {
            val card = u.card(u.glass, u.line, 20, 14)
            val row = u.row()
            val tx = u.col()
            tx.addView(u.text(ct.name, 16f, u.ink, true))
            tx.addView(u.text(if (ct.phone.isBlank()) "falta o telefone" else ct.phone, 12f, if (ct.phone.isBlank()) u.warn else u.dim))
            row.addView(tx, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(u.chip(if (ct.on) "Todo dia" else "Desligado", u.accent, ct.on) {
                s.updateContact(ct.key) { it.copy(on = !it.on) }
                a.show("familia")
            })
            card.addView(row)
            card.addView(u.text(Family.textFor(ct.key, ct.msg), 12f, u.faint), u.lp(top = 8))
            card.setOnClickListener { editContact(a, ct) }
            c.addView(card, u.lp(top = 10))
        }
        c.addView(u.pill("Mandar bom dia agora", primary = true) {
            FamilyFlow.start(a, s.contacts().filter { it.on })
        }, u.lp(top = 16))
        return c
    }

    private fun editContact(a: MainActivity, ct: com.gabriel.aprumo.domain.Contact) {
        val u = a.ui
        val box = u.col()
        box.setPadding(u.dp(20), u.dp(8), u.dp(20), 0)
        val phone = EditText(a); phone.hint = "Telefone com DDD (ex.: 11 91234 5678)"; phone.inputType = InputType.TYPE_CLASS_PHONE; phone.setText(ct.phone)
        val msg = EditText(a); msg.hint = "Mensagem (vazio = a padrão)"; msg.setText(ct.msg)
        box.addView(phone); box.addView(msg)
        AlertDialog.Builder(a).setTitle(ct.name).setView(box)
            .setPositiveButton("Salvar") { _, _ ->
                val p = if (phone.text.isBlank()) "" else com.gabriel.aprumo.device.Go.phone(phone.text.toString())
                a.store.updateContact(ct.key) { it.copy(phone = p, msg = msg.text.toString().trim()) }
                a.show("familia")
            }.setNegativeButton("Cancelar", null).show()
    }
}

/** Sequência do bom-dia: abre uma conversa por vez; ao voltar ao Aprumo, oferece a próxima. */
object FamilyFlow {
    fun start(a: MainActivity, who: List<com.gabriel.aprumo.domain.Contact>) {
        val q = who.filter { it.phone.isNotBlank() }
        if (q.isEmpty()) { a.toast("Falta o telefone das pessoas (toque em cada uma)."); return }
        a.famQueue = q
        a.famIdx = 0
        open(a)
    }

    fun startOne(a: MainActivity, key: String) {
        val ct = a.store.contacts().firstOrNull { it.key == key }
        if (ct == null || ct.phone.isBlank()) { a.toast("Falta o telefone dessa pessoa."); return }
        a.famQueue = listOf(ct)
        a.famIdx = 0
        open(a)
    }

    private fun open(a: MainActivity) {
        val ct = a.famQueue[a.famIdx]
        a.famAt = System.currentTimeMillis()
        if (!com.gabriel.aprumo.device.Go.whatsapp(a, com.gabriel.aprumo.device.Go.phone(ct.phone), Family.textFor(ct.key, ct.msg))) {
            a.famAt = 0L
            a.toast("Não consegui abrir o WhatsApp.")
        }
    }

    fun onResume(a: MainActivity) {
        if (a.famQueue.isEmpty() || a.famAt == 0L) return
        if (System.currentTimeMillis() - a.famAt < 2500) return
        a.famAt = 0L
        val next = a.famIdx + 1
        if (next >= a.famQueue.size) {
            a.famQueue = emptyList()
            val now = System.currentTimeMillis()
            for (r in a.store.routines().filter { it.kind == "bomdia" }) for (t in r.times) a.store.setDone(r.id, t, now, true)
            a.toast("Bom dia enviado.")
            return
        }
        val nxt = a.famQueue[next]
        AlertDialog.Builder(a).setTitle("Próximo: " + nxt.name).setMessage("Abrir a conversa de " + nxt.name + " com a mensagem pronta?")
            .setPositiveButton("Abrir") { _, _ -> a.famIdx = next; open(a) }
            .setNegativeButton("Parar") { _, _ -> a.famQueue = emptyList() }
            .setCancelable(false).show()
    }
}
