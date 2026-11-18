package com.gabriel.focotdah.device

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.gabriel.focotdah.data.Store
import com.gabriel.focotdah.domain.Rules
import com.gabriel.focotdah.domain.Water

/**
 * Telinha da água ao desbloquear o celular (no máximo a cada 30 min). Toque fora fecha; o ícone da gota no Hoje reabre.
 * No expediente ela também pergunta se você precisa mesmo mexer no celular: "Era hábito" só anota e volta ao Foco.
 * Precisa de "Aparecer por cima". Não trava nada.
 */
object WaterPop {
    private var view: View? = null
    private val handler = Handler(Looper.getMainLooper())

    fun onUnlock(c: Context) {
        val ctx = c.applicationContext
        val s = Store(ctx)
        val now = System.currentTimeMillis()
        if (!android.provider.Settings.canDrawOverlays(ctx) || now < s.babyUntil) return
        if (!Water.shouldAsk(now, s.waterAskAt)) return
        s.waterAskAt = now
        handler.postDelayed({ try { show(ctx) } catch (e: Exception) { } }, 900)
    }

    fun hide(c: Context) {
        val v = view ?: return
        try {
            (c.applicationContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v)
        } catch (e: Exception) { }
        view = null
    }

    private fun show(ctx: Context) {
        hide(ctx)
        val s = Store(ctx)
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val day = java.time.LocalDate.now().toEpochDay()
        val nowT = java.time.LocalDateTime.now()
        val work = Rules.isWorkTime(nowT, s.workStartHour, s.workEndHour)

        val root = FrameLayout(ctx)
        root.setBackgroundColor(Color.parseColor("#99000000"))
        root.setOnClickListener { hide(ctx) }

        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(22), dp(22), dp(22), dp(18))
        card.isClickable = true
        val bg = GradientDrawable()
        bg.cornerRadius = dp(26).toFloat()
        bg.setColor(Color.parseColor("#F2161A24"))
        bg.setStroke(dp(1), 0x40FFFFFF)
        card.background = bg

        fun lp(top: Int): LinearLayout.LayoutParams {
            val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            p.topMargin = dp(top)
            return p
        }
        fun tv(t: String, size: Float, color: Int, bold: Boolean): TextView {
            val x = TextView(ctx)
            x.text = t
            x.textSize = size
            x.setTextColor(color)
            if (bold) x.setTypeface(null, Typeface.BOLD)
            return x
        }
        fun btn(t: String, accent: Boolean, onTap: () -> Unit): TextView {
            val b = tv(t, 15f, if (accent) Color.parseColor("#1A1A1F") else Color.WHITE, accent)
            b.gravity = Gravity.CENTER
            val g = GradientDrawable()
            g.cornerRadius = dp(22).toFloat()
            if (accent) {
                g.orientation = GradientDrawable.Orientation.LEFT_RIGHT
                g.colors = intArrayOf(Color.parseColor("#F5A9C8"), Color.parseColor("#C9A6F5"))
            } else {
                g.setColor(0x33FFFFFF)
                g.setStroke(dp(1), 0x40FFFFFF)
            }
            b.background = g
            b.setPadding(dp(12), dp(12), dp(12), dp(12))
            b.setOnClickListener { onTap() }
            return b
        }
        fun row(a: TextView, b: TextView): LinearLayout {
            val r = LinearLayout(ctx)
            r.orientation = LinearLayout.HORIZONTAL
            val pa = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            pa.rightMargin = dp(8)
            r.addView(a, pa)
            r.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            return r
        }
        fun add(ml: Int) {
            s.addWater(day, ml)
            Toast.makeText(ctx, "Água hoje: " + Water.fmt(s.waterToday(day)), Toast.LENGTH_SHORT).show()
            hide(ctx)
        }

        card.addView(tv("Água", 14f, Color.parseColor("#F5A9C8"), true))
        card.addView(tv(Water.message(nowT.hour, s.waterToday(day)), 16f, Color.WHITE, false), lp(8))
        card.addView(row(btn("+" + Water.GLASS + " ml", true) { add(Water.GLASS) }, btn("+" + (Water.GLASS * 2) + " ml", false) { add(Water.GLASS * 2) }), lp(16))
        if (work) {
            card.addView(tv(Water.WORK_LINE, 15f, Color.parseColor("#CCFFFFFF"), false), lp(20))
            card.addView(row(
                btn("Preciso", false) { hide(ctx) },
                btn("Era hábito", false) {
                    s.addHabit(day)
                    hide(ctx)
                    try {
                        ctx.startActivity(Intent(ctx, com.gabriel.focotdah.ui.MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    } catch (e: Exception) { }
                }
            ), lp(10))
        }
        val later = tv("Agora não", 14f, Color.parseColor("#99FFFFFF"), false)
        later.gravity = Gravity.CENTER
        later.setPadding(dp(8), dp(12), dp(8), dp(4))
        later.setOnClickListener { hide(ctx) }
        card.addView(later, lp(8))

        val cp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        cp.leftMargin = dp(24)
        cp.rightMargin = dp(24)
        root.addView(card, cp)

        if (!android.provider.Settings.canDrawOverlays(ctx)) return
        try {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val p = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            wm.addView(root, p)
            view = root
        } catch (e: Exception) { view = null }
    }
}
