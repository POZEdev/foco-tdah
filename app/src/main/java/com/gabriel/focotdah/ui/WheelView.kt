package com.gabriel.focotdah.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class WheelItem(val label: String, val sub: String, val icon: Drawable?, val onOpen: () -> Unit)

/**
 * Roda de apps: os itens ficam em um anel; ao girar no sentido horário o item do topo
 * cresce e aparece no centro, enquanto os demais ficam menores.
 */
class WheelView(context: Context, private val ui: Ui, private val gray: Boolean) : View(context) {
    private var items: List<WheelItem> = emptyList()
    private var pos = 0f
    private val step = 15f
    private val d = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * d
        color = 0x33FFFFFF
    }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x33F5A9C8
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x55FFFFFF
    }
    private val letter = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ui.ink
        textAlign = Paint.Align.CENTER
    }
    private val nameP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ui.ink
        textSize = 22f * d
        isFakeBoldText = true
    }
    private val subP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ui.faint
        textSize = 13f * d
    }
    private val grayFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })

    private var anim: ValueAnimator? = null
    private var lastAngle = 0f
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var velocity = 0f
    private var lastT = 0L
    private var lastIndex = -1

    private var nameCache: Pair<String, StaticLayout>? = null

    fun setItems(list: List<WheelItem>) {
        anim?.cancel()
        items = list
        pos = 0f
        lastIndex = -1
        nameCache = null
        invalidate()
    }

    private fun cx() = width / 2f
    private fun cy() = height / 2f
    private fun radius() = min(width, height) / 2f - 34f * d

    private fun clampPos(p: Float): Float = if (items.isEmpty()) 0f else max(0f, min(p, (items.size - 1).toFloat()))

    private fun angleOf(x: Float, y: Float): Float =
        Math.toDegrees(atan2((y - cy()).toDouble(), (x - cx()).toDouble())).toFloat()

    private fun setPos(p: Float) {
        pos = clampPos(p)
        val idx = pos.roundToInt()
        if (idx != lastIndex) {
            if (lastIndex != -1) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            lastIndex = idx
        }
        invalidate()
    }

    private fun animateTo(target: Float, ms: Long) {
        anim?.cancel()
        val to = clampPos(target.roundToInt().toFloat())
        val a = ValueAnimator.ofFloat(pos, to)
        a.duration = ms
        a.interpolator = DecelerateInterpolator()
        a.addUpdateListener { setPos(it.animatedValue as Float) }
        anim = a
        a.start()
    }

    private fun itemSize(offset: Float): Float {
        val f = max(0f, 1f - abs(offset) / 4f)
        return (30f + 14f * f) * d
    }

    private fun drawIcon(c: Canvas, it: WheelItem, x: Float, y: Float, size: Float, focused: Boolean, alpha: Float) {
        val ic = it.icon
        if (ic == null) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = 0x44FFFFFF
            c.drawCircle(x, y, size / 2f, p)
            letter.textSize = size * 0.45f
            c.drawText(it.label.take(1).uppercase(), x, y + size * 0.16f, letter)
            return
        }
        val half = (size / 2f).toInt()
        ic.setBounds((x - half).toInt(), (y - half).toInt(), (x + half).toInt(), (y + half).toInt())
        ic.colorFilter = if (gray && !focused) grayFilter else null
        ic.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        ic.draw(c)
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        if (items.isEmpty()) {
            subP.textAlign = Paint.Align.CENTER
            c.drawText("Nenhum app neste grupo.", cx(), cy(), subP)
            return
        }
        val r = radius()
        c.drawCircle(cx(), cy(), r, ring)

        val first = max(0, (pos - 11f).toInt())
        val last = min(items.size - 1, (pos + 11f).toInt() + 1)
        for (i in first..last) {
            val off = i - pos
            if (abs(off) >= 12f) continue
            val deg = -90.0 + off * step
            val rad = Math.toRadians(deg)
            val x = cx() + (r * cos(rad)).toFloat()
            val y = cy() + (r * sin(rad)).toFloat()
            val size = itemSize(off)
            val f = max(0f, 1f - abs(off) / 4f)
            if (abs(off) < 0.5f) c.drawCircle(x, y, size * 0.75f, halo)
            if (abs(off) > 4f) {
                c.drawCircle(x, y, 2.5f * d, dot)
            } else {
                drawIcon(c, items[i], x, y, size, abs(off) < 0.5f, 0.45f + 0.55f * f)
            }
        }

        val cur = items[pos.roundToInt().coerceIn(0, items.size - 1)]
        val big = 64f * d
        drawIcon(c, cur, cx(), cy() - 50f * d, big, true, 1f)

        val w = (r * 1.35f).toInt()
        var nl = nameCache
        if (nl == null || nl.first != cur.label) {
            val layout = StaticLayout.Builder.obtain(cur.label, 0, cur.label.length, nameP, w)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            nl = Pair(cur.label, layout)
            nameCache = nl
        }
        c.save()
        c.translate(cx() - w / 2f, cy() - 6f * d)
        nl.second.draw(c)
        c.restore()
        subP.textAlign = Paint.Align.CENTER
        c.drawText(cur.sub, cx(), cy() + 6f * d + nl.second.height + 14f * d, subP)
        c.drawText("toque para abrir", cx(), cy() + 6f * d + nl.second.height + 36f * d, subP)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                anim?.cancel()
                downX = e.x
                downY = e.y
                lastAngle = angleOf(e.x, e.y)
                moved = false
                velocity = 0f
                lastT = e.eventTime
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.x - downX
                val dy = e.y - downY
                if (!moved && sqrt(dx * dx + dy * dy) > slop) moved = true
                if (moved) {
                    val a = angleOf(e.x, e.y)
                    var delta = a - lastAngle
                    if (delta > 180f) delta -= 360f
                    if (delta < -180f) delta += 360f
                    val dt = max(1L, e.eventTime - lastT)
                    velocity = 0.6f * velocity + 0.4f * (delta / dt)
                    lastAngle = a
                    lastT = e.eventTime
                    setPos(pos - delta / step)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!moved) {
                    tap(e.x, e.y)
                } else {
                    val target = pos - velocity * 260f / step
                    animateTo(target, 520)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                animateTo(pos, 200)
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    private fun tap(x: Float, y: Float) {
        if (items.isEmpty()) return
        val idx = pos.roundToInt().coerceIn(0, items.size - 1)
        val dxc = x - cx()
        val dyc = y - cy()
        if (sqrt(dxc * dxc + dyc * dyc) < radius() * 0.7f) {
            items[idx].onOpen()
            return
        }
        val r = radius()
        for (i in items.indices) {
            val off = i - pos
            if (abs(off) >= 4f) continue
            val rad = Math.toRadians(-90.0 + off * step)
            val ix = cx() + (r * cos(rad)).toFloat()
            val iy = cy() + (r * sin(rad)).toFloat()
            val hit = itemSize(off) * 0.8f
            if (abs(x - ix) < hit && abs(y - iy) < hit) {
                if (i == idx) items[i].onOpen() else animateTo(i.toFloat(), 260)
                return
            }
        }
    }
}
