package com.gabriel.aprumo.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/** Pequenas peças de tela, no visual do protótipo: noite, papel e o verde "prumo". */
class Ui(private val ctx: Context) {
    val bg = Color.parseColor("#0B0E14")
    val ink = Color.parseColor("#F4F1EA")
    val dim = Color.parseColor("#A7ADBA")
    val faint = Color.parseColor("#7C8494")
    val accent = Color.parseColor("#D4FF3F")
    val work = Color.parseColor("#8E8BFF")
    val warn = Color.parseColor("#FFB86B")
    val glass = Color.parseColor("#14FFFFFF")
    val glassStrong = Color.parseColor("#1CFFFFFF")
    val line = Color.parseColor("#1FFFFFFF")

    fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density + 0.5f).toInt()

    fun shape(fill: Int, radius: Int, stroke: Int = 0, strokeW: Int = 1): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(fill)
        d.cornerRadius = dp(radius).toFloat()
        if (stroke != 0) d.setStroke(dp(strokeW), stroke)
        return d
    }

    fun text(s: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(ctx)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD)
        return t
    }

    fun eyebrow(s: String): TextView {
        val t = text(s.uppercase(), 12f, accent, true)
        t.letterSpacing = 0.12f
        return t
    }

    fun title(s: String): TextView {
        val t = text(s, 32f, ink, true)
        t.letterSpacing = -0.03f
        return t
    }

    fun lp(top: Int = 0, bottom: Int = 0, left: Int = 0, right: Int = 0, weight: Float = 0f, width: Int = ViewGroup.LayoutParams.MATCH_PARENT): LinearLayout.LayoutParams {
        val p = if (weight > 0f) LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight)
        else LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        p.setMargins(dp(left), dp(top), dp(right), dp(bottom))
        return p
    }

    fun col(): LinearLayout {
        val l = LinearLayout(ctx)
        l.orientation = LinearLayout.VERTICAL
        return l
    }

    fun row(): LinearLayout {
        val l = LinearLayout(ctx)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        return l
    }

    /** Cartão de vidro. */
    fun card(fill: Int = glass, stroke: Int = line, radius: Int = 22, pad: Int = 16): LinearLayout {
        val c = col()
        c.background = shape(fill, radius, stroke)
        c.setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
        return c
    }

    /** Botão em pílula: principal (verde), contorno ou discreto. Altura mínima de 48 dp. */
    fun pill(label: String, primary: Boolean = false, small: Boolean = false, onClick: () -> Unit): TextView {
        val t = text(label, if (small) 13f else 15f, if (primary) bg else ink, true)
        t.gravity = Gravity.CENTER
        t.minHeight = dp(if (small) 40 else 52)
        t.setPadding(dp(18), 0, dp(18), 0)
        t.background = if (primary) shape(accent, 28) else shape(Color.TRANSPARENT, 28, Color.parseColor("#38FFFFFF"))
        t.setOnClickListener { onClick() }
        return t
    }

    fun chip(label: String, color: Int, on: Boolean = true, onClick: (() -> Unit)? = null): TextView {
        val t = text(label, 12f, if (on) color else dim, true)
        t.gravity = Gravity.CENTER
        t.minHeight = dp(40)
        t.setPadding(dp(14), 0, dp(14), 0)
        val fill = if (on) (color and 0x00FFFFFF) or 0x24000000 else Color.TRANSPARENT
        val stroke = if (on) (color and 0x00FFFFFF) or 0x80000000.toInt() else Color.parseColor("#24FFFFFF")
        t.background = shape(fill, 20, stroke)
        if (onClick != null) t.setOnClickListener { onClick() }
        return t
    }

    fun initialSquare(label: String, color: Int): TextView {
        val t = text(label.take(1).uppercase(), 15f, bg, true)
        t.gravity = Gravity.CENTER
        t.background = shape(color, 10)
        t.layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
        return t
    }

    fun space(h: Int): View {
        val v = View(ctx)
        v.layoutParams = LinearLayout.LayoutParams(1, dp(h))
        return v
    }

    /** Cor estável por app, para o quadradinho com a inicial. */
    fun colorFor(key: String): Int {
        val pal = intArrayOf(
            Color.parseColor("#25D366"), Color.parseColor("#B26BFF"), Color.parseColor("#2E6BFF"),
            Color.parseColor("#18B27A"), Color.parseColor("#FF7A3D"), Color.parseColor("#FFC21F"),
            Color.parseColor("#E8E8EE"), Color.parseColor("#FF4B4B")
        )
        return pal[Math.abs(key.hashCode()) % pal.size]
    }
}
