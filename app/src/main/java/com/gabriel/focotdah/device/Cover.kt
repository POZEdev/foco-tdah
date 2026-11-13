package com.gabriel.focotdah.device

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Tela de trava por cima do app (só sobre distrações, nunca sobre bancos).
 * Ela cobre o app na hora e, como fica visível, o Android permite que o Foco venha para a frente
 * com a pergunta do objetivo. Some sozinha quando o Foco abre.
 */
object Cover {
    private var view: View? = null

    fun show(c: Context, title: String, text: String, primary: String, open: String, pkg: String, label: String) {
        val ctx = c.applicationContext
        hide(ctx)
        if (!android.provider.Settings.canDrawOverlays(ctx)) return
        try {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val d = ctx.resources.displayMetrics.density
            fun dp(v: Int) = (v * d).toInt()

            val root = FrameLayout(ctx)
            root.setBackgroundColor(Color.parseColor("#F00E1017"))
            val col = LinearLayout(ctx)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER_HORIZONTAL
            col.setPadding(dp(28), dp(28), dp(28), dp(28))

            fun tv(s: String, size: Float, color: Int, bold: Boolean): TextView {
                val t = TextView(ctx)
                t.text = s
                t.textSize = size
                t.setTextColor(color)
                t.gravity = Gravity.CENTER
                if (bold) t.setTypeface(null, Typeface.BOLD)
                return t
            }
            fun button(s: String, accent: Boolean, onTap: () -> Unit): TextView {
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
                return b
            }
            fun lp(top: Int): LinearLayout.LayoutParams {
                val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                p.topMargin = dp(top)
                return p
            }

            col.addView(tv("Foco", 14f, Color.parseColor("#F5A9C8"), true))
            col.addView(tv(title, 26f, Color.WHITE, true), lp(10))
            col.addView(tv(text, 15f, Color.parseColor("#CCFFFFFF"), false), lp(10))
            col.addView(button(primary, true) {
                openFoco(ctx, Intent(ctx, com.gabriel.focotdah.ui.MainActivity::class.java)
                    .putExtra("open", open).putExtra("pkg", pkg).putExtra("label", label))
            }, lp(28))
            col.addView(button("Voltar ao Foco", false) {
                Device.cancelTimeUp(ctx, label)
                openFoco(ctx, Intent(ctx, com.gabriel.focotdah.ui.MainActivity::class.java))
            }, lp(12))
            root.addView(col, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

            val p = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            )
            wm.addView(root, p)
            view = root
        } catch (e: Exception) { view = null }
    }

    private fun openFoco(ctx: Context, i: Intent) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            ctx.startActivity(i)
        } catch (e: Exception) { }
        hide(ctx)
    }

    fun hide(c: Context) {
        val v = view ?: return
        try {
            (c.applicationContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v)
        } catch (e: Exception) { }
        view = null
    }
}
