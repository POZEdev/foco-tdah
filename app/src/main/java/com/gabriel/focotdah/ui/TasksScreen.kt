package com.gabriel.focotdah.ui

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.gabriel.focotdah.domain.Stats
import com.gabriel.focotdah.domain.Todo
import java.time.DayOfWeek

/** Lista de tarefas: toque para editar. As pausadas ficam mais apagadas. */
class TasksScreen(host: Host) : Screen(host) {

    override fun build(animate: Boolean): View {
        val root = ui.column()
        root.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(16))

        val head = ui.row()
        head.addView(ui.pill("‹ Voltar", small = true) { host.back() }, ui.lpWrap())
        head.addView(ui.text("  Tarefas", 22f, ui.ink, true), ui.lp(weight = 1f))
        head.addView(ui.pill("+ Nova", accent = true, small = true) { host.open("edit:") }, ui.lpWrap())
        root.addView(head, ui.lp())

        val sv = ScrollView(host.activity)
        sv.isVerticalScrollBarEnabled = false
        val list = ui.column()
        sv.addView(list, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val p = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        p.topMargin = ui.dp(12)
        root.addView(sv, p)

        // tarefas de uma vez só que já foram feitas saem da lista sozinhas (o histórico continua)
        val doneIds = store.log().map { it.id }.toSet()
        val all = store.todos()
        if (all.any { it.once && it.id in doneIds }) store.saveTodos(all.filter { !(it.once && it.id in doneIds) })
        val todos = store.todos().sortedWith(compareBy<Todo>({ !it.active }, { it.priority }))
        for (t in todos) {
            list.addView(row(t, todos), ui.lp(top = 10))
        }
        list.addView(ui.text("Toque numa tarefa para editar. Prioridade 0 aparece primeiro.", 12f, ui.faint), ui.lp(top = 14, bottom = 20))

        if (animate) ui.appear(list)
        return root
    }

    private fun row(t: Todo, all: List<Todo>): View {
        val c = ui.card(padDp = 16)
        val titleColor = if (t.active) ui.ink else ui.faint
        c.addView(ui.text(t.title, 16f, titleColor, true))
        c.addView(ui.text(summary(t, all), 12f, ui.faint), ui.lp(top = 4))
        ui.press(c)
        c.setOnClickListener { host.open("edit:" + t.id) }
        return c
    }

    private fun summary(t: Todo, all: List<Todo>): String {
        val parts = ArrayList<String>()
        parts.add(Stats.formatMinutes(t.minutes))
        parts.add(
            if (t.once) "uma vez"
            else if (t.perWeek) "toda semana"
            else "todo dia"
        )
        if (t.days.size < 7) parts.add(daysLabel(t.days))
        if (t.offWork) parts.add("fora do trabalho")
        val pre = t.afterId
        if (pre != null) {
            val other = all.firstOrNull { it.id == pre }
            if (other != null) parts.add("depois de " + other.title)
        }
        if (!t.active) parts.add("pausada")
        return parts.joinToString(" · ")
    }

    private fun daysLabel(days: Set<DayOfWeek>): String {
        val names = listOf("seg", "ter", "qua", "qui", "sex", "sáb", "dom")
        val out = ArrayList<String>()
        for (i in 1..7) if (DayOfWeek.of(i) in days) out.add(names[i - 1])
        return out.joinToString(" ")
    }
}
