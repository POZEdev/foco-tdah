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
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Roda dos grupos, acima da roda dos apps: o grupo do meio é o escolhido e ela dá a volta sem fim.
 * Embaixo, uma régua de risquinhos (maiores no centro) mostra que dá para arrastar; ela anda junto
 * com os grupos e ondula sob o dedo, como o zoom da câmera. Arraste, jogue com força ou toque num vizinho.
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
    private val tickP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val letterP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private var lastT = 0L
    private val box = RectF()
    private var anim: ValueAnimator? = null
    private var downX = 0f
    private var lastX = 0f
    private var dragging = false
    private var vt: VelocityTracker? = null
    private var touchX = -1f

    fun setLabels(list: List<String>, start: Int, pick: (Int) -> Unit) {
        labels = list
        onPick = pick
        sel = if (list.isEmpty()) 0 else start.coerceIn(0, list.size - 1)
        pos = sel.toFloat()
        lastTick = sel
        invalidate()
    }

    override fun blocks(rawX: Int, rawY: Int): Boolean = true

    /** Vai direto para um grupo. */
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
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (140f * d).toInt())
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
        for (k in -3..3) {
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

        // régua: anda junto com os grupos (5 risquinhos por grupo) e ondula sob o dedo
        val sp = step() / 5f
        val baseY = height - 26f * d
        val first = floor(pos * 5f - cx / sp).toInt() - 1
        val last = ceil(pos * 5f + cx / sp).toInt() + 1
        for (j in first..last) {
            val x = cx + (j - pos * 5f) * sp
            if (x < 2f * d || x > width - 2f * d) continue
            val near01 = (1f - abs(x - cx) / cx).coerceAtLeast(0f)
            var h = 4f * d + 20f * d * near01 * near01
            if (touchX >= 0f) {
                val q = (x - touchX) / (34f * d)
                h += 9f * d * exp(-q * q)
            }
            val major = ((j % 5) + 5) % 5 == 0
            tickP.strokeWidth = (if (major) 2f else 1.4f) * d
            tickP.color = ui.ink
            tickP.alpha = (255f * (0.22f + 0.6f * near01) * (if (major) 1f else 0.7f)).toInt()
            c.drawLine(x, baseY - h, x, baseY, tickP)
            // inicial do grupo embaixo de cada risco maior
            if (major) {
                val gi = wrap(Math.floorDiv(j, 5))
                val center = abs(x - cx) < sp * 2.5f
                letterP.textSize = (if (center) 14f else 12f) * d
                letterP.isFakeBoldText = center
                letterP.color = if (center) ui.accent else ui.ink
                letterP.alpha = if (center) 255 else (255f * (0.3f + 0.6f * near01)).toInt()
                c.drawText(labels[gi].take(1).uppercase(), x, height - 6f * d, letterP)
            }
        }
        tickP.color = ui.accent
        tickP.alpha = 255
        tickP.strokeWidth = 3f * d
        c.drawLine(cx, baseY - 28f * d, cx, baseY, tickP)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (labels.isEmpty()) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                anim?.cancel()
                downX = e.x
                lastX = e.x
                lastT = e.eventTime
                dragging = false
                touchX = e.x
                vt?.recycle()
                vt = VelocityTracker.obtain()
                vt?.addMovement(e)
                parent?.requestDisallowInterceptTouchEvent(true)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                vt?.addMovement(e)
                touchX = e.x
                if (!dragging && abs(e.x - downX) > slop) dragging = true
                if (dragging) {
                    // movimento progressivo e calmo: devagar o dedo anda mais que a roda (dá para parar em 1 ou 2 grupos); rápido acelera pouco
                    val dx = e.x - lastX
                    val dt = (e.eventTime - lastT).coerceAtLeast(1L)
                    val speed = abs(dx) / dt / d
                    val gain = 0.6f + (speed / 1.2f).coerceAtMost(1.2f)
                    pos -= dx / step() * gain
                    lastX = e.x
                    lastT = e.eventTime
                    val t = pos.roundToInt()
                    if (t != lastTick) {
                        lastTick = t
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                }
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                vt?.addMovement(e)
                vt?.computeCurrentVelocity(1000)
                val vx = vt?.xVelocity ?: 0f
                vt?.recycle()
                vt = null
                touchX = -1f
                if (dragging) {
                    // jogou com força: continua girando um pouco antes de parar
                    val fling = (-vx / (step() * 0.45f) * 0.25f).coerceIn(-2f, 2f)
                    snapTo((pos + fling).roundToInt(), if (abs(fling) > 0.6f) 420L else 180L)
                } else {
                    snapTo((pos + (e.x - width / 2f) / step()).roundToInt(), 180L)
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                vt?.recycle()
                vt = null
                touchX = -1f
                snapTo(pos.roundToInt(), 180L)
            }
        }
        return true
    }

    private fun snapTo(target: Int, duration: Long) {
        anim?.cancel()
        val a = ValueAnimator.ofFloat(pos, target.toFloat())
        a.duration = duration
        a.interpolator = DecelerateInterpolator()
        a.addUpdateListener {
            pos = it.animatedValue as Float
            val t = pos.roundToInt()
            if (t != lastTick) {
                lastTick = t
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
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
