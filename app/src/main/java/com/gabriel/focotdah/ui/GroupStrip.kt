package com.gabriel.focotdah.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.text.TextPaint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/**
 * Faixa vertical à esquerda da roda: arraste o dedo de cima para baixo e passe por todos os
 * grupos, um por um (como a barra de letras dos contatos). Mostra o nome do grupo enquanto arrasta.
 */
class GroupStrip(context: Context, private val ui: Ui) : View(context), SwipeGuard {
    private var count = 0
    private var current = 0
    private var labels: List<String> = emptyList()
    private var onPick: (Int) -> Unit = {}
    private var dragging = false
    private val d = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2f * d
        strokeCap = Paint.Cap.ROUND
        color = 0x33FFFFFF
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF }
    private val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ui.accent }
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ui.ink
        textSize = 15f * d
        isFakeBoldText = true
    }

    fun setGroups(names: List<String>, start: Int, pick: (Int) -> Unit) {
        labels = names
        count = names.size
        current = start
        onPick = pick
        invalidate()
    }

    fun setCurrent(i: Int) {
        current = i
        invalidate()
    }

    override fun blocks(rawX: Int, rawY: Int): Boolean = true

    /** Fina quando parada (não atrapalha a roda); larga enquanto arrasta, para caber o nome do grupo. */
    private fun widen(wide: Boolean) {
        val lp = layoutParams ?: return
        lp.width = ((if (wide) 220 else 40) * d).toInt()
        layoutParams = lp
    }

    private fun top() = 16f * d
    private fun bottom() = height - 16f * d
    private fun yOf(i: Int): Float = if (count <= 1) top() else top() + (bottom() - top()) * i / (count - 1f)

    override fun onDraw(c: Canvas) {
        if (count == 0) return
        val x = 14f * d
        c.drawLine(x, top(), x, bottom(), line)
        for (i in 0 until count) c.drawCircle(x, yOf(i), if (i == current) 6f * d else 3f * d, if (i == current) on else dot)
        if (dragging && current in labels.indices) {
            c.drawText(labels[current], x + 14f * d, yOf(current) + 5f * d, tp)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (count == 0) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (!dragging) widen(true)
                dragging = true
                parent?.requestDisallowInterceptTouchEvent(true)
                val f = ((e.y - top()) / (bottom() - top())).coerceIn(0f, 1f)
                val i = Math.round(f * (count - 1))
                if (i != current) {
                    current = i
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onPick(i)
                }
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                widen(false)
                invalidate()
            }
        }
        return true
    }
}
