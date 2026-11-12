package com.gabriel.focotdah.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Roda pequena dos grupos, acima da roda dos apps: o grupo do meio é o escolhido.
 * Arraste para os lados ou toque num vizinho. É baixa de propósito: o foco são os apps.
 */
class GroupDial(context: Context, private val ui: Ui) : View(context), SwipeGuard {
    private var labels: List<String> = emptyList()
    private var onPick: (Int) -> Unit = {}
    private var pos = 0f
    private var sel = 0
    private var lastTick = 0
    private val d = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val pillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ui.accent
    }
    private val arcP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * d
        color = 0x33FFFFFF
    }
    private val box = RectF()
    private var anim: ValueAnimator? = null
    private var downX = 0f
    private var lastX = 0f
    private var dragging = false

    fun setLabels(list: List<String>, start: Int, pick: (Int) -> Unit) {
        labels = list
        onPick = pick
        sel = if (list.isEmpty()) 0 else start.coerceIn(0, list.size - 1)
        pos = sel.toFloat()
        lastTick = sel
        invalidate()
    }

    override fun blocks(rawX: Int, rawY: Int): Boolean = true

    /** Vai direto para um grupo (usado pela faixa lateral). */
    fun jumpTo(i: Int) {
        if (labels.isEmpty()) return
        anim?.cancel()
        val w = wrap(i)
        pos = w.toFloat()
        lastTick = w
        invalidate()
        if (w != sel) {
            sel = w
            onPick(w)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (88f * d).toInt())
    }

    private fun wrap(i: Int): Int {
        val n = labels.size
        return if (n == 0) 0 else ((i % n) + n) % n
    }

    private fun step(): Float = width / 3.1f

    override fun onDraw(c: Canvas) {
        val n = labels.size
        if (n == 0) return
        val cx = width / 2f
        val r = width * 1.2f
        val topY = 26f * d
        c.drawCircle(cx, topY + r, r, arcP)
        val near = pos.roundToInt()
        val lo = -min(2, (n - 1) / 2)
        val hi = min(2, n / 2)
        for (k in lo..hi) {
            val i = near + k
            val o = i - pos
            val dx = o * step()
            if (abs(dx) >= r) continue
            val y = topY + r - sqrt(r * r - dx * dx)
            val a = abs(o)
            val center = a < 0.5f
            tp.textSize = (if (center) 17f else 14f) * d
            tp.isFakeBoldText = center
            val label = labels[wrap(i)]
            val base = y - (tp.ascent() + tp.descent()) / 2f
            if (center) {
                val half = tp.measureText(label) / 2f + 16f * d
                box.set(cx + dx - half, y - 19f * d, cx + dx + half, y + 19f * d)
                c.drawRoundRect(box, 19f * d, 19f * d, pillP)
                tp.color = ui.dark
                tp.alpha = 255
            } else {
                tp.color = ui.ink
                tp.alpha = (255f * (1f - min(1f, a / 2.4f))).toInt()
            }
            c.drawText(label, cx + dx, base, tp)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (labels.isEmpty()) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                anim?.cancel()
                downX = e.x
                lastX = e.x
                dragging = false
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && abs(e.x - downX) > slop) dragging = true
                if (dragging) {
                    // arrastar anda o dobro do que se vê: dá para passar por vários grupos de uma vez
                    pos -= (e.x - lastX) / (step() * 0.45f)
                    lastX = e.x
                    val t = pos.roundToInt()
                    if (t != lastTick) {
                        lastTick = t
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) snapTo(pos.roundToInt())
                else snapTo((pos + (e.x - width / 2f) / step()).roundToInt())
            }
            MotionEvent.ACTION_CANCEL -> snapTo(pos.roundToInt())
        }
        return true
    }

    private fun snapTo(target: Int) {
        anim?.cancel()
        val a = ValueAnimator.ofFloat(pos, target.toFloat())
        a.duration = 180
        a.interpolator = DecelerateInterpolator()
        a.addUpdateListener {
            pos = it.animatedValue as Float
            invalidate()
        }
        a.addListener(object : AnimatorListenerAdapter() {
            private var cancelled = false
            override fun onAnimationCancel(animation: Animator) { cancelled = true }
            override fun onAnimationEnd(animation: Animator) {
                if (cancelled) return
                val w = wrap(target)
                pos = w.toFloat()
                lastTick = w
                invalidate()
                if (w != sel) {
                    sel = w
                    onPick(w)
                }
            }
        })
        anim = a
        a.start()
    }
}
