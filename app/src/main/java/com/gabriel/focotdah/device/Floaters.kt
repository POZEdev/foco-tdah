package com.gabriel.focotdah.device

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.gabriel.focotdah.data.Groups
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.Rules
import kotlin.math.abs

/**
 * Por cima dos apps de distração (nunca de bancos ou apps livres):
 * 1) o objetivo flutuante, translúcido, com o tempo que falta; um toque encolhe para só o tempo;
 *    o ✔ termina com calma; segurar abre "trocar o objetivo", "+5 min" e "terminei";
 * 2) a bolinha da flor com o número de avisos guardados; um toque abre a central.
 * Os dois podem ser arrastados para cima e para baixo.
 */
object Floaters {
    private val handler = Handler(Looper.getMainLooper())
    private var goalView: View? = null
    private var goalText: TextView? = null
    private var timeText: TextView? = null
    private var goalPkg: String? = null
    private var compact = false
    private var bubbleView: View? = null
    private var bubbleCount: TextView? = null
    private var goalY = -1
    private var bubbleY = -1
    private val IGNORE = setOf("com.sec.android.app.launcher", "com.android.systemui")

    private val ticker = object : Runnable {
        override fun run() {
            val t = timeText ?: return
            val c = t.context
            val left = Store(c).sessionEnd - System.currentTimeMillis()
            t.text = if (left <= 0) "0:00" else (left / 60000).toString() + ":" + String.format("%02d", (left / 1000) % 60)
            handler.postDelayed(this, 1000)
        }
    }

    /** Chamado pela vigia a cada poucos segundos com o app que está na frente. */
    fun update(c: Context, pkg: String) {
        val ctx = c.applicationContext
        val store = Store(ctx)
        val g = Groups(store).of(pkg).base
        val free = pkg == ctx.packageName || pkg in IGNORE || Rules.isFree(g) || store.limit(pkg) == 0
        if (free || !store.floatOn || !android.provider.Settings.canDrawOverlays(ctx) || Cover.isShowing()) {
            hideAll(ctx)
            return
        }
        val inSession = store.sessionPkg == pkg && store.sessionApp != null && store.sessionEnd > System.currentTimeMillis()
        if (inSession) showGoal(ctx, pkg, store.sessionGoal ?: "", store.sessionApp ?: "") else hideGoal(ctx)
        // sem bolinha nem número de avisos: por cima do app fica só o objetivo
        hideBubble(ctx)
    }

    fun hideAll(c: Context) {
        hideGoal(c)
        hideBubble(c)
    }

    private fun wm(c: Context) = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    private fun params(c: Context, gravity: Int, y: Int): WindowManager.LayoutParams {
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        p.gravity = gravity
        p.y = y
        return p
    }

    private fun glass(c: Context, radius: Int, color: Int): GradientDrawable {
        val g = GradientDrawable()
        g.cornerRadius = dp(c, radius).toFloat()
        g.setColor(color)
        g.setStroke(dp(c, 1), 0x30FFFFFF)
        return g
    }

    /** Arrastar na vertical; um toque sem arrastar chama [onTap]. */
    @SuppressLint("ClickableViewAccessibility")
    private fun draggable(c: Context, v: View, onMoved: (Int) -> Unit, onLong: (() -> Unit)? = null, onTap: (Float) -> Unit) {
        var downY = 0f
        var startY = 0
        var moved = false
        v.setOnTouchListener { view, e ->
            val p = view.layoutParams as WindowManager.LayoutParams
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downY = e.rawY; startY = p.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (e.rawY - downY).toInt()
                    if (abs(dy) > dp(c, 6)) moved = true
                    if (moved) {
                        p.y = (startY + dy).coerceAtLeast(0)
                        try { wm(c).updateViewLayout(view, p) } catch (ex: Exception) { }
                        onMoved(p.y)
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) {
                    // segurar (meio segundo) abre as opções; tocar só encolhe
                    if (onLong != null && e.eventTime - e.downTime > 500) onLong() else onTap(e.x)
                }
            }
            true
        }
    }

    private fun showGoal(c: Context, pkg: String, goal: String, label: String) {
        val text = if (goal.isBlank() || goal == "aberto por fora") "sem objetivo" else goal
        if (goalView != null && goalPkg == pkg) {
            goalText?.text = text
            goalText?.visibility = if (compact) View.GONE else View.VISIBLE
            return
        }
        hideGoal(c)
        try {
            val row = LinearLayout(c)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.background = glass(c, 20, Color.parseColor("#991E2028"))
            row.setPadding(dp(c, 10), dp(c, 8), dp(c, 14), dp(c, 8))
            val icon = ImageView(c)
            try { icon.setImageDrawable(c.packageManager.getApplicationIcon(pkg)) } catch (e: Exception) { }
            row.addView(icon, LinearLayout.LayoutParams(dp(c, 26), dp(c, 26)))
            val gt = TextView(c)
            gt.text = text
            gt.setTextColor(Color.WHITE)
            gt.textSize = 13f
            gt.maxLines = 1
            gt.maxWidth = dp(c, 210)
            gt.ellipsize = android.text.TextUtils.TruncateAt.END
            gt.setTypeface(null, Typeface.BOLD)
            val gl = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            gl.leftMargin = dp(c, 10)
            row.addView(gt, gl)
            val tt = TextView(c)
            tt.setTextColor(Color.parseColor("#F5A9C8"))
            tt.textSize = 14f
            tt.setTypeface(null, Typeface.BOLD)
            val tl = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            tl.leftMargin = dp(c, 12)
            row.addView(tt, tl)
            // ✔ sempre visível: terminei (fecha o ciclo com calma e guarda o tempo que sobrou)
            val ok = TextView(c)
            ok.text = "✔"
            ok.setTextColor(Color.parseColor("#1A1A1F"))
            ok.textSize = 13f
            ok.gravity = Gravity.CENTER
            ok.setTypeface(null, Typeface.BOLD)
            ok.background = glass(c, 12, Color.parseColor("#F5A9C8"))
            ok.setPadding(dp(c, 8), dp(c, 2), dp(c, 8), dp(c, 2))
            val okl = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            okl.leftMargin = dp(c, 12)
            row.addView(ok, okl)
            gt.visibility = if (compact) View.GONE else View.VISIBLE
            if (goalY < 0) goalY = dp(c, 44)
            draggable(c, row, { goalY = it }, { Cover.showGoalMenu(c, pkg, label) }) { x ->
                if (x >= ok.left - dp(c, 4)) {
                    finishInsight(c)
                    Cover.finish(c, pkg, label)
                } else {
                    compact = !compact
                    gt.visibility = if (compact) View.GONE else View.VISIBLE
                }
            }
            wm(c).addView(row, params(c, Gravity.TOP or Gravity.CENTER_HORIZONTAL, goalY))
            goalView = row
            goalText = gt
            timeText = tt
            goalPkg = pkg
            startInsight(c)
            handler.removeCallbacks(ticker)
            handler.post(ticker)
        } catch (e: Exception) { goalView = null }
    }

    private var insightFor = 0L

    private fun dayStart(): Long {
        val k = java.util.Calendar.getInstance()
        k.set(java.util.Calendar.HOUR_OF_DAY, 0)
        k.set(java.util.Calendar.MINUTE, 0)
        k.set(java.util.Calendar.SECOND, 0)
        k.set(java.util.Calendar.MILLISECOND, 0)
        return k.timeInMillis
    }

    /** Ao começar o uso: um aviso curto se o histórico mostra um padrão (passa do tempo, muitas vezes hoje). */
    private fun startInsight(c: Context) {
        try {
            val st = Store(c)
            if (st.sessionStart == 0L || st.sessionStart == insightFor) return
            insightFor = st.sessionStart
            val app = st.sessionApp ?: return
            val msg = com.gabriel.focotdah.domain.Insights.onStart(st.usedSessions(), app, dayStart())
            if (msg != null) android.widget.Toast.makeText(c, msg, android.widget.Toast.LENGTH_LONG).show()
        } catch (e: Exception) { }
    }

    /** Ao tocar no ✔: compara o tempo usado com o combinado. */
    private fun finishInsight(c: Context) {
        try {
            val st = Store(c)
            val used = ((System.currentTimeMillis() - st.sessionStart) / 60_000L).toInt()
            val planned = if (st.sessionEnd > st.sessionStart) ((st.sessionEnd - st.sessionStart) / 60_000L).toInt() else 0
            val msg = com.gabriel.focotdah.domain.Insights.onFinish(planned, used)
            if (msg != null) android.widget.Toast.makeText(c, msg, android.widget.Toast.LENGTH_LONG).show()
        } catch (e: Exception) { }
    }

    private fun hideGoal(c: Context) {
        handler.removeCallbacks(ticker)
        val v = goalView ?: return
        try { wm(c).removeView(v) } catch (e: Exception) { }
        goalView = null
        goalText = null
        timeText = null
        goalPkg = null
    }

    private fun showBubble(c: Context, n: Int) {
        val label = if (n > 99) "99+" else n.toString()
        if (bubbleView != null) {
            bubbleCount?.text = label
            return
        }
        try {
            val box = FrameLayout(c)
            val circle = TextView(c)
            circle.text = "✿"
            circle.textSize = 20f
            circle.gravity = Gravity.CENTER
            circle.setTextColor(Color.parseColor("#F5A9C8"))
            val g = GradientDrawable()
            g.shape = GradientDrawable.OVAL
            g.setColor(Color.parseColor("#661E2028"))
            g.setStroke(dp(c, 1), 0x40FFFFFF)
            circle.background = g
            box.addView(circle, FrameLayout.LayoutParams(dp(c, 44), dp(c, 44), Gravity.CENTER))
            val badge = TextView(c)
            badge.text = label
            badge.textSize = 10f
            badge.setTextColor(Color.parseColor("#1A1A1F"))
            badge.setTypeface(null, Typeface.BOLD)
            badge.background = glass(c, 9, Color.parseColor("#F5A9C8"))
            badge.setPadding(dp(c, 5), 0, dp(c, 5), 0)
            box.addView(badge, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END))
            box.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4))
            box.alpha = 0.85f
            if (bubbleY < 0) bubbleY = dp(c, 300)
            draggable(c, box, { bubbleY = it }) {
                try {
                    c.startActivity(Intent(c, com.gabriel.focotdah.ui.MainActivity::class.java)
                        .putExtra("open", "notices")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                } catch (e: Exception) { }
                hideAll(c)
            }
            wm(c).addView(box, params(c, Gravity.TOP or Gravity.END, bubbleY))
            bubbleView = box
            bubbleCount = badge
        } catch (e: Exception) { bubbleView = null }
    }

    private fun hideBubble(c: Context) {
        val v = bubbleView ?: return
        try { wm(c).removeView(v) } catch (e: Exception) { }
        bubbleView = null
        bubbleCount = null
    }
}
