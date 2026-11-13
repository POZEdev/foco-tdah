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

    /** O formulário do objetivo, por cima do próprio app. */
    private fun form(ctx: Context, pkg: String, label: String, minutes: Int, delaySec: Int, change: Boolean = false) {
        val b = Builder(ctx)
        b.title("Foco", label)
        val status = b.text(if (delaySec > 0) "Respire. Libera em " + delaySec + " s." else "Escreva o objetivo e escolha o tempo.")
        val et = b.input("Para quê? (uma frase)")
        var left = delaySec
        fun go(min: Int) {
            if (left > 0) return
            val goal = et.text.toString().trim()
            if (goal.isEmpty()) {
                status.text = "Escreva o objetivo primeiro."
                return
            }
            val s = Store(ctx)
            s.sessionApp?.let { Device.cancelTimeUp(ctx, it) }
            Device.scheduleTimeUp(ctx, label, min)
            s.sessionApp = label
            s.sessionStart = System.currentTimeMillis()
            s.sessionPkg = pkg
            s.sessionGoal = goal
            s.setRecentGoal(pkg, goal, System.currentTimeMillis() + min * 60_000L)
            val src = if (change) "troca" else if (goal.startsWith("Trabalho")) "trabalho" else "fora"
            s.startGoal(GoalEntry(System.currentTimeMillis(), pkg, label, goal, min, source = src))
            Live.show(ctx, pkg, label, goal, min)
            hide(ctx)
            if (pkg == "com.google.android.youtube" && searchTapped) Links.youtubeSearch(ctx, goal)
            if (pkg == Links.ML && searchTapped) Links.mlSearch(ctx, goal)
            searchTapped = false
        }
        val p1 = b.primary("Continuar " + minutes + " min") { go(minutes) }
        val p2 = b.secondary("Continuar " + (minutes * 2) + " min") { go(minutes * 2) }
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
            p1.alpha = 0.4f
            p2.alpha = 0.4f
            val tick = object : Runnable {
                override fun run() {
                    if (view == null) return
                    left -= 1
                    if (left > 0) {
                        status.text = "Respire. Libera em " + left + " s."
                        handler.postDelayed(this, 1000)
                    } else {
                        status.text = "Escreva o objetivo e escolha o tempo."
                        p1.alpha = 1f
                        p2.alpha = 1f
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
        b.secondary("Encerrar e voltar ao Foco") {
            s.setRecentGoal(pkg, "-", 1L)
            goHome(ctx, label)
        }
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
            val s = Store(ctx)
            s.sessionApp = label
            s.sessionPkg = pkg
            Live.extend(ctx, label)
            hide(ctx)
        }
        b.back(label)
        b.show(false)
    }

    fun isShowing(): Boolean = view != null

    fun hide(c: Context) {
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

        fun primary(s: String, onTap: () -> Unit): TextView = button(s, true, 24, onTap)
        fun secondary(s: String, onTap: () -> Unit): TextView = button(s, false, 12, onTap)

        /** "Voltar ao Foco": encerra o tempo e vai para a tela inicial. */
        fun back(label: String): TextView = button("Voltar ao Foco", false, 12) { Cover.goHome(ctx, label) }

        fun show(focusable: Boolean) { Cover.attach(ctx, root, focusable) }
    }
}
