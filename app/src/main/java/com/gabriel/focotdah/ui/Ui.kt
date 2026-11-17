package com.gabriel.focotdah.ui

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Botão de alternar (chip) com estado próprio. */
class Chip(private val ui: Ui, label: String, selected: Boolean, private val onTap: (Chip) -> Unit) {
    val view: TextView = TextView(ui.activity)
    var selected: Boolean = selected
        set(value) {
            field = value
            style()
        }

    init {
        view.text = label
        view.textSize = 14f
        view.gravity = Gravity.CENTER
        view.setPadding(ui.dp(14), ui.dp(9), ui.dp(14), ui.dp(9))
        ui.press(view)
        view.setOnClickListener { onTap(this) }
        style()
    }

    private fun style() {
        if (selected) {
            view.background = ui.accentBg(16)
            view.setTextColor(ui.dark)
        } else {
            view.background = ui.glass(16)
            view.setTextColor(ui.ink)
        }
    }
}

/** Ferramentas visuais: vidro (glassmorfismo), botões, animações e diálogos. Nenhuma regra do app aqui. */
class Ui(val activity: Activity) {
    val ink: Int = Color.parseColor("#F5F6FA")
    val dim: Int = Color.parseColor("#C2C6D4")
    val faint: Int = Color.parseColor("#9096AA")
    val accent: Int = Color.parseColor("#F5A9C8")
    val accent2: Int = Color.parseColor("#C9A7F5")
    val dark: Int = Color.parseColor("#14161C")
    /** Cada cor com um papel: rosa = ação e agora; âmbar = alerta; verde = no tempo; azul = dados do celular. */
    val warn: Int = Color.parseColor("#F3C27A")
    val ok: Int = Color.parseColor("#9FE0B8")
    val data: Int = Color.parseColor("#7A8DB8")

    /** Aparelho deitado? */
    fun landscape(): Boolean =
        activity.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    /** Margem de cima das telas: menor quando deitado. */
    fun top(): Int = if (landscape()) dp(12) else dp(34)

    fun dp(v: Int): Int = (v * activity.resources.displayMetrics.density + 0.5f).toInt()

    // ---------- vidro ----------
    fun glass(radiusDp: Int = 24, strong: Boolean = false): GradientDrawable {
        val top = if (strong) 0x4DFFFFFF else 0x33FFFFFF
        val bottom = if (strong) 0x26FFFFFF else 0x14FFFFFF
        val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(top, bottom))
        g.cornerRadius = dp(radiusDp).toFloat()
        g.setStroke(dp(1), 0x40FFFFFF)
        return g
    }

    fun accentBg(radiusDp: Int = 22): GradientDrawable {
        val g = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(accent, accent2))
        g.cornerRadius = dp(radiusDp).toFloat()
        return g
    }

    private fun dialogBg(): GradientDrawable {
        val g = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#F2262B3A"), Color.parseColor("#F21A1D28"))
        )
        g.cornerRadius = dp(28).toFloat()
        g.setStroke(dp(1), 0x40FFFFFF)
        return g
    }

    // ---------- blocos ----------
    /** Só 5 tamanhos de texto no app: detalhe, rótulo, normal, destaque e título. */
    fun scale(size: Float): Float = when {
        size <= 12f -> 11.5f
        size <= 13.5f -> 13f
        size <= 17f -> 15f
        size <= 22f -> 20f
        else -> 26f
    }

    /** Cabeçalho igual em todas as telas secundárias: "‹ Voltar" e o título. */
    fun header(title: String, onBack: () -> Unit): LinearLayout {
        val r = row()
        r.gravity = Gravity.CENTER_VERTICAL
        r.addView(iconButton(Icons(this).view("back", ink), size = 20, pad = 10) { onBack() }, lpWrap())
        val p = lp(weight = 1f)
        p.leftMargin = dp(12)
        r.addView(text(title, 20f, ink, true), p)
        return r
    }

    fun text(s: String, size: Float, color: Int = ink, bold: Boolean = false): TextView {
        val t = TextView(activity)
        t.text = s
        t.textSize = scale(size)
        t.setTextColor(color)
        if (bold) t.setTypeface(null, Typeface.BOLD)
        return t
    }

    fun column(): LinearLayout {
        val l = LinearLayout(activity)
        l.orientation = LinearLayout.VERTICAL
        return l
    }

    fun row(): LinearLayout {
        val l = LinearLayout(activity)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        return l
    }

    fun card(strong: Boolean = false, padDp: Int = 18): LinearLayout {
        val l = column()
        l.background = glass(24, strong)
        l.setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
        return l
    }

    /** Parâmetros de layout curtos. weight > 0 faz a largura ser repartida (largura 0). */
    fun lp(top: Int = 0, bottom: Int = 0, weight: Float = 0f, end: Int = 0): LinearLayout.LayoutParams {
        val p = if (weight > 0f) {
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight)
        } else {
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        p.topMargin = dp(top)
        p.bottomMargin = dp(bottom)
        p.marginEnd = dp(end)
        return p
    }

    fun lpWrap(top: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        p.topMargin = dp(top)
        return p
    }

    fun spacer(): View {
        val v = View(activity)
        v.layoutParams = LinearLayout.LayoutParams(0, 0, 1f)
        return v
    }

    fun pill(label: String, accent: Boolean = false, small: Boolean = false, onClick: () -> Unit): TextView {
        val t = TextView(activity)
        t.text = label
        t.gravity = Gravity.CENTER
        t.textSize = if (small) 13f else 15f
        if (small) t.setPadding(dp(14), dp(8), dp(14), dp(8)) else t.setPadding(dp(14), dp(13), dp(14), dp(13))
        if (accent) {
            t.background = accentBg(22)
            t.setTextColor(dark)
            t.setTypeface(null, Typeface.BOLD)
        } else {
            t.background = glass(22)
            t.setTextColor(ink)
        }
        press(t)
        t.setOnClickListener { onClick() }
        return t
    }

    /** Botão só com ícone (vidro ou destaque). O conteúdo é qualquer View. */
    fun iconButton(content: View, accent: Boolean = false, bare: Boolean = false, size: Int = 30, pad: Int = 8, onClick: () -> Unit): android.widget.FrameLayout {
        val f = android.widget.FrameLayout(activity)
        if (!bare) f.background = if (accent) accentBg(22) else glass(22)
        f.setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
        f.addView(content, android.widget.FrameLayout.LayoutParams(dp(size), dp(size), Gravity.CENTER))
        press(f)
        f.setOnClickListener { onClick() }
        return f
    }

    /** Lupa em traço simples. */
    fun lens(color: Int = ink): View = object : View(activity) {
        override fun onDraw(c: android.graphics.Canvas) {
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            p.style = android.graphics.Paint.Style.STROKE
            p.strokeWidth = width * 0.09f
            p.strokeCap = android.graphics.Paint.Cap.ROUND
            p.color = color
            val w = width.toFloat()
            c.drawCircle(w * 0.43f, w * 0.43f, w * 0.25f, p)
            c.drawLine(w * 0.62f, w * 0.62f, w * 0.84f, w * 0.84f, p)
        }
    }

    /** Lâmpada em traço simples, desenhada na hora (genérica, sem marca). */
    fun bulb(color: Int = ink): View = object : View(activity) {
        override fun onDraw(c: android.graphics.Canvas) {
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            p.style = android.graphics.Paint.Style.STROKE
            p.strokeWidth = width * 0.07f
            p.strokeCap = android.graphics.Paint.Cap.ROUND
            p.color = color
            val w = width.toFloat()
            val cx = w / 2f
            c.drawCircle(cx, w * 0.38f, w * 0.27f, p)
            c.drawLine(cx - w * 0.14f, w * 0.78f, cx + w * 0.14f, w * 0.78f, p)
            c.drawLine(cx - w * 0.10f, w * 0.90f, cx + w * 0.10f, w * 0.90f, p)
            c.drawLine(cx - w * 0.12f, w * 0.64f, cx - w * 0.12f, w * 0.78f, p)
            c.drawLine(cx + w * 0.12f, w * 0.64f, cx + w * 0.12f, w * 0.78f, p)
        }
    }

    fun chip(label: String, selected: Boolean, onTap: (Chip) -> Unit): Chip = Chip(this, label, selected, onTap)

    fun input(hint: String, initial: String = "", multiline: Boolean = false, onChange: (String) -> Unit = {}): EditText {
        val e = EditText(activity)
        e.hint = hint
        e.setHintTextColor(faint)
        e.setTextColor(ink)
        e.textSize = 16f
        e.background = glass(18)
        e.setPadding(dp(16), dp(12), dp(16), dp(12))
        if (multiline) {
            e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            e.minLines = 3
            e.gravity = Gravity.TOP
        } else {
            e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            e.setSingleLine(true)
        }
        e.setText(initial)
        e.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { onChange(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
        return e
    }

    /** Barra de progresso fina e silenciosa (sem cor de alerta). */
    fun bar(frac: Float, heightDp: Int = 8): LinearLayout {
        val f = if (frac < 0f) 0f else if (frac > 1f) 1f else frac
        val track = LinearLayout(activity)
        track.orientation = LinearLayout.HORIZONTAL
        val bg = GradientDrawable()
        bg.setColor(0x26FFFFFF)
        bg.cornerRadius = dp(heightDp).toFloat()
        track.background = bg
        track.weightSum = 1f
        val fill = View(activity)
        fill.background = accentBg(heightDp)
        track.addView(fill, LinearLayout.LayoutParams(0, dp(heightDp), f))
        val rest = View(activity)
        track.addView(rest, LinearLayout.LayoutParams(0, dp(heightDp), 1f - f))
        return track
    }

    // ---------- movimento ----------
    fun press(v: View) {
        v.setOnTouchListener { view, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN ->
                    view.animate().setStartDelay(0).scaleX(0.94f).scaleY(0.94f).setDuration(100).setInterpolator(DecelerateInterpolator()).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.animate().setStartDelay(0).scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(android.view.animation.OvershootInterpolator(3.2f)).start()
            }
            false
        }
    }

    /** Entrada em cascata: cada filho sobe e aparece com um pequeno atraso. */
    fun appear(parent: ViewGroup, startDelay: Long = 0L) {
        for (i in 0 until parent.childCount) {
            val c = parent.getChildAt(i)
            c.alpha = 0f
            c.translationY = dp(26).toFloat()
            c.scaleX = 0.95f
            c.scaleY = 0.95f
            c.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(startDelay + i * 45L)
                .setDuration(460)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.0f))
                .start()
        }
    }

    // ---------- diálogos de vidro ----------
    fun dialog(build: (LinearLayout, Dialog) -> Unit): Dialog {
        val d = Dialog(activity)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = column()
        box.background = dialogBg()
        box.setPadding(dp(22), dp(22), dp(22), dp(22))
        val wrap = FrameLayout(activity)
        wrap.setPadding(dp(20), 0, dp(20), 0)
        wrap.addView(box, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        d.setContentView(wrap)
        val w = d.window
        if (w != null) {
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            w.setDimAmount(0.5f)
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    val a = w.attributes
                    a.blurBehindRadius = 40
                    w.attributes = a
                } catch (e: Exception) { /* sem desfoque neste aparelho */ }
            }
        }
        build(box, d)
        box.scaleX = 0.9f
        box.scaleY = 0.9f
        box.alpha = 0f
        box.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(340).setInterpolator(android.view.animation.OvershootInterpolator(1.6f)).start()
        d.show()
        return d
    }

    fun listDialog(title: String, options: List<String>, onPick: (Int) -> Unit) {
        dialog { box, d ->
            box.addView(text(title, 20f, ink, true))
            val items = column()
            for (i in options.indices) {
                items.addView(pill(options[i]) { d.dismiss(); onPick(i) }, lp(top = 10))
            }
            if (options.size > 6) {
                val sv = android.widget.ScrollView(activity)
                sv.isVerticalScrollBarEnabled = false
                sv.addView(items, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                box.addView(sv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (activity.resources.displayMetrics.heightPixels * 0.55f).toInt()))
            } else {
                box.addView(items, lp())
            }
            box.addView(pill("Cancelar", small = true) { d.dismiss() }, lp(top = 14))
        }
    }

    fun confirmDialog(title: String, message: String, yes: String, onYes: () -> Unit) {
        dialog { box, d ->
            box.addView(text(title, 20f, ink, true))
            box.addView(text(message, 14f, dim), lp(top = 8))
            val r = row()
            r.addView(pill("Cancelar", small = true) { d.dismiss() }, lp(weight = 1f, end = 8))
            r.addView(pill(yes, accent = true, small = true) { d.dismiss(); onYes() }, lp(weight = 1f))
            box.addView(r, lp(top = 16))
        }
    }
}
