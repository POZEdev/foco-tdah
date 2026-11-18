package com.gabriel.focotdah.device

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.GoalEntry
import com.gabriel.focotdah.domain.Rules
import com.gabriel.focotdah.domain.Timeline

/**
 * Trava por cima do app (só sobre distrações, nunca sobre bancos). Você continua no app:
 * a pergunta do objetivo e o fim do tempo aparecem ali mesmo, sem pular para o Foco.
 * "Voltar ao Foco" é a única coisa que leva para a tela inicial.
 */
object Cover {
    private var view: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private var searchTapped = false

    /** Pacote que precisa continuar na frente para a espera do WhatsApp seguir na tela (some se o usuário sair dele). */
    var waitPkg: String? = null

    /** App de distração aberto por fora: primeiro o aviso, depois (se quiser) o objetivo ali mesmo. */
    fun showPurpose(c: Context, pkg: String, label: String, minutes: Int, delaySec: Int, hidden: Boolean) {
        val ctx = c.applicationContext
        // pausa do bebê: tudo liberado, sem trava
        if (System.currentTimeMillis() < Store(ctx).babyUntil) return
        val b = Builder(ctx)
        b.title("Foco", label)
        b.text((if (hidden) "Você está em modo foco. " else "") + "Aberto por fora do Foco. Diga o objetivo antes de continuar.")
        b.primary("Dizer o objetivo") { form(ctx, pkg, label, minutes, delaySec) }
        b.back(label)
        b.show(false)
    }

    /**
     * WhatsApp no expediente: espera antes de abrir, sem campo de texto (qualquer frase seria aceita).
     * Desistir é o caminho mais fácil. O "dia ruim" é uma saída lenta: espera maior e mais tempo.
     * launch = true quando veio do Foco (abre o app ao fim); false quando o app já está aberto por trás.
     */
    fun showWait(c: Context, pkg: String, label: String, seconds: Int, minutes: Int, launch: Boolean, slow: Boolean = false) {
        val ctx = c.applicationContext
        if (System.currentTimeMillis() < Store(ctx).babyUntil) return
        val b = Builder(ctx)
        b.title("Foco", label)
        b.text(if (slow) "Dia ruim. Sem pressa: respire enquanto a espera passa." else "Horário de trabalho. Você realmente precisa disso agora?")
        val status = b.text("Abre em " + seconds + " s.")
        b.primary("Desistir e voltar ao Foco") { goHome(ctx, label) }
        var left = seconds
        var ready = false
        val open = b.secondary("Abrir por " + minutes + " min") {
            if (ready) openAfterWait(ctx, pkg, label, minutes, launch, slow)
        }
        open.alpha = 0.35f
        if (!slow) {
            b.secondary("Dia ruim: 30 min, espera de 5 min") { showWait(ctx, pkg, label, 300, 30, launch, true) }
        }
        b.show(false)
        waitPkg = if (launch) ctx.packageName else pkg
        val mine = view
        val tick = object : Runnable {
            override fun run() {
                if (view == null || view !== mine) return
                left -= 1
                if (left > 0) {
                    status.text = "Abre em " + left + " s."
                    handler.postDelayed(this, 1000)
                } else {
                    ready = true
                    status.text = "Pronto. Se ainda precisar, abra."
                    open.alpha = 1f
                }
            }
        }
        handler.postDelayed(tick, 1000)
    }

    private fun openAfterWait(ctx: Context, pkg: String, label: String, minutes: Int, launch: Boolean, slow: Boolean) {
        val s = Store(ctx)
        val now = System.currentTimeMillis()
        val goal = if (slow) "dia ruim" else "espera cumprida"
        s.sessionApp?.let { Device.cancelTimeUp(ctx, it) }
        Device.scheduleTimeUp(ctx, label, minutes)
        s.sessionApp = label
        s.sessionStart = now
        s.sessionPkg = pkg
        s.sessionGoal = goal
        s.sessionNext = null
        s.startGoal(GoalEntry(now, pkg, label, goal, minutes, source = "espera"))
        Live.show(ctx, pkg, label, goal, minutes)
        hide(ctx)
        if (launch) Device.launch(ctx, pkg)
    }

    /** Estender o tempo do WhatsApp no expediente volta à espera (sem brecha de +5 min sem fim). Conversa dos favoritos não entra. */
    private fun needWait(ctx: Context, pkg: String, goal: String): Boolean {
        if (!pkg.startsWith("com.whatsapp") || (goal != "espera cumprida" && goal != "dia ruim")) return false
        val st = Store(ctx)
        return Rules.isWorkTime(java.time.LocalDateTime.now(), st.workStartHour, st.workEndHour)
    }

    /** O formulário do objetivo, por cima do próprio app. */
    private fun form(ctx: Context, pkg: String, label: String, minutes: Int, delaySec: Int, change: Boolean = false) {
        val b = Builder(ctx)
        b.title("Foco", label)
        val status = b.text(if (delaySec > 0) "Respire. Libera em " + delaySec + " s." else "Escreva o objetivo e escolha o tempo.")
        val et = b.input("Para quê? (uma frase)")
        var left = delaySec
        val day = java.time.LocalDate.now().toEpochDay()
        val saved = Store(ctx).savedMinutes(pkg, day)
        fun go(base: Int) {
            if (left > 0) return
            val goal = et.text.toString().trim()
            if (goal.isEmpty()) {
                status.text = "Escreva o objetivo primeiro."
                return
            }
            val min = base + saved
            val s = Store(ctx)
            s.setSavedMinutes(pkg, day, 0)
            s.sessionApp?.let { Device.cancelTimeUp(ctx, it) }
            Device.scheduleTimeUp(ctx, label, min)
            s.sessionApp = label
            s.sessionStart = System.currentTimeMillis()
            s.sessionPkg = pkg
            s.sessionGoal = goal
            s.setRecentGoal(pkg, goal, System.currentTimeMillis() + min * 60_000L)
            val viaNotice = s.notifLog().any { it.first == pkg && System.currentTimeMillis() - it.second < 180_000L }
            val src = if (change) "troca" else if (goal.startsWith("Trabalho")) "trabalho" else if (viaNotice) "aviso" else "fora"
            s.startGoal(GoalEntry(System.currentTimeMillis(), pkg, label, goal, min, source = src))
            Live.show(ctx, pkg, label, goal, min)
            hide(ctx)
            if (pkg == "com.google.android.youtube" && searchTapped) Links.youtubeSearch(ctx, goal)
            if (pkg == Links.ML && searchTapped) Links.mlSearch(ctx, goal)
            searchTapped = false
        }
        if (saved > 0) b.text("⏳ " + saved + " min guardados de hoje. Entram além do tempo escolhido.")
        val chips = b.chips(listOf(5, 10, 15, 20), minutes) { go(it) }
        // no expediente: um toque para "Trabalho: <principal>", com tempo maior
        val s0 = Store(ctx)
        if (Rules.isWorkTime(java.time.LocalDateTime.now(), s0.workStartHour, s0.workEndHour)) {
            val wmin = Timeline.WORK_GOAL_MINUTES
            val main = s0.mainWorkToday(java.time.LocalDate.now().toEpochDay())
            b.secondary(if (main != null) "Trabalho: " + main + " · " + wmin + " min" else "É trabalho · " + wmin + " min") {
                val cur = et.text.toString().trim()
                if (main != null) et.setText("Trabalho: " + main)
                else if (cur.isNotEmpty() && !cur.startsWith("Trabalho")) et.setText("Trabalho: " + cur)
                go(wmin)
            }
        }
        if (pkg == "com.google.android.youtube") {
            b.secondary("Buscar isso direto (pula os Shorts)") { searchTapped = true; go(minutes) }
        }
        if (pkg == Links.ML) {
            b.secondary("Buscar isso direto no Mercado Livre") { searchTapped = true; go(minutes) }
        }
        // é uma ideia para depois? guarda na lâmpada e volta ao foco, sem abrir o app
        b.secondary("É uma ideia? Guardar na lâmpada") {
            val t = et.text.toString().trim()
            if (t.isEmpty()) {
                status.text = "Escreva a ideia no campo acima."
            } else {
                Store(ctx).addIdea(t, System.currentTimeMillis())
                goHome(ctx, label)
            }
        }
        b.back(label)
        b.show(true)
        if (left > 0) {
            for (c in chips) c.alpha = 0.4f
            val tick = object : Runnable {
                override fun run() {
                    if (view == null) return
                    left -= 1
                    if (left > 0) {
                        status.text = "Respire. Libera em " + left + " s."
                        handler.postDelayed(this, 1000)
                    } else {
                        status.text = "Escreva o objetivo e escolha o tempo."
                        for (c in chips) c.alpha = 1f
                    }
                }
            }
            handler.postDelayed(tick, 1000)
        }
        et.requestFocus()
        handler.postDelayed({
            (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(et, 0)
        }, 200)
    }

    /** Segurar o objetivo flutuante: trocar o objetivo ou encerrar o tempo deste app. */
    fun showGoalMenu(c: Context, pkg: String, label: String) {
        val ctx = c.applicationContext
        val s = Store(ctx)
        val b = Builder(ctx)
        b.title("Objetivo", label)
        val now = s.sessionGoal ?: ""
        if (now.isNotBlank() && now != "aberto por fora") b.text("Agora: " + now)
        b.primary("Trocar o objetivo") { form(ctx, pkg, label, 10, 0, true) }
        b.secondary("+5 min") {
            if (needWait(ctx, pkg, s.sessionGoal ?: "")) {
                showWait(ctx, pkg, label, 60, 5, false)
            } else {
                Live.extend(ctx, label)
                hide(ctx)
            }
        }
        b.secondary("Terminei ✔") { finish(ctx, pkg, label) }
        b.secondary("Continuar como está") { hide(ctx) }
        b.show(false)
    }

    /** O tempo acabou: estender ali mesmo ou voltar ao Foco. */
    fun showTimeUp(c: Context, pkg: String, label: String, goal: String, next: String?) {
        val ctx = c.applicationContext
        if (System.currentTimeMillis() < Store(ctx).babyUntil) return
        val b = Builder(ctx)
        b.title("O tempo acabou", label)
        if (goal.isNotBlank() && goal != "aberto por fora") b.text("Objetivo: " + goal)
        b.text(if (next.isNullOrBlank()) "Sem culpa: volte quando terminar." else "Estender tira tempo de: " + next + ".")
        b.primary("+5 min") {
            if (needWait(ctx, pkg, goal)) {
                showWait(ctx, pkg, label, 60, 5, false)
            } else {
                val s = Store(ctx)
                s.sessionApp = label
                s.sessionPkg = pkg
                Live.extend(ctx, label)
                hide(ctx)
            }
        }
        b.secondary("Terminei ✔") { finish(ctx, pkg, label) }
        b.back(label)
        b.show(false)
    }

    /** Terminei: fecha o ciclo com calma. Mostra o que foi feito e reconhece quando terminou antes (o tempo que sobra não é guardado). */
    fun finish(c: Context, pkg: String, label: String) {
        val ctx = c.applicationContext
        val s = Store(ctx)
        val now = System.currentTimeMillis()
        val goal = s.sessionGoal ?: ""
        val planned = ((s.sessionEnd - s.sessionStart) / 60000L).toInt().coerceIn(1, 180)
        val used = ((now - s.sessionStart) / 60000L).toInt().coerceIn(0, planned)
        val leftMin = ((s.sessionEnd - now) / 60000L).toInt().coerceAtLeast(0)
        s.closeGoal(now)
        s.setRecentGoal(pkg, "-", 1L)
        s.sessionApp = null
        s.sessionEnd = 0L
        Device.cancelTimeUp(ctx, label)
        Live.hide(ctx)
        val b = Builder(ctx)
        b.title("Concluído", if (goal.isBlank() || goal == "aberto por fora") label else goal)
        b.text("✔ Usou " + used + " de " + planned + " min")
        if (leftMin > 0) b.text("🌟 Terminou " + leftMin + " min antes do previsto. Isso é mérito.")
        b.text("Bom ter feito com calma, Gabriel.")
        val next = com.gabriel.focotdah.ui.Today(s).queue().firstOrNull()
        if (next != null) b.text("A seguir: " + next.title)
        b.primary("Voltar ao Foco") { goHome(ctx, label) }
        b.show(false)
    }

    fun isShowing(): Boolean = view != null

    fun hide(c: Context) {
        waitPkg = null
        val v = view ?: return
        try {
            (c.applicationContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v)
        } catch (e: Exception) { }
        view = null
    }

    private fun attach(ctx: Context, root: View, focusable: Boolean) {
        hide(ctx)
        Floaters.hideAll(ctx)
        if (!android.provider.Settings.canDrawOverlays(ctx)) return
        try {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            if (!focusable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            val p = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
            )
            p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            wm.addView(root, p)
            view = root
        } catch (e: Exception) { view = null }
    }

    private fun goHome(ctx: Context, label: String) {
        Device.cancelTimeUp(ctx, label)
        try {
            ctx.startActivity(Intent(ctx, com.gabriel.focotdah.ui.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        } catch (e: Exception) { }
        hide(ctx)
    }

    /** Monta a tela da trava (escura, centralizada, com os botões no estilo do Foco). */
    private class Builder(val ctx: Context) {
        val d = ctx.resources.displayMetrics.density
        val root = FrameLayout(ctx)
        val col = LinearLayout(ctx)

        init {
            root.setBackgroundColor(Color.parseColor("#F20E1017"))
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER_HORIZONTAL
            col.setPadding(dp(28), dp(28), dp(28), dp(28))
            root.addView(col, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }

        fun dp(v: Int): Int = (v * d).toInt()

        fun lp(top: Int): LinearLayout.LayoutParams {
            val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            p.topMargin = dp(top)
            return p
        }

        fun tv(s: String, size: Float, color: Int, bold: Boolean): TextView {
            val t = TextView(ctx)
            t.text = s
            t.textSize = size
            t.setTextColor(color)
            t.gravity = Gravity.CENTER
            if (bold) t.setTypeface(null, Typeface.BOLD)
            return t
        }

        fun title(small: String, big: String) {
            col.addView(tv(small, 14f, Color.parseColor("#F5A9C8"), true))
            col.addView(tv(big, 26f, Color.WHITE, true), lp(8))
        }

        fun text(s: String): TextView {
            val t = tv(s, 15f, Color.parseColor("#CCFFFFFF"), false)
            col.addView(t, lp(10))
            return t
        }

        fun input(hint: String): EditText {
            val e = EditText(ctx)
            e.hint = hint
            e.setHintTextColor(Color.parseColor("#80FFFFFF"))
            e.setTextColor(Color.WHITE)
            e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            val g = GradientDrawable()
            g.cornerRadius = dp(18).toFloat()
            g.setColor(0x26FFFFFF)
            g.setStroke(dp(1), 0x40FFFFFF)
            e.background = g
            e.setPadding(dp(16), dp(14), dp(16), dp(14))
            col.addView(e, lp(18))
            return e
        }

        private fun button(s: String, accent: Boolean, top: Int, onTap: () -> Unit): TextView {
            val b = tv(s, 16f, if (accent) Color.parseColor("#1A1A1F") else Color.WHITE, accent)
            val g = GradientDrawable()
            g.cornerRadius = dp(26).toFloat()
            if (accent) {
                g.orientation = GradientDrawable.Orientation.LEFT_RIGHT
                g.colors = intArrayOf(Color.parseColor("#F5A9C8"), Color.parseColor("#C9A6F5"))
            } else {
                g.setColor(0x33FFFFFF)
                g.setStroke(dp(1), 0x40FFFFFF)
            }
            b.background = g
            b.setPadding(dp(18), dp(14), dp(18), dp(14))
            b.setOnClickListener { onTap() }
            col.addView(b, lp(top))
            return b
        }

        /** Tempos para escolher (5, 10, 15, 20): tocar num deles já começa. O mais próximo de [selected] fica em destaque. */
        fun chips(options: List<Int>, selected: Int, onTap: (Int) -> Unit): List<TextView> {
            val row = LinearLayout(ctx)
            row.orientation = LinearLayout.HORIZONTAL
            val out = ArrayList<TextView>()
            val pick = options.minByOrNull { Math.abs(it - selected) }
            for ((i, m) in options.withIndex()) {
                val sel = m == pick
                val t = tv(if (sel) m.toString() + " min" else m.toString(), 16f, if (sel) Color.parseColor("#1A1A1F") else Color.WHITE, sel)
                val g = GradientDrawable()
                g.cornerRadius = dp(22).toFloat()
                if (sel) {
                    g.orientation = GradientDrawable.Orientation.LEFT_RIGHT
                    g.colors = intArrayOf(Color.parseColor("#F5A9C8"), Color.parseColor("#C9A6F5"))
                } else {
                    g.setColor(0x33FFFFFF)
                    g.setStroke(dp(1), 0x40FFFFFF)
                }
                t.background = g
                t.setPadding(dp(4), dp(14), dp(4), dp(14))
                t.setOnClickListener { onTap(m) }
                val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, if (sel) 1.5f else 1f)
                if (i > 0) p.leftMargin = dp(8)
                row.addView(t, p)
                out.add(t)
            }
            col.addView(row, lp(24))
            return out
        }

        fun primary(s: String, onTap: () -> Unit): TextView = button(s, true, 24, onTap)
        fun secondary(s: String, onTap: () -> Unit): TextView = button(s, false, 12, onTap)

        /** "Voltar ao Foco": encerra o tempo e vai para a tela inicial. */
        fun back(label: String): TextView = button("Voltar ao Foco", false, 12) { Cover.goHome(ctx, label) }

        fun show(focusable: Boolean) { Cover.attach(ctx, root, focusable) }
    }
}
