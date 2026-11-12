package com.gabriel.focotdah.ui

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.gabriel.focotdah.domain.Kind
import com.gabriel.focotdah.domain.Todo
import java.time.DayOfWeek

/** Criar ou editar uma tarefa. id vazio = nova. */
class EditScreen(host: Host, private val id: String) : Screen(host) {
    private val all: List<Todo> = store.todos()
    private val original: Todo? = all.firstOrNull { it.id == id }

    private var title: String = original?.title ?: ""
    private var step: String = original?.firstStep ?: ""
    private var minutes: Int = original?.minutes ?: 15
    private var days: MutableSet<DayOfWeek> = (original?.days ?: DayOfWeek.values().toSet()).toMutableSet()
    private var repeat: Int = if (original?.once == true) 2 else if (original?.perWeek == true) 1 else 0
    private var offWork: Boolean = original?.offWork ?: false
    private var startH: Int = (original?.startMin ?: 0) / 60
    private var endH: Int = (original?.endMin ?: 1440) / 60
    private var afterId: String? = original?.afterId
    private var priority: Int = original?.priority ?: 5
    private var active: Boolean = original?.active ?: true

    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.dp(34), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Cancelar", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text(if (original == null) "  Nova tarefa" else "  Editar", 20f, ui.ink, true), ui.lp(weight = 1f))
        head.addView(ui.pill("Salvar", accent = true, small = true) { save() }, ui.lpWrap())
        root.addView(head, ui.lp())

        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        val form = ui.column()
        sv.addView(form, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val p = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        p.topMargin = ui.dp(12)
        root.addView(sv, p)

        // texto
        form.addView(label("O que fazer"), ui.lp(top = 4))
        form.addView(ui.input("Ex.: Ligar para os avós", title) { s -> title = s }, ui.lp(top = 6))
        form.addView(label("Primeiro passo (o menor gesto para começar)"), ui.lp(top = 16))
        form.addView(ui.input("Ex.: Pegar o telefone e ligar", step, true) { s -> step = s }, ui.lp(top = 6))

        // tempo e prioridade
        form.addView(stepper("Duração", { Stats_fmt(minutes) }, { minutes = clamp(minutes - 5, 5, 240) }, { minutes = clamp(minutes + 5, 5, 240) }), ui.lp(top = 18))
        form.addView(stepper("Prioridade (0 = primeiro)", { "" + priority }, { priority = clamp(priority - 1, 0, 9) }, { priority = clamp(priority + 1, 0, 9) }), ui.lp(top = 10))

        // repetição
        form.addView(label("Repetição"), ui.lp(top = 18))
        val names = listOf("Todo dia", "Toda semana", "Uma vez")
        val repChips = ArrayList<Chip>()
        val repRow = ui.row()
        for (i in names.indices) {
            val c = ui.chip(names[i], repeat == i) { tapped ->
                repeat = i
                for (x in repChips) x.selected = (x === tapped)
            }
            repChips.add(c)
            repRow.addView(c.view, ui.lp(weight = 1f, end = 6))
        }
        form.addView(repRow, ui.lp(top = 8))

        // dias
        form.addView(label("Dias em que pode aparecer"), ui.lp(top = 18))
        val dayNames = listOf("S", "T", "Q", "Q", "S", "S", "D")
        val dayRow = ui.row()
        for (i in 1..7) {
            val dow = DayOfWeek.of(i)
            val c = ui.chip(dayNames[i - 1], dow in days) { tapped ->
                tapped.selected = !tapped.selected
                if (tapped.selected) days.add(dow) else days.remove(dow)
            }
            dayRow.addView(c.view, ui.lp(weight = 1f, end = 4))
        }
        form.addView(dayRow, ui.lp(top = 8))

        // janela
        form.addView(stepper("Não antes das", { startH.toString() + "h" }, { startH = clamp(startH - 1, 0, 23) }, { startH = clamp(startH + 1, 0, 23) }), ui.lp(top = 18))
        form.addView(stepper("Some depois das", { endH.toString() + "h" }, { endH = clamp(endH - 1, 1, 24) }, { endH = clamp(endH + 1, 1, 24) }), ui.lp(top = 10))

        // trabalho, pausa
        val flags = ui.row()
        flags.addView(ui.chip("Só fora do trabalho", offWork) { c -> c.selected = !c.selected; offWork = c.selected }.view, ui.lp(weight = 1f, end = 6))
        flags.addView(ui.chip("Ativa", active) { c -> c.selected = !c.selected; active = c.selected }.view, ui.lp(weight = 1f))
        form.addView(flags, ui.lp(top = 18))

        // depende de outra
        val afterPill = ui.pill(afterLabel(), small = true) { pickAfter(form) }
        afterPill.tag = "after"
        form.addView(label("Só depois de outra tarefa"), ui.lp(top = 18))
        form.addView(afterPill, ui.lp(top = 8))

        if (original != null) {
            form.addView(ui.pill("Excluir tarefa", small = true) { confirmDelete() }, ui.lp(top = 24))
        }
        form.addView(ui.spacer().also { it.layoutParams = LinearLayout.LayoutParams(0, ui.dp(32)) })

        if (animate) ui.appear(form)
        return root
    }

    @Suppress("FunctionName")
    private fun Stats_fmt(m: Int): String = com.gabriel.focotdah.domain.Stats.formatMinutes(m)

    private fun clamp(v: Int, lo: Int, hi: Int): Int = if (v < lo) lo else if (v > hi) hi else v

    private fun label(s: String): TextView = ui.text(s, 13f, ui.dim)

    /** Linha com rótulo, botão menos, valor e botão mais. O valor se atualiza sozinho. */
    private fun stepper(name: String, value: () -> String, minus: () -> Unit, plus: () -> Unit): View {
        val r = ui.row()
        r.addView(ui.text(name, 15f, ui.ink), ui.lp(weight = 1f))
        val v = ui.text(value(), 16f, ui.accent, true)
        v.minWidth = ui.dp(64)
        v.gravity = android.view.Gravity.CENTER
        r.addView(ui.pill("−", small = true) { minus(); v.text = value() }, ui.lpWrap())
        r.addView(v, ui.lpWrap())
        r.addView(ui.pill("+", small = true) { plus(); v.text = value() }, ui.lpWrap())
        return r
    }

    private fun afterLabel(): String {
        val pre = afterId
        if (pre == null) return "Nenhuma"
        val t = all.firstOrNull { it.id == pre }
        return if (t == null) "Nenhuma" else t.title
    }

    private fun pickAfter(form: LinearLayout) {
        val others = all.filter { it.id != id }
        val options = ArrayList<String>()
        options.add("Nenhuma")
        for (o in others) options.add(o.title)
        ui.listDialog("Só depois de", options) { i ->
            afterId = if (i == 0) null else others[i - 1].id
            val pill = form.findViewWithTag<TextView>("after")
            if (pill != null) pill.text = afterLabel()
        }
    }

    private fun save() {
        val t = title.trim()
        if (t.isEmpty()) { host.toast("Dê um nome para a tarefa."); return }
        if (days.isEmpty()) { host.toast("Escolha pelo menos um dia."); return }
        if (startH >= endH) { host.toast("O horário inicial precisa ser antes do final."); return }
        val newId = if (id.isEmpty()) "t" + System.currentTimeMillis() else id
        val stepText = step.trim().ifEmpty { "Comece pelo menor passo possível" }
        val todo = Todo(
            id = newId,
            title = t,
            minutes = minutes,
            firstStep = stepText,
            kind = original?.kind ?: Kind.TASK,
            days = days.toSet(),
            startMin = startH * 60,
            endMin = endH * 60,
            perWeek = repeat == 1,
            once = repeat == 2,
            offWork = offWork,
            afterId = afterId,
            priority = priority,
            active = active
        )
        val list = ArrayList<Todo>()
        var replaced = false
        for (x in all) {
            if (x.id == newId) { list.add(todo); replaced = true } else list.add(x)
        }
        if (!replaced) list.add(todo)
        store.saveTodos(list)
        host.toast("Tarefa salva.")
        host.back()
    }

    private fun confirmDelete() {
        ui.confirmDialog("Excluir esta tarefa?", "Ela some da lista. O que você já fez continua no histórico.", "Excluir") {
            store.saveTodos(all.filter { it.id != id })
            host.back()
        }
    }
}
