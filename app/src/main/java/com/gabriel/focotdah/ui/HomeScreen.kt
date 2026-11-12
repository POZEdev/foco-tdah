package com.gabriel.focotdah.ui

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.gabriel.focotdah.device.Device
import com.gabriel.focotdah.domain.Budget
import com.gabriel.focotdah.domain.DoneEntry
import com.gabriel.focotdah.domain.Planner
import com.gabriel.focotdah.domain.Postpone
import com.gabriel.focotdah.domain.Stats
import com.gabriel.focotdah.domain.Todo
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Tela principal: enxuta. O que fazer agora, o que vem depois, o mês em uma barra e o dock. */
class HomeScreen(host: Host) : Screen(host) {
    private val today = Today(store)

    override fun build(animate: Boolean): View {
        // Em pé a tela é fixa, como um menu: se não couber, some o que é secundário.
        // Deitado, a tela rola.
        val scroll = ScrollView(host.activity)
        scroll.isFillViewport = true
        scroll.isVerticalScrollBarEnabled = false
        scroll.overScrollMode = View.OVER_SCROLL_NEVER
        val col = ui.column()
        col.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(24))
        scroll.addView(col, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        val moreItems = ArrayList<List<View>>()
        var moreCard: View? = null
        var laterCard: View? = null

        val todos = store.todos()
        val queue = today.queue()

        // cabeçalho
        val head = ui.row()
        val left = ui.column()
        left.addView(ui.text(dateLabel(), 13f, ui.dim))
        left.addView(ui.text(greeting(), 26f, ui.ink, true), ui.lp(top = 2))
        head.addView(left, ui.lp(weight = 1f))
        val babyOn = today.baby()
        head.addView(ui.pill(if (babyOn) "Bebê: ligado" else "Bebê", accent = babyOn, small = true) { toggleBaby() }, ui.lpWrap())
        col.addView(head, ui.lp())

        col.addView(ui.pill(today.modeLine(), small = true) { Dialogs.mode(host) }, ui.lpWrap(top = 12))

        // agora
        col.addView(nowCard(todos, queue), ui.lp(top = 20))

        // depois
        val activeId = store.activeId
        val later = queue.filter { it.id != activeId }.let { if (activeId == null) it.drop(1) else it }.take(2)
        if (later.isNotEmpty()) {
            val next = ui.card()
            next.addView(ui.text("Depois", 13f, ui.dim))
            for (t in later) {
                next.addView(ui.text(t.title, 15f, ui.ink), ui.lp(top = 8))
                next.addView(ui.text(Stats.formatMinutes(t.minutes), 12f, ui.faint), ui.lp(top = 2))
            }
            col.addView(next, ui.lp(top = 12))
            laterCard = next
        }

        // mais tarde: guardado para depois do trabalho ou esperando outra tarefa
        val st = today.state()
        val evening = Planner.afterWork(todos, today.now(), st, today.ms(), today.work())
        val waiting = Planner.locked(todos, today.now(), st, today.ms(), today.work())
        val soon = evening.map { Pair(it, "depois do trabalho") } +
            waiting.filter { w -> evening.none { it.id == w.id } }.map { w ->
                Pair(w, "depois de: " + (todos.firstOrNull { it.id == w.afterId }?.title ?: "outra tarefa"))
            }
        if (soon.isNotEmpty()) {
            val more = ui.card(padDp = 16)
            more.addView(ui.text("Mais tarde", 13f, ui.dim))
            for (p in soon.take(3)) {
                val a = ui.text(p.first.title, 14f, ui.dim)
                val b = ui.text(p.second + " · " + Stats.formatMinutes(p.first.minutes), 11f, ui.faint)
                more.addView(a, ui.lp(top = 8))
                more.addView(b, ui.lp(top = 2))
                moreItems.add(listOf(a, b))
            }
            col.addView(more, ui.lp(top = 12))
            moreCard = more
        }

        // mês
        val month = monthCard(todos)
        col.addView(month, ui.lp(top = 12))

        col.addView(ui.spacer())

        // dock
        val dock = ui.row()
        dock.addView(ui.iconButton(ui.bulb()) { Dialogs.idea(host) }, ui.lp(weight = 1f, end = 8))
        val claudeIcon = Device.appIcon(host.activity, "com.anthropic.claude")
        if (claudeIcon != null) {
            val iv = android.widget.ImageView(host.activity)
            iv.setImageDrawable(claudeIcon)
            dock.addView(ui.iconButton(iv, bare = true) { Device.openClaude(host.activity, store.claudeLink) }, ui.lp(weight = 1.3f, end = 8))
        } else {
            dock.addView(ui.pill("Claude") { Device.openClaude(host.activity, store.claudeLink) }, ui.lp(weight = 1.3f, end = 8))
        }
        dock.addView(ui.pill("Apps") { host.open("wheel") }, ui.lp(weight = 1f, end = 8))
        dock.addView(ui.pill("Mais") { host.open("more") }, ui.lp(weight = 1f))
        col.addView(dock, ui.lp(top = 20))

        if (animate) ui.appear(col)

        if (!ui.landscape()) {
            // do menos importante para o mais importante
            val drops = ArrayList<View>()
            for (i in moreItems.indices.reversed()) if (i > 0) drops.addAll(moreItems[i])
            drops.add(month)
            moreCard?.let { drops.add(it) }
            laterCard?.let { drops.add(it) }
            scroll.post {
                val w = View.MeasureSpec.makeMeasureSpec(scroll.width, View.MeasureSpec.EXACTLY)
                val u = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                for (v in drops) {
                    col.measure(w, u)
                    if (col.measuredHeight <= scroll.height) break
                    v.visibility = View.GONE
                }
            }
        }
        return scroll
    }

    private fun greeting(): String {
        val h = today.now().hour
        return if (h < 12) "Bom dia, Gabriel" else if (h < 18) "Boa tarde, Gabriel" else "Boa noite, Gabriel"
    }

    private fun dateLabel(): String {
        val f = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale("pt", "BR"))
        return today.now().format(f)
    }

    private fun clock(ms: Long): String {
        val t = java.time.Instant.ofEpochMilli(ms).atZone(today.zone)
        val h = t.hour
        val m = t.minute
        return (if (h < 10) "0" + h else "" + h) + ":" + (if (m < 10) "0" + m else "" + m)
    }

    private fun nowCard(todos: List<Todo>, queue: List<Todo>): View {
        val card = ui.card(strong = true, padDp = 20)
        val activeId = store.activeId
        val active = if (activeId == null) null else todos.firstOrNull { it.id == activeId }

        if (active != null) {
            val until = store.activeUntil
            val running = until > today.ms()
            card.addView(ui.text(if (running) "Em andamento · até " + clock(until) else "O tempo acabou", 13f, ui.dim))
            card.addView(ui.text(active.title, 22f, ui.ink, true), ui.lp(top = 8))
            if (!running) {
                card.addView(ui.text("Sem culpa: termine, estenda ou remarque.", 14f, ui.faint), ui.lp(top = 8))
            }
            val r = ui.row()
            r.addView(ui.pill("Feito", accent = true) { finish(active) }, ui.lp(weight = 1f, end = 8))
            if (running) {
                r.addView(ui.pill("Parar") { store.clearActive(); host.reload() }, ui.lp(weight = 1f))
            } else {
                r.addView(ui.pill("+ 5 min") { extend(active) }, ui.lp(weight = 1f))
            }
            card.addView(r, ui.lp(top = 16))
            return card
        }

        if (queue.isEmpty()) {
            card.addView(ui.text("Agora", 13f, ui.dim))
            card.addView(ui.text("Nada pendente. Está tudo certo.", 22f, ui.ink, true), ui.lp(top = 8))
            card.addView(ui.text("Aproveite a Maria Flor.", 14f, ui.faint), ui.lp(top = 6))
            return card
        }

        val t = queue[0]
        card.addView(ui.text("Agora · " + Stats.formatMinutes(t.minutes), 13f, ui.dim))
        card.addView(ui.text(t.title, 22f, ui.ink, true), ui.lp(top = 8))
        card.addView(ui.text("Primeiro passo: " + t.firstStep, 15f, ui.accent), ui.lp(top = 10))
        val r = ui.row()
        r.addView(fit(ui.pill("Começar", accent = true) { start(t) }), ui.lp(weight = 1.25f, end = 8))
        r.addView(fit(ui.pill("Feito") { finish(t) }), ui.lp(weight = 1f, end = 8))
        r.addView(fit(ui.pill("Remarcar") { postpone(t) }), ui.lp(weight = 1.35f))
        card.addView(r, ui.lp(top = 16))
        return card
    }

    /** Mantém o texto do botão em uma linha, reduzindo a fonte se faltar espaço. */
    private fun fit(t: android.widget.TextView): android.widget.TextView {
        t.setPadding(ui.dp(8), ui.dp(13), ui.dp(8), ui.dp(13))
        t.maxLines = 1
        t.setAutoSizeTextTypeUniformWithConfiguration(11, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        return t
    }

    private fun monthCard(todos: List<Todo>): View {
        val ym = YearMonth.from(today.now())
        val log = store.log()
        val planned = Budget.totalPlanned(todos, ym)
        val done = Budget.totalDone(todos, log, ym, today.zone)
        val card = ui.card(padDp = 16)
        val frac = if (planned <= 0) 0f else done.toFloat() / planned.toFloat()
        card.addView(ui.text("Este mês · " + Stats.formatMinutes(done) + " de " + Stats.formatMinutes(planned), 13f, ui.dim))
        card.addView(ui.bar(frac), ui.lp(top = 10))
        card.setOnClickListener { host.open("week") }
        ui.press(card)
        return card
    }

    private fun toggleBaby() {
        if (today.baby()) {
            store.babyUntil = 0L
        } else {
            store.babyUntil = System.currentTimeMillis() + 2 * 60 * 60_000L
            host.toast("Bebê primeiro. Tudo liberado por 2 horas, sem culpa.")
        }
        host.reload()
    }

    private fun start(t: Todo) {
        store.activeId = t.id
        store.activeUntil = System.currentTimeMillis() + t.minutes * 60_000L
        Device.scheduleTimeUp(host.activity, t.title, t.minutes)
        host.toast(Stats.formatMinutes(t.minutes) + ". Eu aviso quando acabar.")
        host.reload()
    }

    private fun extend(t: Todo) {
        store.activeUntil = System.currentTimeMillis() + 5 * 60_000L
        Device.scheduleTimeUp(host.activity, t.title, 5)
        host.reload()
    }

    private fun finish(t: Todo) {
        store.addDone(DoneEntry(t.id, System.currentTimeMillis(), t.minutes))
        if (store.activeId == t.id) store.clearActive()
        host.toast("Feito. Bom trabalho.")
        host.reload()
    }

    private fun postpone(t: Todo) {
        val options = listOf("Mais tarde hoje", "Amanhã", "Daqui a 2 dias")
        ui.listDialog("Remarcar sem culpa", options) { i ->
            val p = if (i == 0) Postpone.LATER else if (i == 1) Postpone.TOMORROW else Postpone.OTHER_DAY
            store.setSkip(t.id, Planner.skipUntil(p, today.now(), today.zone))
            host.reload()
        }
    }
}
