package com.gabriel.focotdah.ui

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.gabriel.focotdah.data.AssistantPrefs
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.device.AppInfo
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.device.Links
import com.gabriel.focotdah.device.Quicks
import com.gabriel.focotdah.domain.Ask
import com.gabriel.focotdah.domain.Assistant
import com.gabriel.focotdah.domain.DoneEntry
import com.gabriel.focotdah.domain.Entry
import com.gabriel.focotdah.domain.FinishNamedAsk
import com.gabriel.focotdah.domain.PostponeAsk
import com.gabriel.focotdah.domain.DeleteTaskAsk
import com.gabriel.focotdah.domain.EditTaskAsk
import com.gabriel.focotdah.domain.UndoAsk
import com.gabriel.focotdah.domain.Kind
import com.gabriel.focotdah.domain.NewTaskAsk
import com.gabriel.focotdah.domain.Quick
import com.gabriel.focotdah.domain.Sched
import com.gabriel.focotdah.domain.TaskTalk
import com.gabriel.focotdah.domain.Todo
import com.gabriel.focotdah.domain.Phrases
import com.gabriel.focotdah.domain.Rules
import com.gabriel.focotdah.domain.Step
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

/**
 * Assistente de voz: um cartão embaixo da tela, no mesmo estilo de "Falar tudo de uma vez".
 * Só liga quando o botão do microfone no Hoje é tocado. Entende frases com regras (sem IA, sem internet, sem custo),
 * pergunta o que falta (objetivo, tempo), fala de volta e escuta de novo. Ideias usam ditado longo.
 */
class AssistantSheet private constructor(private val host: Host, private val typeFirst: Boolean) {
    companion object {
        /** [typeFirst] = abre já com o teclado, sem pedir o microfone. */
        fun show(host: Host, typeFirst: Boolean = false) {
            val m = host.activity as? MainActivity
            if (typeFirst || m == null) { AssistantSheet(host, true).open(); return }
            m.ensureMic { ok -> AssistantSheet(host, !ok).open() }
        }
    }

    private val act = host.activity
    private val ui = host.ui
    private val store = host.store
    private val handler = Handler(Looper.getMainLooper())
    private var dialog: Dialog? = null
    private var closed = false
    private var micOk = !typeFirst

    private lateinit var status: TextView
    private lateinit var title: TextView
    private lateinit var phrase: TextView
    private lateinit var hint: TextView
    private lateinit var stepsBox: LinearLayout
    private lateinit var wave: Wave
    private lateinit var input: android.widget.EditText
    private lateinit var shortcuts: LinearLayout

    private var recognizer: SpeechRecognizer? = null
    private var seed = (System.currentTimeMillis() / 1000L).toInt()

    // ---------- o que a conversa já sabe ----------
    private enum class Mode { FREE, PURPOSE, MINUTES, IDEA, CONFIRM_IDEA, TASK_TITLE, TASK_MIN, TASK_WHEN }
    private var mode = Mode.FREE
    private var kind = ""
    private var app: AppInfo? = null
    private var where = ""
    private var query = ""
    private var purpose = ""
    private var mins: Int? = null
    private var justOpen = false
    private var ideaBuf = StringBuilder()
    private var unknownText = ""
    private var pendingNotices = false
    private var pendingDelete: String? = null
    private var ntTitle = ""
    private var ntMin: Int? = null
    private var ntSched: Sched? = null

    private class Wave(c: Context, private val color: Int) : View(c) {
        var level = 0f
        var active = false
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(cv: Canvas) {
            p.color = color
            val n = 27
            val w = width.toFloat()
            val h = height.toFloat()
            val gap = w / n
            val t = System.currentTimeMillis() / 140.0
            for (i in 0 until n) {
                val base = if (active) 0.18f + 0.82f * level else 0.08f
                val v = (0.35f + 0.65f * abs(sin(t + i * 0.7)).toFloat()) * base
                val bh = (h * v).coerceAtLeast(h * 0.06f)
                p.strokeWidth = gap * 0.45f
                cv.drawLine(i * gap + gap / 2, h / 2 - bh / 2, i * gap + gap / 2, h / 2 + bh / 2, p)
            }
            level *= 0.9f
            if (active) postInvalidateOnAnimation()
        }
    }

    // ---------- abrir o cartão ----------
    fun open() {
        val d = Dialog(act)
        dialog = d
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val box = ui.column()
        box.setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(18))
        val bg = GradientDrawable()
        val r = ui.dp(28).toFloat()
        bg.cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
        bg.setColor(Color.parseColor("#F2141820"))
        bg.setStroke(ui.dp(1), 0x2EFFFFFF)
        box.background = bg

        val top = ui.row()
        top.gravity = Gravity.CENTER_VERTICAL
        status = ui.text("", 13f, ui.accent, true)
        top.addView(status, ui.lp(weight = 1f))
        top.addView(ui.iconButton(Icons(ui).view("close", ui.ink), size = 14, pad = 9) { close() }, ui.lpWrap())
        box.addView(top, ui.lp())

        title = ui.text("", 22f, ui.ink, true)
        box.addView(title, ui.lp(top = 10))

        wave = Wave(act, ui.accent)
        box.addView(wave, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(44)).also { it.topMargin = ui.dp(12) })

        phrase = ui.text("", 17f, ui.ink)
        box.addView(phrase, ui.lp(top = 10))

        stepsBox = ui.column()
        box.addView(stepsBox, ui.lp(top = 10))

        hint = ui.text("", 13f, ui.faint)
        box.addView(hint, ui.lp(top = 10))

        // atalhos: os mesmos comandos, num toque (mudam conforme o momento)
        shortcuts = ui.column()
        box.addView(shortcuts, ui.lp(top = 12))
        buildShortcuts()

        val bottom = ui.row()
        bottom.gravity = Gravity.CENTER_VERTICAL
        input = ui.input("Ou digite aqui", "")
        input.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        input.setSingleLine(true)
        input.setOnEditorActionListener { _, _, _ -> sendTyped(); true }
        bottom.addView(input, ui.lp(weight = 1f, end = 8))
        bottom.addView(ui.pill("➤", small = true) { sendTyped() }, ui.lpWrap())
        box.addView(bottom, ui.lp(top = 14))

        val tools = ui.row()
        tools.addView(ui.pill("🎙 Falar", accent = true, small = true) { listen() }, ui.lp(weight = 1f))
        box.addView(tools, ui.lp(top = 10))

        d.setContentView(box)
        d.setOnDismissListener { release() }
        val w = d.window
        if (w != null) {
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            w.setGravity(Gravity.BOTTOM)
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            w.attributes = w.attributes.also { it.dimAmount = 0.6f }
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        d.show()
        refresh()
        greet()
    }

    private fun greet() {
        if (closed) return
        if (!micOk) {
            title.text = "Pode digitar."
            hint.text = "Sem o microfone liberado, escreva aqui embaixo."
            status.text = "● Texto"
            input.requestFocus()
            return
        }
        say(Phrases.say("hello", seed), true)
    }

    // ---------- falar e ouvir ----------
    private fun say(msg: String, thenListen: Boolean) {
        if (closed) return
        title.text = msg
        refresh()
        if (thenListen) handler.postDelayed({ listen() }, 250)
        else status.text = "● Pronto"
    }

    private fun listen() {
        if (closed) return
        if (!micOk) { input.requestFocus(); return }
        if (!SpeechRecognizer.isRecognitionAvailable(act)) {
            status.text = "● Voz indisponível"
            hint.text = "Este aparelho não oferece reconhecimento de voz. Digite abaixo."
            return
        }
        try {
            val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(act).also {
                it.setRecognitionListener(listener)
                recognizer = it
            }
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, act.packageName)
            val silence = if (mode == Mode.IDEA) 5000L else 1800L
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, silence)
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, silence)
            status.text = "● Ouvindo"
            wave.active = true
            wave.postInvalidateOnAnimation()
            r.startListening(i)
        } catch (e: Exception) {
            status.text = "● Erro na voz"
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) { wave.level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() { wave.active = false }
        override fun onEvent(eventType: Int, params: Bundle?) {}
        override fun onPartialResults(partialResults: Bundle?) {
            val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!t.isNullOrBlank()) phrase.text = "“" + t + "”"
        }
        override fun onResults(results: Bundle?) {
            wave.active = false
            val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (t.isNullOrBlank()) nothing() else handle(t.trim())
        }
        override fun onError(error: Int) {
            wave.active = false
            if (closed) return
            if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) { nothing(); return }
            if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                try { recognizer?.destroy() } catch (e: Exception) { }
                recognizer = null
                handler.postDelayed({ listen() }, 500)
                return
            }
            status.text = "● Erro de voz (" + error + ")"
            hint.text = "Toque em Falar para tentar de novo, ou digite."
        }
    }

    /** Silêncio. No ditado de ideia, quem já falou algo é guardado. */
    private fun nothing() {
        if (mode == Mode.IDEA && ideaBuf.isNotBlank()) { saveIdeaBuffer(); return }
        status.text = "● Parado"
        title.text = Phrases.say("nothing", seed)
        hint.text = "Toque em Falar ou digite."
    }

    private fun sendTyped() {
        val t = input.text.toString().trim()
        if (t.isEmpty()) return
        input.setText("")
        handle(t)
    }

    // ---------- entender e agir ----------
    private fun handle(text: String) {
        if (closed) return
        phrase.text = "“" + text + "”"
        if (mode == Mode.IDEA) { dictate(text); return }
        if (mode == Mode.FREE && quickCommand(text)) return
        val apps = Device.listApps(act)
        val ask = Assistant.parse(
            text, apps.map { Pair(it.pkg, it.label) },
            store.todos().map { Pair(it.id, it.title) },
            store.quicks().map { it.label }
        )

        when (mode) {
            Mode.CONFIRM_IDEA -> {
                if (ask is Ask.Yes) { store.addIdea(unknownText, System.currentTimeMillis()); mode = Mode.FREE; finish(Phrases.say("idea_saved", seed)); return }
                mode = Mode.FREE
                if (ask is Ask.No || ask is Ask.Cancel) { finish(Phrases.say("cancelled", seed)); return }
            }
            Mode.PURPOSE -> {
                if (ask is Ask.Cancel || ask is Ask.No) { finish(Phrases.say("cancelled", seed)); return }
                if (ask is Ask.Repeat) { continueOpen(); return }
                if (ask is Ask.Minutes) { mins = ask.value; continueOpen(); return }
                purpose = text.trim()
                val wh = app?.let { Assistant.whereOf(it.pkg) }
                if (wh == "youtube" || wh == "ml") {
                    kind = "search"
                    where = wh
                    query = TaskTalk.cleanSearch(text)
                    purpose = query
                }
                continueOpen()
                return
            }
            Mode.TASK_TITLE -> {
                if (ask is Ask.Cancel || ask is Ask.No) { mode = Mode.FREE; finish(Phrases.say("cancelled", seed)); return }
                val p = TaskTalk.create(("criar tarefa " + text).split(" "), java.time.LocalDate.now().dayOfWeek) as? NewTaskAsk
                ntTitle = if (p != null && p.title.isNotBlank()) p.title else text.trim()
                if (p?.minutes != null) ntMin = p.minutes
                if (p?.sched != null) ntSched = p.sched
                askTask()
                return
            }
            Mode.TASK_MIN -> {
                if (ask is Ask.Cancel || ask is Ask.No) { mode = Mode.FREE; finish(Phrases.say("cancelled", seed)); return }
                ntMin = if (ask is Ask.Default) 15 else TaskTalk.parseMinutes(text)
                askTask()
                return
            }
            Mode.TASK_WHEN -> {
                if (ask is Ask.Cancel || ask is Ask.No) { mode = Mode.FREE; finish(Phrases.say("cancelled", seed)); return }
                val today = java.time.LocalDate.now().dayOfWeek
                ntSched = if (ask is Ask.Default) TaskTalk.parseWhen("hoje", today) else TaskTalk.parseWhen(text, today)
                askTask()
                return
            }
            Mode.MINUTES -> {
                if (ask is Ask.Cancel || ask is Ask.No) { finish(Phrases.say("cancelled", seed)); return }
                if (ask is Ask.Minutes) { mins = ask.value; continueOpen(); return }
                if (ask is Ask.Default) { mins = defaultMinutes(); continueOpen(); return }
                continueOpen()
                return
            }
            else -> {}
        }

        when (ask) {
            is Ask.OpenApp -> {
                kind = "open"; app = apps.firstOrNull { it.pkg == ask.pkg }; purpose = ask.purpose; mins = ask.minutes; justOpen = ask.justOpen
                continueOpen()
            }
            is Ask.Search -> startSearch(ask, apps)
            is Ask.Idea -> { store.addIdea(ask.text, System.currentTimeMillis()); finish(Phrases.say("idea_saved", seed)) }
            Ask.IdeaMode -> { mode = Mode.IDEA; ideaBuf = StringBuilder(); hint.text = "Fale a ideia. Diga “pronto” no fim."; say(Phrases.say("idea_mode", seed), true) }
            is Ask.Go -> go(ask.screen)
            is Ask.StartTask -> startTask(ask.id)
            Ask.FinishTask -> finishTask(null)
            is FinishNamedAsk -> finishTask(ask.id)
            Ask.StopTask -> stopTask()
            is NewTaskAsk -> { ntTitle = ask.title; ntMin = ask.minutes; ntSched = ask.sched; kind = ""; app = null; askTask() }
            is PostponeAsk -> postponeTask(ask)
            is DeleteTaskAsk -> {
                val td = store.todos().firstOrNull { it.id == ask.id }
                if (td == null) say("Não achei essa tarefa.", true)
                else { pendingDelete = td.id; say("Apagar a tarefa " + td.title + "? Diga sim para confirmar.", true) }
            }
            is EditTaskAsk -> editTask(ask)
            is UndoAsk -> undoDone(ask.id)
            Ask.BabyOn -> { store.babyUntil = System.currentTimeMillis() + 2 * 60 * 60_000L; host.reload(); finish(Phrases.say("baby_on", seed)) }
            Ask.BabyOff -> { store.babyUntil = 0L; host.reload(); finish(Phrases.say("baby_off", seed)) }
            Ask.Next -> {
                val n = Today(store).queue().firstOrNull()
                say(if (n == null) "Nada na fila agora." else "Agora: " + n.title + ". " + n.firstStep, false)
            }
            Ask.Clock -> {
                val n = java.time.LocalTime.now()
                say("São " + n.hour + (if (n.minute == 0) " em ponto." else " e " + n.minute + "."), false)
            }
            Ask.NoticeCount -> {
                val n = store.held().size
                if (n == 0) {
                    say(Phrases.say("notices_none", seed), false)
                } else {
                    pendingNotices = true
                    say(Phrases.say("notices_some", seed, n.toString()) + " Quer ver?", true)
                }
            }
            is Ask.QuickOpen -> {
                val q = store.quicks().firstOrNull { it.label == ask.label }
                if (q != null) { Quicks.open(act, store, q); finish("Abrindo " + q.label + ".") } else finish(Phrases.say("unknown", seed))
            }
            is Ask.Chat -> chat(ask.kind)
            Ask.Yes -> if (pendingNotices) { pendingNotices = false; go("notices") } else if (pendingDelete != null) confirmDelete() else say("Sim, o quê? Me diga o que fazer.", true)
            Ask.No, Ask.Cancel -> { pendingDelete = null; finish(Phrases.say("cancelled", seed)) }
            Ask.Repeat -> say(title.text.toString(), true)
            Ask.Default, is Ask.Minutes -> say("Não tenho nada esperando o tempo. Me diga um app.", true)
            is Ask.Unknown -> {
                unknownText = ask.text
                mode = Mode.CONFIRM_IDEA
                say(Phrases.say("unknown", seed), true)
            }
        }
    }

    // ---------- atalhos e comandos rápidos ----------
    private fun buildShortcuts() {
        shortcuts.removeAllViews()
        val items = ArrayList<Pair<String, () -> Unit>>()
        fun add(label: String, f: () -> Unit) { items.add(Pair(label, f)) }
        if (store.activeId != null) {
            add("✔ Concluí") { finishTask(null) }
            add("＋5 min") { extend(5) }
            add("Parar") { stopTask() }
        } else {
            val next = Today(store).queue().firstOrNull()
            if (next != null) add("▶ Começar a próxima") { startTask(next.id) }
        }
        add("＋ Nova tarefa") { close(); host.open("edit:") }
        add("Todas as tarefas") { close(); host.open("tasks") }
        add("Anotar ideia") {
            mode = Mode.IDEA
            ideaBuf = StringBuilder()
            hint.text = "Fale a ideia. Diga “pronto” no fim."
            say(Phrases.say("idea_mode", seed), true)
        }
        add(if (Today(store).baby()) "Bebê: desligar" else "Bebê: ligar") {
            val turnOn = !Today(store).baby()
            store.babyUntil = if (turnOn) System.currentTimeMillis() + 2 * 60 * 60_000L else 0L
            host.reload()
            finish(if (turnOn) Phrases.say("baby_on", seed) else Phrases.say("baby_off", seed))
        }
        var i = 0
        while (i < items.size) {
            val r = ui.row()
            for (k in i until minOf(i + 2, items.size)) {
                val item = items[k]
                r.addView(ui.pill(item.first, small = true) { item.second() }, ui.lp(weight = 1f, end = if (k == i && i + 1 < items.size) 8 else 0))
            }
            shortcuts.addView(r, ui.lp(top = if (i == 0) 0 else 8))
            i += 2
        }
    }

    /** Frases curtas que não precisam de conversa: mais tempo, o que tenho hoje, editar ou apagar tarefa. */
    private fun quickCommand(text: String): Boolean {
        val t = text.lowercase(Locale("pt", "BR"))
        val more = Regex("(?:mais|\\+)\\s*(\\d{1,3})\\s*(?:min|minutos)").find(t)
        if (more != null || t.contains("mais cinco minutos") || t.contains("mais dez minutos")) {
            val n = more?.groupValues?.get(1)?.toIntOrNull() ?: (if (t.contains("dez")) 10 else 5)
            extend(n)
            return true
        }
        if (t.contains("todas as tarefas") || t.contains("ver tarefas") || t.contains("minhas tarefas")) { go("tasks"); return true }
        if (Regex("(?:editar|apagar|excluir|remover|mudar|adiar) (?:a |uma |essa )?tarefa").containsMatchIn(t)) {
            say("Abrindo as tarefas. Lá você edita, apaga e remarca.", false)
            handler.postDelayed({ close(); host.open("tasks") }, 1400)
            return true
        }
        if (Regex("o que (?:eu )?(?:tenho|falta|vem)").containsMatchIn(t)) { listToday(); return true }
        return false
    }

    private fun extend(n: Int) {
        val id = store.activeId
        if (id == null) { say("Não tem tarefa em andamento para estender.", false); return }
        val t = store.todos().firstOrNull { it.id == id }
        store.activeUntil = store.activeUntil + n * 60_000L
        if (store.commFreeUntil > 0L) store.commFreeUntil = store.activeUntil
        val left = ((store.activeUntil - System.currentTimeMillis()) / 60_000L).toInt().coerceAtLeast(1)
        val name = t?.title ?: "Tarefa"
        Device.cancelTimeUp(act, name)
        Device.scheduleTimeUp(act, name, left)
        host.reload()
        finish("Mais " + n + " minutos. Faltam " + left + ".")
    }

    private fun listToday() {
        val q = Today(store).queue()
        if (q.isEmpty()) { say("Nada na fila agora.", false); return }
        val names = q.take(3).joinToString(", ") { it.title }
        say("Na fila: " + names + (if (q.size > 3) " e mais " + (q.size - 3) + "." else "."), false)
    }

    private fun chat(k: String) {
        val more = k in setOf("hello", "how", "struggle", "good", "praise")
        if (k == "bye") { finish(Phrases.say("bye", seed)); return }
        say(Phrases.say(k, seed), more)
    }

    private fun go(screen: String) {
        navigate(screen)
        finish("Abrindo " + Assistant.screenName(screen) + ".")
    }

    private fun navigate(screen: String) {
        val m = act as? MainActivity ?: return
        m.navigate(screen)
    }

    // ---------- ditado de ideia (sem o limite do Google) ----------
    private fun dictate(text: String) {
        val done = Regex("(?i)[\\s,.]*(pronto|terminei|fim|salvar|guardar)[\\s.!]*$")
        val finished = done.containsMatchIn(text)
        val clean = text.replace(done, "").trim()
        if (clean.isNotEmpty()) {
            if (ideaBuf.isNotEmpty()) ideaBuf.append(' ')
            ideaBuf.append(clean)
        }
        phrase.text = "“" + ideaBuf + "”"
        if (finished) saveIdeaBuffer() else { status.text = "● Ouvindo"; listen() }
    }

    private fun saveIdeaBuffer() {
        val t = ideaBuf.toString().trim()
        mode = Mode.FREE
        if (t.isEmpty()) { finish(Phrases.say("cancelled", seed)); return }
        store.addIdea(t, System.currentTimeMillis())
        finish(Phrases.say("idea_saved", seed))
    }

    // ---------- abrir app ----------
    private fun defaultMinutes(): Int {
        val a = app ?: return 10
        val g = Groups(store).of(a.pkg).base
        val lim = store.limit(a.pkg)
        return if (lim != null && lim > 0) Assistant.minutes(lim) else if (Rules.needsPurpose(g, false)) 10 else 5
    }

    private fun needsPurpose(a: AppInfo): Boolean {
        val g = Groups(store).of(a.pkg).base
        val lim = store.limit(a.pkg)
        return Rules.gate(a.pkg, Rules.entryFor(g, store.purposeAll, lim), lim, store.commLiberated(), Rules.isWorkTime(java.time.LocalDateTime.now(), store.workStartHour, store.workEndHour)) == Entry.PURPOSE &&
            store.recentGoal(a.pkg) == null
    }

    private fun refresh() {
        stepsBox.removeAllViews()
        val a = app
        if ((kind == "open" || kind == "search") && a != null) {
            fun step(n: Int, label: String, value: String?) {
                val r = ui.row()
                r.gravity = Gravity.CENTER_VERTICAL
                r.addView(ui.text(if (value != null) "✓" else n.toString(), 13f, if (value != null) ui.ok else ui.faint, true), LinearLayout.LayoutParams(ui.dp(22), ViewGroup.LayoutParams.WRAP_CONTENT))
                r.addView(ui.text(label, 14f, ui.dim), LinearLayout.LayoutParams(ui.dp(76), ViewGroup.LayoutParams.WRAP_CONTENT))
                r.addView(ui.text(value ?: "…", 14f, if (value != null) ui.ink else ui.faint, value != null), ui.lp(weight = 1f))
                stepsBox.addView(r, ui.lp(top = 4))
            }
            step(1, "App", a.label)
            step(2, "Objetivo", (if (kind == "search") query else purpose).ifBlank { null })
            step(3, "Tempo", mins?.let { it.toString() + " min" })
        }
        if (mode == Mode.FREE && hint.text.isBlank()) hint.text = "Diga: “YouTube, culto de hoje, 10 minutos” · “criar tarefa” · “começar inglês” · “terminei”"
    }

    private fun continueOpen() {
        val a = app
        if (a == null) { finish(Phrases.say("unknown", seed)); return }
        refresh()
        if (!needsPurpose(a)) { if (kind == "search") runSearch() else handOff(a, ""); return }
        when (Assistant.nextStep(true, purpose, mins, justOpen)) {
            Step.PURPOSE -> { mode = Mode.PURPOSE; say(Phrases.say("ask_purpose", seed, a.label), true) }
            Step.MINUTES -> { mode = Mode.MINUTES; say(Phrases.say("ask_minutes", seed), true) }
            Step.DONE -> handOff(a, purpose)
        }
    }

    private fun startSearch(s: Ask.Search, apps: List<AppInfo>) {
        kind = "search"; where = s.where; query = s.query; mins = s.minutes; purpose = s.query; justOpen = false
        app = apps.firstOrNull { Assistant.whereOf(it.pkg) == s.where }
        refresh()
        val a = app
        if (a != null && needsPurpose(a)) {
            if (mins == null) { mode = Mode.MINUTES; say(Phrases.say("ask_minutes", seed), true) } else handOff(a, s.query)
            return
        }
        runSearch()
    }

    /** Fecha o cartão e passa para a pergunta de sempre do app, já preenchida e com o tempo escolhido. */
    private fun handOff(a: AppInfo, goal: String) {
        val g = Groups(store).of(a.pkg).base
        val lim = store.limit(a.pkg)
        val t = Today(store)
        val hidden = Rules.isHidden(g, t.mode(), t.work())
        val prefill = if (goal.isBlank() && justOpen) "Só abrir" else goal
        val m = mins
        val noSearch = kind != "search" || justOpen
        sayThen(Phrases.say(if (kind == "search") "searching" else "opening", seed, if (kind == "search") query else a.label)) {
            close()
            if (!needsPurpose(a)) AppOpener.open(host, a, g)
            else Dialogs.purpose(host, a, g, hidden, lim, prefill = prefill, auto = prefill.isNotBlank(), noSearch = noSearch, autoMin = m)
        }
    }

    private fun runSearch() {
        sayThen(Phrases.say("searching", seed, query)) {
            close()
            try {
                when (where) {
                    "youtube" -> Links.youtubeSearch(act, query)
                    "ml" -> Links.mlSearch(act, query)
                    "google" -> act.startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", query).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "maps" -> act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "waze" -> act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("waze://?q=" + Uri.encode(query) + "&navigate=yes")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "spotify" -> act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:" + Uri.encode(query))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "play" -> act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(query))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            } catch (e: Exception) {
                host.toast("Não consegui abrir a pesquisa.")
            }
        }
    }

    // ---------- tarefas por voz ----------
    private fun askTask() {
        val m = ntMin
        val sc = ntSched
        when {
            ntTitle.isBlank() -> { mode = Mode.TASK_TITLE; say("Qual é a tarefa?", true) }
            m == null -> { mode = Mode.TASK_MIN; say("Quanto tempo? Pode falar 15 minutos, meia hora...", true) }
            sc == null -> { mode = Mode.TASK_WHEN; say("Quando? Hoje, amanhã, todo dia ou toda segunda?", true) }
            else -> saveTask(ntTitle, m, sc)
        }
    }

    private fun saveTask(title: String, minutes: Int, s: Sched) {
        val name = title.trim().replaceFirstChar { it.uppercase() }
        val t = Todo(
            id = "t" + System.currentTimeMillis(), title = name, minutes = minutes,
            firstStep = "Comece pelo menor passo possível", days = s.days, startMin = s.startMin, once = s.once
        )
        store.saveTodos(store.todos() + t)
        mode = Mode.FREE
        ntTitle = ""; ntMin = null; ntSched = null
        host.reload()
        finish("Tarefa criada: " + name + ", " + minutes + " minutos, " + s.label + ".")
    }

    private fun frees(t: Todo): Boolean = t.kind == Kind.CONTACT || t.id == "mensagens"

    private fun startTask(id: String) {
        val t = store.todos().firstOrNull { it.id == id }
        if (t == null) { say(Phrases.say("unknown", seed), true); return }
        store.activeId = t.id
        store.activeUntil = System.currentTimeMillis() + t.minutes * 60_000L
        store.commFreeUntil = if (frees(t)) store.activeUntil else 0L
        Device.scheduleTimeUp(act, t.title, t.minutes)
        host.reload()
        if (t.title.contains("Duolingo", ignoreCase = true) && Device.appIcon(act, "com.duolingo") != null) {
            sayThen("Começando " + t.title + ".") { close(); Quicks.open(act, store, Quick("app", "com.duolingo", "", "Duolingo")) }
            return
        }
        finish("Começando " + t.title + " por " + t.minutes + " minutos." + (if (frees(t)) " WhatsApp liberado." else ""))
    }

    private fun finishTask(id: String?) {
        val todos = store.todos()
        val t = (if (id != null) todos.firstOrNull { it.id == id } else null) ?: todos.firstOrNull { it.id == store.activeId }
        if (t == null) { say("Não tem tarefa em andamento. Diga qual você terminou.", true); return }
        store.addDone(DoneEntry(t.id, System.currentTimeMillis(), t.minutes, t.title))
        if (store.activeId == t.id) { store.clearActive(); store.commFreeUntil = 0L }
        if (t.once) store.saveTodos(store.todos().filter { it.id != t.id })
        host.reload()
        finish("Feito: " + t.title + ". Bom trabalho!")
    }

    private fun postponeTask(ask: PostponeAsk) {
        val todos = store.todos()
        val today = Today(store)
        val t = (if (ask.id != null) todos.firstOrNull { it.id == ask.id } else null)
            ?: todos.firstOrNull { it.id == store.activeId }
            ?: today.queue().firstOrNull()
        if (t == null) { say("Qual tarefa você quer adiar?", true); return }
        store.setSkip(t.id, com.gabriel.focotdah.domain.Planner.skipUntil(ask.p, today.now(), today.zone))
        store.addSkipLog(t.id, t.title, System.currentTimeMillis())
        if (store.activeId == t.id) { store.clearActive(); store.commFreeUntil = 0L }
        host.reload()
        val whenText = when (ask.p) {
            com.gabriel.focotdah.domain.Postpone.LATER -> " para mais tarde."
            com.gabriel.focotdah.domain.Postpone.TOMORROW -> " para amanhã."
            com.gabriel.focotdah.domain.Postpone.OTHER_DAY -> " para daqui a 2 dias."
        }
        finish("Adiei " + t.title + whenText)
    }

    private fun confirmDelete() {
        val id = pendingDelete
        pendingDelete = null
        val t = store.todos().firstOrNull { it.id == id }
        if (t == null) { say("Não achei essa tarefa.", true); return }
        store.saveTodos(store.todos().filter { it.id != t.id })
        if (store.activeId == t.id) { store.clearActive(); store.commFreeUntil = 0L }
        host.reload()
        finish("Apaguei " + t.title + ".")
    }

    private fun editTask(ask: EditTaskAsk) {
        val todos = store.todos()
        val t = todos.firstOrNull { it.id == ask.id }
        if (t == null) { say("Não achei essa tarefa.", true); return }
        var nt = t
        val mins = ask.minutes
        val start = ask.startMin
        if (mins != null) nt = nt.copy(minutes = mins)
        if (start != null) {
            val len = (t.endMin - t.startMin).coerceAtLeast(30)
            nt = nt.copy(startMin = start, endMin = (start + len).coerceAtMost(24 * 60))
        }
        store.saveTodos(todos.map { if (it.id == t.id) nt else it })
        host.reload()
        val parts = ArrayList<String>()
        if (mins != null) parts.add(mins.toString() + " min")
        if (start != null) parts.add("às " + (start / 60) + "h" + (if (start % 60 == 0) "" else (start % 60).toString().padStart(2, '0')))
        finish(t.title + ": " + parts.joinToString(" e ") + ".")
    }

    private fun undoDone(id: String?) {
        val log = store.log()
        val e = (if (id != null) log.lastOrNull { it.id == id } else log.lastOrNull())
        if (e == null) { say("Não tem nada para desfazer.", true); return }
        store.removeDone(e)
        if (store.todos().none { it.id == e.id }) {
            store.saveTodos(store.todos() + Todo(e.id, e.title.ifBlank { "Tarefa" }, e.minutes.coerceAtLeast(5), "Começar", once = true))
        }
        host.reload()
        finish("Desfiz: " + e.title.ifBlank { "a tarefa" } + " volta para a fila.")
    }

    private fun stopTask() {
        if (store.activeId == null) { say(Phrases.say("no_task", seed), false); return }
        store.clearActive()
        store.commFreeUntil = 0L
        host.reload()
        finish("Parei a tarefa.")
    }

    // ---------- fechar ----------
    /** Mostra [msg] em texto e, em instantes, faz [action]. */
    private fun sayThen(msg: String, action: () -> Unit) {
        say(msg, false)
        handler.postDelayed({ action() }, 1100)
    }

    private fun finish(msg: String) = sayThen(msg) { close() }

    private fun close() {
        if (closed) return
        try { dialog?.dismiss() } catch (e: Exception) { }
    }

    private fun release() {
        closed = true
        handler.removeCallbacksAndMessages(null)
        try { recognizer?.cancel(); recognizer?.destroy() } catch (e: Exception) { }
        recognizer = null
    }
}
