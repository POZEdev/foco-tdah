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
        col.setPadding(ui.dp(20), ui.top(), ui.dp(20), ui.dp(8))
        scroll.addView(col, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        val moreItems = ArrayList<List<View>>()
        var moreCard: View? = null
        var laterCard: View? = null

        val todos = store.todos()
        val queue = today.queue()

        // cabeçalho: a data e o tempo numa etiqueta; a saudação e o botão do bebê
        val topRow = ui.row()
        topRow.gravity = android.view.Gravity.CENTER_VERTICAL
        topRow.addView(ui.text(dateLabel(), 13f, ui.dim), ui.lp(weight = 1f, end = 8))
        val wchip = ui.text("", 13f, ui.ink)
        val wbg = android.graphics.drawable.GradientDrawable()
        wbg.cornerRadius = ui.dp(14).toFloat()
        wbg.setColor(0x1FFFFFFF)
        wbg.setStroke(ui.dp(1), 0x2EFFFFFF)
        wchip.background = wbg
        wchip.setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(5))
        wchip.maxLines = 1
        topRow.addView(wchip, ui.lpWrap())
        col.addView(topRow, ui.lp())
        fun fillWeather(f: com.gabriel.focotdah.domain.Forecast?) {
            wchip.text = if (f == null) "Tempo · toque" else
                com.gabriel.focotdah.domain.Weather.icon(f.code) + " " + f.temp + "° · " +
                    com.gabriel.focotdah.domain.Weather.summary(f, today.now().hour).substringBefore(" · ").substringBefore(" (")
        }
        fillWeather(com.gabriel.focotdah.device.WeatherFetch.cached(store))
        com.gabriel.focotdah.device.WeatherFetch.refresh(store) { fillWeather(it) }
        ui.press(wchip)
        wchip.setOnClickListener {
            host.toast("Atualizando o tempo…")
            com.gabriel.focotdah.device.WeatherFetch.refresh(store, true) { fillWeather(it) }
        }

        val head = ui.row()
        head.gravity = android.view.Gravity.CENTER_VERTICAL
        head.addView(ui.text(greeting(), 26f, ui.ink, true), ui.lp(weight = 1f, end = 8))
        val icons = Icons(ui)
        val babyOn = today.baby()
        // favoritos: uma estrela abre um balão com os atalhos; tocou, abriu, o balão fecha
        val quicks = store.quicks()
        if (quicks.isNotEmpty()) {
            val fav = ui.iconButton(icons.view("star", ui.ink), size = 22, pad = 10) { }
            fav.setOnClickListener { showFavorites(fav, quicks) }
            head.addView(fav, ui.lpWrap().also { it.marginEnd = ui.dp(8) })
        }
        head.addView(ui.iconButton(icons.view("baby", if (babyOn) ui.dark else ui.ink), accent = babyOn, size = 22, pad = 10) { toggleBaby() }, ui.lpWrap())
        col.addView(head, ui.lp(top = 4))

        // rotina: coração = bom-dia para a família (uma conversa de cada vez); gota = água do dia
        val tools = ui.row()
        tools.gravity = android.view.Gravity.CENTER_VERTICAL
        tools.addView(ui.iconButton(icons.view("heart", ui.ink), size = 20, pad = 9) { FamilyFlow.onTap(host) }, ui.lpWrap().also { it.marginEnd = ui.dp(8) })
        tools.addView(ui.iconButton(icons.view("drop", ui.ink), size = 20, pad = 9) { WaterUi.show(host) }, ui.lpWrap().also { it.marginEnd = ui.dp(8) })
        tools.addView(ui.iconButton(icons.view("book", ui.ink), size = 20, pad = 9) { StudyUi.open(host) }, ui.lpWrap().also { it.marginEnd = ui.dp(8) })
        col.addView(tools, ui.lp(top = 10))

        // agora (à noite vira o fim de dia; com o dia fechado, descanso)
        val dayKey = today.now().toLocalDate().toEpochDay()
        val closed = store.closedDay == dayKey
        when {
            closed -> col.addView(restCard(queue), ui.lp(top = 20))
            com.gabriel.focotdah.domain.EndDay.showCard(today.now().hour, false, store.laterDay == dayKey) ->
                col.addView(endDayCard(todos), ui.lp(top = 20))
            today.work() && store.activeId == null -> col.addView(workCard(), ui.lp(top = 20))
            else -> col.addView(nowCard(todos, queue), ui.lp(top = 20))
        }

        // linha do dia: horários sugeridos depois do trabalho; se atrasar, tudo escorrega junto
        if (!closed) {
            val T = com.gabriel.focotdah.domain.Timeline
            val st = today.state()
            val n0 = today.now()
            val nowMin = n0.hour * 60 + n0.minute
            val workday = n0.dayOfWeek.value <= 5
            val base = T.base(workday, store.workEndHour)
            val activeId = store.activeId
            val evening = Planner.afterWork(todos, n0, st, today.ms(), today.work())
            val waiting = Planner.locked(todos, n0, st, today.ms(), today.work())
            val pend = (queue + evening + waiting).distinctBy { it.id }
                .sortedBy { if (it.id == activeId) 0 else 1 }
            val night = T.night(nowMin, base, pend, activeId)
            val before = nowMin < base
            val tl = ui.card(padDp = 16)
            val hr = ui.row()
            hr.gravity = android.view.Gravity.CENTER_VERTICAL
            hr.addView(ui.text(if (before) (if (workday) "Hoje à noite · horários sugeridos" else "Hoje · horários sugeridos") else "Resto da noite", 13f, ui.dim), ui.lp(weight = 1f))
            val late = night.slots.firstOrNull { !it.anchor }?.let { it.start - it.planned } ?: 0
            if (!before && late >= 10) hr.addView(tag("começou " + T.dur(late) + " depois"), ui.lpWrap())
            tl.addView(hr)
            if (!before) {
                val doneToday = com.gabriel.focotdah.domain.History.onDay(store.log(), n0.toLocalDate(), today.zone)
                for (e in doneToday.takeLast(2)) {
                    val title = todos.firstOrNull { it.id == e.id }?.title ?: e.title.ifBlank { "Tarefa concluída" }
                    val r = timeRow(clock(e.epochMs), title, 1, ui.faint, false, true)
                    tl.addView(r, ui.lp(top = 8))
                    moreItems.add(listOf(r))
                }
            }
            var freeShown = false
            fun freeBlock() {
                if (freeShown || night.over) return
                freeShown = true
                val r = timeRow(T.clock(night.freeFrom), null, 0, ui.accent, false, false)
                val box = ui.column()
                val g = android.graphics.drawable.GradientDrawable()
                g.cornerRadius = ui.dp(14).toFloat()
                g.setColor(0x1FF5A9C8)
                g.setStroke(ui.dp(1), 0x73F5A9C8, ui.dp(4).toFloat(), ui.dp(3).toFloat())
                box.background = g
                box.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
                box.addView(ui.text("Livre até dormir", 15f, ui.ink, true))
                box.addView(ui.text(T.dur(night.free) + " só suas", 12f, ui.faint), ui.lp(top = 2))
                r.addView(box, ui.lp(weight = 1f))
                tl.addView(r, ui.lp(top = 8))
                moreItems.add(listOf(r))
            }
            for (sl in night.slots) {
                if (sl.anchor && sl.start >= night.freeFrom) freeBlock()
                val color = if (sl.current) ui.accent else if (sl.anchor) ui.dim else ui.ink
                val dot = if (sl.current) ui.accent else 0xFF9096AA.toInt()
                val title = if (sl.anchor && sl.title == "Fim de dia") "Fim de dia: fechar o dia" else sl.title
                val r = timeRow(T.clock(sl.start), title, dot, color, sl.current, false)
                // toque numa tarefa: "Começar agora" puxa ela para já e as outras escorregam depois
                val sid = sl.id
                if (!sl.anchor && sid != null && !sl.current) {
                    ui.press(r)
                    r.setOnClickListener { pullDialog(sid) }
                }
                tl.addView(r, ui.lp(top = 8))
                moreItems.add(listOf(r))
            }
            freeBlock()
            if (night.over) tl.addView(ui.text("Passa das 23h. Remarque algo, sem culpa.", 13f, ui.accent, true), ui.lp(top = 10))
            col.addView(tl, ui.lp(top = 12))
            moreCard = tl
        }

        // mês
        val month = monthCard(todos)
        col.addView(month, ui.lp(top = 12))

        col.addView(ui.spacer())


        if (animate) ui.appear(col)

        if (!ui.landscape()) {
            // do menos importante para o mais importante
            val drops = ArrayList<View>()
            // primeiro o mês e o tempo; a linha do dia só perde itens do fim, se ainda faltar espaço
            drops.add(month)
            for (i in moreItems.indices.reversed()) if (i > 1) drops.addAll(moreItems[i])
            moreCard?.let { drops.add(it) }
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

    /** Cartão A do fim de dia: resumo curto e um toque para fechar (o detalhe fica na tela própria). */
    private fun endDayCard(todos: List<Todo>): View {
        val E = com.gabriel.focotdah.domain.EndDay
        val day = today.now().toLocalDate()
        val lines = E.doneOn(store.log(), todos, day, today.zone)
        val card = ui.card(strong = true, padDp = 20)
        card.addView(ui.text("Fim de dia", 13f, ui.dim))
        card.addView(ui.text(E.headline(lines.size), 21f, ui.ink, true), ui.lp(top = 6))
        for (l in lines.take(4)) {
            val r = ui.row()
            r.addView(ui.text("✓  " + l.title, 15f, ui.ink), ui.lp(weight = 1f))
            r.addView(ui.text(Stats.formatMinutes(l.minutes), 12f, ui.faint), ui.lpWrap())
            card.addView(r, ui.lp(top = 8))
        }
        if (lines.size > 4) card.addView(ui.text("e mais " + (lines.size - 4), 12f, ui.faint), ui.lp(top = 6))
        val startMs = day.atStartOfDay(today.zone).toInstant().toEpochMilli()
        val ideas = store.ideas().count { it.first >= startMs }
        card.addView(ui.text("Tempo extra nos apps: +" + store.extraToday() + " min · " + ideas + (if (ideas == 1) " ideia guardada" else " ideias guardadas"), 12f, ui.faint), ui.lp(top = 10))
        val r = ui.row()
        r.addView(ui.pill("Fechar o dia", accent = true) { host.open("endday") }, ui.lp(weight = 1f, end = 8))
        r.addView(ui.pill("Ainda não") {
            store.laterDay = day.toEpochDay()
            host.reload()
        }, ui.lp(weight = 1f))
        card.addView(r, ui.lp(top = 14))
        return card
    }

    /** Dia fechado: descanso e com o que amanhã começa. */
    private fun restCard(queue: List<Todo>): View {
        val card = ui.card(strong = true, padDp = 20)
        card.addView(ui.text("Dia fechado", 13f, ui.dim))
        card.addView(ui.text("Bom descanso.", 21f, ui.ink, true), ui.lp(top = 6))
        val first = store.todos().firstOrNull { t -> queue.none { it.id == t.id } && t.active && !t.once }
        card.addView(ui.text("Amanhã o Foco mostra de novo o que vem primeiro.", 13f, ui.faint), ui.lp(top = 8))
        card.addView(ui.pill("Ver o fim de dia", small = true) { host.open("endday") }, ui.lp(top = 12))
        return card
    }

    /** No expediente: a atividade principal do trabalho em destaque. */
    private fun workCard(): View {
        val n = today.now()
        val day = n.toLocalDate().toEpochDay()
        val main = store.mainWorkToday(day)
        val s = store.workStartHour
        val e = store.workEndHour
        val card = ui.card(strong = true, padDp = 20)
        card.addView(ui.text("Agora · Trabalho · " + s + "h às " + e + "h", 13f, ui.dim))
        if (main == null) {
            card.addView(ui.text("Qual é a atividade principal de hoje?", 21f, ui.ink, true), ui.lp(top = 8))
            card.addView(ui.text("Uma só. Ela vira um botão de um toque quando um app pedir o objetivo.", 14f, ui.faint), ui.lp(top = 6))
            card.addView(ui.pill("Definir a principal", accent = true) { askMainWork() }, ui.lp(top = 16))
            return card
        }
        val done = store.mainWorkDone == day
        card.addView(ui.text(main, 22f, ui.ink, true), ui.lp(top = 8))
        val nowMin = n.hour * 60 + n.minute
        val total = ((e - s) * 60).coerceAtLeast(1)
        val left = e * 60 - nowMin
        card.addView(ui.text(if (done) "Principal feita. O resto do expediente é para o que vier."
            else "Faltam " + com.gabriel.focotdah.domain.Timeline.dur(left) + " de expediente", 14f,
            if (done) ui.accent else ui.dim), ui.lp(top = 8))
        card.addView(ui.bar((nowMin - s * 60).toFloat() / total), ui.lp(top = 10))
        val r = ui.row()
        if (!done) r.addView(fit(ui.pill("Feito por hoje", accent = true) {
            store.mainWorkDone = day
            host.toast("Principal feita. Bom trabalho.")
            host.reload()
        }), ui.lp(weight = 1f, end = 8))
        r.addView(fit(ui.pill("Trocar a principal") { askMainWork() }), ui.lp(weight = 1f))
        card.addView(r, ui.lp(top = 16))
        return card
    }

    private fun askMainWork() {
        val day = today.now().toLocalDate().toEpochDay()
        ui.dialog { box, d ->
            box.addView(ui.text("Atividade principal de hoje", 20f, ui.ink, true))
            box.addView(ui.text("Fica em destaque no expediente e vira o botão \"Trabalho\" quando um app pedir o objetivo.", 13f, ui.faint), ui.lp(top = 6))
            val et = ui.input("Ex.: revisar a tabela de preços", store.mainWorkToday(day) ?: "")
            box.addView(et, ui.lp(top = 14))
            box.addView(ui.pill("Salvar", accent = true) {
                val t = et.text.toString().trim()
                if (t.isNotEmpty()) {
                    store.mainWork = t
                    store.mainWorkDay = day
                    if (store.mainWorkDone == day) store.mainWorkDone = -1L
                    d.dismiss()
                    host.reload()
                }
            }, ui.lp(top = 14))
        }
    }

    /** Uma linha da linha do dia: horário, bolinha e o texto inteiro (até 2 linhas). dot 0 = bolinha vazada. */
    private fun timeRow(time: String, title: String?, dot: Int, color: Int, strong: Boolean, done: Boolean): LinearLayout {
        val r = ui.row()
        r.gravity = android.view.Gravity.TOP
        val a = ui.text(time, 13f, if (strong) ui.accent else ui.faint, strong)
        a.minWidth = ui.dp(48)
        r.addView(a, ui.lpWrap())
        val dv = View(host.activity)
        val g = android.graphics.drawable.GradientDrawable()
        g.shape = android.graphics.drawable.GradientDrawable.OVAL
        if (dot == 0) g.setStroke(ui.dp(2), ui.accent) else g.setColor(if (done) 0xFF5F6273.toInt() else dot)
        dv.background = g
        val dl = LinearLayout.LayoutParams(ui.dp(10), ui.dp(10))
        dl.topMargin = ui.dp(5)
        dl.rightMargin = ui.dp(12)
        r.addView(dv, dl)
        if (title != null) {
            val b = ui.text(title, 15f, color, strong)
            b.maxLines = 2
            b.ellipsize = android.text.TextUtils.TruncateAt.END
            if (done) b.paintFlags = b.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
            r.addView(b, ui.lp(weight = 1f))
        }
        return r
    }

    /** Etiqueta pequena (ex.: "começou 1h10 depois"). */
    private fun tag(s: String): android.widget.TextView {
        val t = ui.text(s, 11f, ui.warn)
        val g = android.graphics.drawable.GradientDrawable()
        g.cornerRadius = ui.dp(10).toFloat()
        g.setColor(0x26F3C27A)
        t.background = g
        t.setPadding(ui.dp(8), ui.dp(3), ui.dp(8), ui.dp(3))
        return t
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
                r.addView(ui.pill("Parar") { store.clearActive(); store.commFreeUntil = 0L; host.reload() }, ui.lp(weight = 1f))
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
        val nowMs = today.ms()
        card.addView(ui.text("Agora · " + clock(nowMs) + " até " + clock(nowMs + t.minutes * 60_000L), 13f, ui.dim))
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

    /** Balão de favoritos: toque num atalho e ele abre; o balão fecha sozinho. */
    private fun showFavorites(anchor: View, quicks: List<com.gabriel.focotdah.domain.Quick>) {
        val card = ui.column()
        val bg = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xF2262B3A.toInt(), 0xF21A1D28.toInt())
        )
        bg.cornerRadius = ui.dp(22).toFloat()
        bg.setStroke(ui.dp(1), 0x40FFFFFF)
        card.background = bg
        card.setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10))
        val pw = android.widget.PopupWindow(host.activity)
        val hs = android.widget.HorizontalScrollView(host.activity)
        hs.isHorizontalScrollBarEnabled = false
        hs.tag = "noswipe"
        val qr = ui.row()
        for (q in quicks) {
            val cell = ui.column()
            cell.gravity = android.view.Gravity.CENTER_HORIZONTAL
            val box = android.widget.FrameLayout(host.activity)
            val qbg = android.graphics.drawable.GradientDrawable()
            qbg.cornerRadius = ui.dp(16).toFloat()
            if (q.kind == "conversa") {
                qbg.orientation = android.graphics.drawable.GradientDrawable.Orientation.TL_BR
                qbg.colors = intArrayOf(ui.accent, ui.accent2)
            } else {
                qbg.setColor(0x26FFFFFF)
            }
            box.background = qbg
            if (q.kind == "conversa") {
                val letter = ui.text(q.label.take(1).uppercase(), 20f, ui.dark, true)
                letter.gravity = android.view.Gravity.CENTER
                box.addView(letter, android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
            } else {
                val iv = android.widget.ImageView(host.activity)
                iv.setImageDrawable(com.gabriel.focotdah.device.Quicks.icon(host.activity, q))
                iv.setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10))
                box.addView(iv, android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
            }
            cell.addView(box, LinearLayout.LayoutParams(ui.dp(52), ui.dp(52)))
            val name = ui.text(q.label, 11f, ui.dim)
            name.maxLines = 2
            name.gravity = android.view.Gravity.CENTER
            cell.addView(name, ui.lp(top = 6))
            ui.press(cell)
            cell.setOnClickListener {
                pw.dismiss()
                com.gabriel.focotdah.device.Quicks.open(host.activity, store, q)
            }
            val cl = LinearLayout.LayoutParams(ui.dp(70), LinearLayout.LayoutParams.WRAP_CONTENT)
            cl.rightMargin = ui.dp(4)
            qr.addView(cell, cl)
        }
        hs.addView(qr)
        card.addView(hs)
        card.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val screenW = host.activity.resources.displayMetrics.widthPixels
        val w = minOf(card.measuredWidth, screenW - ui.dp(24))
        pw.contentView = card
        pw.width = w
        pw.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        pw.isFocusable = true
        pw.isOutsideTouchable = true
        pw.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        pw.elevation = ui.dp(8).toFloat()
        pw.showAsDropDown(anchor, anchor.width - w, ui.dp(6))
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

    /** Ligar ou mandar mensagem usa o WhatsApp: ele fica liberado só enquanto essa tarefa estiver em andamento. */
    private fun frees(t: Todo): Boolean = t.kind == com.gabriel.focotdah.domain.Kind.CONTACT || t.id == "mensagens"

    private fun pullDialog(id: String) {
        val t = store.todos().firstOrNull { it.id == id } ?: return
        ui.dialog { box, d ->
            box.addView(ui.text(t.title, 20f, ui.ink, true))
            box.addView(ui.text(Stats.formatMinutes(t.minutes) + " · " + t.firstStep, 14f, ui.dim), ui.lp(top = 8))
            if (frees(t)) box.addView(ui.text("O WhatsApp fica liberado durante este tempo.", 13f, ui.faint), ui.lp(top = 6))
            box.addView(ui.pill("Começar agora", accent = true) {
                d.dismiss()
                store.addPullLog(t.id, t.title, System.currentTimeMillis())
                start(t)
            }, ui.lp(top = 16))
            box.addView(ui.pill("Voltar", small = true) { d.dismiss() }, ui.lp(top = 10))
        }
    }

    private fun start(t: Todo) {
        store.activeId = t.id
        store.activeUntil = System.currentTimeMillis() + t.minutes * 60_000L
        store.commFreeUntil = if (frees(t)) store.activeUntil else 0L
        Device.scheduleTimeUp(host.activity, t.title, t.minutes)
        // inglês pelo Duolingo: Começar já abre o app, sem pedir objetivo
        if (t.title.contains("Duolingo", ignoreCase = true) && Device.appIcon(host.activity, "com.duolingo") != null) {
            com.gabriel.focotdah.device.Quicks.open(host.activity, store, com.gabriel.focotdah.domain.Quick("app", "com.duolingo", "", "Duolingo"))
            return
        }
        host.toast(if (frees(t)) "WhatsApp liberado por " + Stats.formatMinutes(t.minutes) + ". Eu aviso quando acabar." else Stats.formatMinutes(t.minutes) + ". Eu aviso quando acabar.")
        host.reload()
        // 6.30: os avisos que eram notificação agora abrem o que fazem
        if (t.id == "bomdia_fam") {
            FamilyFlow.start(host, com.gabriel.focotdah.domain.Family.MORNING, true)
        } else if (t.id.startsWith("fam_")) {
            val i = t.id.removePrefix("fam_").toIntOrNull()
            val w = if (i != null) com.gabriel.focotdah.domain.Family.WINDOWS.getOrNull(i) else null
            if (w != null) FamilyFlow.start(host, w.who, false)
        } else if (t.id.startsWith("agua_")) {
            WaterUi.show(host)
        }
    }

    private fun extend(t: Todo) {
        store.activeUntil = System.currentTimeMillis() + 5 * 60_000L
        Device.scheduleTimeUp(host.activity, t.title, 5)
        host.reload()
    }

    private fun finish(t: Todo) {
        store.addDone(DoneEntry(t.id, System.currentTimeMillis(), t.minutes, t.title))
        if (store.activeId == t.id) {
            store.clearActive()
            store.commFreeUntil = 0L
        }
        // tarefa de uma vez só: some da lista ao ser concluída (o histórico continua)
        if (t.once) store.saveTodos(store.todos().filter { it.id != t.id })
        host.toast("Feito. Bom trabalho.")
        host.reload()
    }

    private fun postpone(t: Todo) {
        val options = listOf("Mais tarde hoje", "Amanhã", "Daqui a 2 dias")
        ui.listDialog("Remarcar sem culpa", options) { i ->
            val p = if (i == 0) Postpone.LATER else if (i == 1) Postpone.TOMORROW else Postpone.OTHER_DAY
            store.setSkip(t.id, Planner.skipUntil(p, today.now(), today.zone))
            store.addSkipLog(t.id, t.title, System.currentTimeMillis())
            host.reload()
        }
    }
}
