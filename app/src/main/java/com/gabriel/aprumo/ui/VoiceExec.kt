package com.gabriel.aprumo.ui

import android.app.AlertDialog
import com.gabriel.aprumo.device.AppInfo
import com.gabriel.aprumo.device.Device
import com.gabriel.aprumo.device.Go
import com.gabriel.aprumo.domain.Clock
import com.gabriel.aprumo.domain.Routine
import com.gabriel.aprumo.domain.Task
import com.gabriel.focotdah.domain.Ask
import com.gabriel.focotdah.domain.Assistant
import com.gabriel.focotdah.domain.FinishNamedAsk
import com.gabriel.focotdah.domain.NewTaskAsk
import com.gabriel.focotdah.domain.TaskTalk
import com.gabriel.focotdah.domain.Voice
import com.gabriel.focotdah.domain.Water

/** Executa o que foi dito. Sem a trava antiga de propósito: falou, fez. Só o bloco travado ainda recusa distração. */
object VoiceExec {
    private fun has(n: String, vararg p: String): Boolean = p.any { n.contains(it) }

    fun run(a: MainActivity, text: String) {
        val s = a.store
        val now = System.currentTimeMillis()
        val n = Voice.norm(text).trim()

        // frases que o Aprumo resolve sozinho, antes do entendedor geral
        if (has(n, "bom dia") && has(n, "familia", "pais", "todos", "mae", "pai", "avo", "vo ")) {
            val who = s.contacts()
            val one = who.firstOrNull { has(n, Voice.norm(it.name)) && !has(n, "familia", "todos") }
            if (one != null) FamilyFlow.startOne(a, one.key) else FamilyFlow.start(a, who.filter { it.on })
            return
        }
        if ((has(n, "mande", "manda", "mandar", "envie", "envia", "enviar") && has(n, "mensagem", "recado", "oi")) || has(n, "fala com", "falar com")) {
            val one = s.contacts().firstOrNull { has(n, Voice.norm(it.name)) }
            if (one != null) { FamilyFlow.startOne(a, one.key); return }
        }
        if (has(n, "bebi agua", "tomei agua", "tomei um copo", "bebi um copo", "mais um copo")) {
            s.addWater(now)
            a.toast("Anotado: " + Water.fmt(s.waterMl(now)) + " hoje.")
            if (a.currentScreen() == "agora") a.show("agora")
            return
        }
        if (has(n, "vai chover", "previsao", "como esta o tempo", "como ta o tempo", "tempo hoje", "clima")) { a.show("tempo"); return }
        if (has(n, "estudar", "quero estudar")) {
            a.sendToClaude("Quero estudar IA e vibe coding agora. Me guie numa sessão ativa de 20 minutos: explique um conceito curto, me peça para praticar e corrija.")
            return
        }
        if (has(n, "timer", "cronometro", "temporizador", "me avisa em", "me avise em")) {
            val m = TaskTalk.parseMinutes(text)
            if (m != null && m > 0) {
                if (Go.timer(a, m * 60, "Aprumo")) a.toast("Timer de " + m + " min.") else a.toast("Não consegui criar o timer.")
                return
            }
        }
        val route = Regex("^(?:me )?(?:leva|levar|rota|ir|vou|navegar|navega|como chego)(?: me)?(?: para| pra| ate| no| na| em| ao| a| o)? (.+)$").find(n)
        if (route != null && !has(n, "tela", "avisos", "apps")) {
            val dest = route.groupValues[1].trim()
            if (dest.length > 2) {
                if (Go.route(a, dest)) a.toast("Rota para " + dest + ".")
                return
            }
        }

        val apps = Device.listApps(a)
        val appPairs = apps.map { Pair(it.pkg, it.label) }
        val tasks = s.tasks().filter { !it.done }.map { Pair(it.id.toString(), it.title) }
        val quicks = s.contacts().map { it.name }
        val r = Assistant.parse(text, appPairs, tasks, quicks)
        when (r) {
            is Ask.OpenApp -> {
                val app = apps.firstOrNull { it.pkg == r.pkg }
                if (app != null) Gates.voiceOpen(a, app, r.minutes)
            }
            is Ask.Search -> {
                if (!Go.search(a, r.where, r.query)) a.toast("Não consegui pesquisar.")
            }
            is Ask.Idea -> {
                s.addIdea(r.text)
                a.toast("Ideia guardada em Falar.")
                if (a.currentScreen() == "falar") a.show("falar")
            }
            is Ask.IdeaMode -> Capture.show(a, true)
            is Ask.Go -> a.show(screenOf(r.screen))
            is Ask.StartTask -> {
                val id = r.id.toLongOrNull()
                if (id != null) { s.updateTask(id) { it.copy(started = true) }; a.toast("Começou."); a.show("agora") }
            }
            is FinishNamedAsk -> {
                val id = r.id.toLongOrNull()
                if (id != null) { s.updateTask(id) { it.copy(done = true) }; a.toast("Feito."); a.show("agora") }
            }
            is Ask.FinishTask -> {
                val cur = s.current()
                if (cur != null) { s.updateTask(cur.id) { it.copy(done = true) }; a.toast("Feito: " + cur.title); a.show("agora") }
                else a.toast("Nada em andamento.")
            }
            is Ask.StopTask -> {
                val cur = s.current()
                if (cur != null) s.updateTask(cur.id) { it.copy(started = false) }
                a.show("agora")
            }
            is Ask.BabyOn -> { s.babyUntil = now + 60 * 60000L; a.toast("Bebê: pausa de 1 hora."); a.show("agora") }
            is Ask.BabyOff -> { s.babyUntil = 0L; a.toast("Bebê: de volta."); a.show("agora") }
            is Ask.Next -> {
                val cur = s.current()
                a.toast(if (cur != null) cur.title + " às " + Clock.hhmm(cur.start) else "Nada pendente.")
            }
            is Ask.Clock -> a.toast("Agora são " + Clock.hhmm(Clock.minuteOfDay(now)))
            is Ask.NoticeCount -> a.toast(s.held().size.toString() + " avisos guardados.")
            is Ask.QuickOpen -> {
                val ct = s.contacts().firstOrNull { it.name.equals(r.label, true) }
                if (ct != null) FamilyFlow.startOne(a, ct.key) else a.toast("Não achei " + r.label)
            }
            is NewTaskAsk -> createTask(a, r)
            is Ask.Chat -> a.toast(when (r.kind) {
                "help" -> "Diga: anotar ideia, rota para um lugar, timer 10 minutos, criar tarefa, bom dia à família, abrir um app."
                "praise" -> "Mandou bem. Descanse um pouco."
                "struggle" -> "Respire. Faça só os primeiros 5 minutos da próxima tarefa."
                "thanks" -> "De nada."
                else -> "Estou aqui."
            })
            is Ask.Unknown -> {
                AlertDialog.Builder(a).setTitle("Não entendi").setMessage("Guardar como ideia?\n\n" + r.text)
                    .setPositiveButton("Guardar") { _, _ -> s.addIdea(r.text); a.toast("Ideia guardada."); a.show("falar") }
                    .setNegativeButton("Não", null).show()
            }
            else -> a.toast("Entendi, mas ainda não sei fazer isso.")
        }
    }

    private fun screenOf(old: String): String = when (old) {
        "notices" -> "avisos"
        "ideas" -> "falar"
        "tasks", "home" -> "agora"
        "endday" -> "fimdia"
        "wheel" -> "apps"
        else -> "agora"
    }

    private fun createTask(a: MainActivity, r: NewTaskAsk) {
        val s = a.store
        val now = System.currentTimeMillis()
        val title = r.title.trim().replaceFirstChar { it.uppercase() }
        if (title.isEmpty()) { Screens.addTaskDialog(a); return }
        val sched = r.sched
        val mins = r.minutes ?: 20
        if (sched != null && !sched.once) {
            var mask = 0
            for (d in sched.days) mask = mask or (1 shl (d.value % 7))
            s.upsertRoutine(Routine(now, title, "normal", listOf(sched.startMin), mask))
            a.toast("Rotina criada: " + title + " às " + Clock.hhmm(sched.startMin))
            a.show("dia")
            return
        }
        val start = sched?.startMin ?: (((Clock.minuteOfDay(now) + 14) / 5) * 5).coerceAtMost(23 * 60 + 55)
        s.addTask(Task(now, title, start, mins, "", false, false))
        a.toast("Tarefa criada: " + title + " às " + Clock.hhmm(start))
        a.show("dia")
    }
}
