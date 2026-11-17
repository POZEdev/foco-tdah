package com.gabriel.focotdah.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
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

/** Área que não deve trocar de tela ao deslizar. */
interface SwipeGuard {
    fun blocks(rawX: Int, rawY: Int): Boolean
}

class WheelItem(
    val label: String,
    val sub: String,
    val icon: Drawable?,
    val onOpen: () -> Unit,
    val onMenu: () -> Unit = {}
)

/**
 * Roda de apps: os itens ficam em um anel; ao girar no sentido horário o item do topo
 * cresce e aparece no centro, enquanto os demais ficam menores.
 */
class WheelView(context: Context, private val ui: Ui, private val gray: Boolean) : View(context), SwipeGuard {
    private var items: List<WheelItem> = emptyList()
    private var pos = 0f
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
    private var longFired = false
    private val longRun = Runnable {
        if (!moved && items.isNotEmpty() && inCenter(downX, downY) && !groupRect.contains(downX, downY)) {
            longFired = true
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            items[pos.roundToInt().coerceIn(0, items.size - 1)].onMenu()
        }
    }

    private var nameCache: Pair<String, StaticLayout>? = null

    // ---------- grupo no centro da roda: ‹ Bancos › ----------
    private var groupLabel = ""
    private var groupIndex = 0
    private var groupCount = 0
    private val groupRect = RectF()
    private var groupY = 0f
    private var gDown = false
    private var gx = 0f
    private var gy = 0f

    /** Quem usa a roda recebe -1 (grupo anterior), 1 (próximo) ou 0 (abrir a lista de grupos). */
    var onGroup: (Int) -> Unit = {}

    private val grpP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ui.ink
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val arrowP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ui.faint
        textAlign = Paint.Align.CENTER
    }
    private val selDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFF5A9C8.toInt()
    }

    /** [count] = 0 esconde o seletor (busca, ou tela deitada). */
    fun setGroup(label: String, index: Int, count: Int) {
        groupLabel = label
        groupIndex = index
        groupCount = count
        invalidate()
    }

    private fun drawGroup(c: Canvas, y: Float) {
        if (groupCount <= 0) {
            groupRect.setEmpty()
            return
        }
        val s = k().coerceAtLeast(0.8f)
        grpP.textSize = 20f * d * s
        arrowP.textSize = 26f * d * s
        val label = TextUtils.ellipsize(groupLabel, grpP, radius() * 0.8f, TextUtils.TruncateAt.END).toString()
        c.drawText(label, cx(), y, grpP)
        val half = grpP.measureText(label) / 2f + 20f * d
        if (groupIndex > 0) c.drawText("‹", cx() - half, y + 3f * d, arrowP)
        if (groupIndex < groupCount - 1) c.drawText("›", cx() + half, y + 3f * d, arrowP)
        if (groupCount in 2..14) {
            val gap = 10f * d
            val x0 = cx() - gap * (groupCount - 1) / 2f
            for (i in 0 until groupCount) {
                val on = i == groupIndex
                c.drawCircle(x0 + gap * i, y + 18f * d, (if (on) 3f else 2f) * d, if (on) selDot else dot)
            }
        }
        groupY = y
        groupRect.set(0f, y - 36f * d, width.toFloat(), height.toFloat())
    }

    /** Espaço entre os itens do anel: o bastante para os ícones não se sobreporem. */
    private fun step(): Float {
        val r = radius()
        if (r <= 0f) return 15f
        val deg = Math.toDegrees((1.25 * 44.0 * d / r)).toFloat()
        return deg.coerceIn(14f, 32f)
    }

    fun currentIndex(): Int = pos.roundToInt()

    override fun blocks(rawX: Int, rawY: Int): Boolean {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        val lx = rawX - loc[0].toFloat()
        val ly = rawY - loc[1].toFloat()
        return inRing(lx, ly) || (groupCount > 0 && groupRect.contains(lx, ly))
    }

    private fun inRing(x: Float, y: Float): Boolean {
        val dx = x - cx()
        val dy = y - cy()
        return sqrt(dx * dx + dy * dy) <= radius() + 40f * d
    }

    private fun inCenter(x: Float, y: Float): Boolean {
        val dx = x - cx()
        val dy = y - cy()
        return sqrt(dx * dx + dy * dy) < radius() * 0.7f
    }

    fun setItems(list: List<WheelItem>, start: Int = 0) {
        anim?.cancel()
        items = list
        pos = if (list.isEmpty()) 0f else start.coerceIn(0, list.size - 1).toFloat()
        lastIndex = -1
        nameCache = null
        invalidate()
    }

    private fun cx() = width / 2f
    private fun cy() = height / 2f
    private fun radius() = min(width, height) / 2f - 34f * d

    /** Escala do conteúdo: quando a roda fica pequena (teclado aberto, tela deitada) tudo encolhe junto. */
    private fun k(): Float = (radius() / (130f * d)).coerceIn(0.45f, 1f)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        nameCache = null
    }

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
        return (30f + 14f * f) * d * k()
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
            drawGroup(c, (cy() + radius() + 56f * d).coerceAtMost(height - 44f * d))
            return
        }
        val r = radius()
        c.drawCircle(cx(), cy(), r, ring)

        val st = step()
        val maxOff = 180f / st
        val first = max(0, (pos - maxOff).toInt())
        val last = min(items.size - 1, (pos + maxOff).toInt() + 1)
        for (i in first..last) {
            val off = i - pos
            if (abs(off) >= maxOff) continue
            val deg = -90.0 + off * st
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
        val s = k()
        val big = 64f * d * s
        drawIcon(c, cur, cx(), cy() - 50f * d * s, big, true, 1f)

        nameP.textSize = 22f * d * s
        subP.textSize = 13f * d * s.coerceAtLeast(0.85f)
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
        c.translate(cx() - w / 2f, cy() - 6f * d * s)
        nl.second.draw(c)
        c.restore()
        subP.textAlign = Paint.Align.CENTER
        c.drawText(cur.sub, cx(), cy() + 6f * d * s + nl.second.height + 14f * d, subP)
        val subBase = cy() + 6f * d * s + nl.second.height + 14f * d
        if (s > 0.8f) c.drawText("toque para abrir · segure para ajustar", cx(), subBase + 22f * d, subP)
        // o grupo fica no espaço livre embaixo da roda; deslizar de lado troca de grupo
        drawGroup(c, (cy() + r + 56f * d).coerceAtMost(height - 44f * d))
    }

    private fun groupTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gDown = true
                gx = e.x
                gy = e.y
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_UP -> {
                gDown = false
                val dx = e.x - gx
                val dy = e.y - gy
                if (abs(dx) > 40f * d && abs(dx) > abs(dy)) {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onGroup(if (dx < 0) 1 else -1)
                } else if (abs(dx) < slop && abs(dy) < slop) tap(e.x, e.y)
            }
            MotionEvent.ACTION_CANCEL -> gDown = false
        }
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (gDown || (e.actionMasked == MotionEvent.ACTION_DOWN && groupCount > 0 && groupRect.contains(e.x, e.y))) return groupTouch(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!inRing(e.x, e.y)) return false
                parent?.requestDisallowInterceptTouchEvent(true)
                longFired = false
                removeCallbacks(longRun)
                postDelayed(longRun, ViewConfiguration.getLongPressTimeout().toLong())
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
                if (!moved && sqrt(dx * dx + dy * dy) > slop) { moved = true; removeCallbacks(longRun) }
                if (moved) {
                    val a = angleOf(e.x, e.y)
                    var delta = a - lastAngle
                    if (delta > 180f) delta -= 360f
                    if (delta < -180f) delta += 360f
                    val dt = max(1L, e.eventTime - lastT)
                    velocity = 0.6f * velocity + 0.4f * (delta / dt)
                    lastAngle = a
                    lastT = e.eventTime
                    setPos(pos - delta / step())
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longRun)
                if (longFired) return true
                if (!moved) {
                    tap(e.x, e.y)
                } else {
                    val target = pos - velocity * 260f / step()
                    animateTo(target, 520)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longRun)
                animateTo(pos, 200)
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    private fun tap(x: Float, y: Float) {
        if (groupCount > 0 && groupRect.contains(x, y) && abs(y - groupY) < 34f * d) {
            val third = groupRect.width() / 3f
            onGroup(if (x < groupRect.left + third) -1 else if (x > groupRect.right - third) 1 else 0)
            return
        }
        if (items.isEmpty()) return
        val idx = pos.roundToInt().coerceIn(0, items.size - 1)
        if (inCenter(x, y)) {
            items[idx].onOpen()
            return
        }
        val r = radius()
        val st = step()
        for (i in items.indices) {
            val off = i - pos
            if (abs(off) >= 4f) continue
            val rad = Math.toRadians(-90.0 + off * st)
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
