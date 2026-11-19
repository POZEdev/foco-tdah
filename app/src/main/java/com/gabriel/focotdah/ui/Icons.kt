package com.gabriel.focotdah.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** Ícones próprios do Foco: traço fino, pontas redondas, desenhados na hora (sem imagens, sem marcas). */
class Icons(private val ui: Ui) {

    fun view(kind: String, color: Int): View = object : View(ui.activity) {
        override fun onDraw(c: Canvas) {
            val s = width / 24f
            c.save()
            c.scale(s, s)
            draw(c, kind, color)
            c.restore()
        }
    }

    private fun stroke(color: Int, w: Float = 1.7f): Paint {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = w
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        p.color = color
        return p
    }

    private fun fill(color: Int): Paint {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.FILL
        p.color = color
        return p
    }

    private fun draw(c: Canvas, kind: String, color: Int) {
        val st = stroke(color)
        when (kind) {
            "home" -> {
                val p = Path()
                p.moveTo(4f, 11f); p.lineTo(12f, 4.5f); p.lineTo(20f, 11f); p.lineTo(20f, 19.5f)
                p.lineTo(14.5f, 19.5f); p.lineTo(14.5f, 13.5f); p.lineTo(9.5f, 13.5f); p.lineTo(9.5f, 19.5f)
                p.lineTo(4f, 19.5f); p.close()
                c.drawPath(p, st)
            }
            "bulb" -> {
                c.drawCircle(12f, 9.5f, 6.2f, st)
                c.drawLine(9f, 18.2f, 15f, 18.2f, st)
                c.drawLine(10.2f, 21f, 13.8f, 21f, st)
                c.drawLine(9.4f, 14.6f, 9.4f, 18.2f, st)
                c.drawLine(14.6f, 14.6f, 14.6f, 18.2f, st)
            }
            "apps" -> {
                val r = RectF()
                for (x in floatArrayOf(4f, 13.5f)) for (y in floatArrayOf(4f, 13.5f)) {
                    r.set(x, y, x + 6.5f, y + 6.5f)
                    c.drawRoundRect(r, 2f, 2f, st)
                }
            }
            "more" -> {
                val f = fill(color)
                c.drawCircle(6f, 12f, 1.6f, f); c.drawCircle(12f, 12f, 1.6f, f); c.drawCircle(18f, 12f, 1.6f, f)
            }
            "star" -> {
                val p = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 9f else 4.1f
                    val a = Math.toRadians((-90 + i * 36).toDouble())
                    val x = 12f + (r * Math.cos(a)).toFloat()
                    val y = 12.6f + (r * Math.sin(a)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                c.drawPath(p, st)
            }
            "baby" -> {
                c.drawCircle(12f, 11.5f, 6.3f, st)
                val f = fill(color)
                c.drawCircle(9.6f, 10.6f, 0.9f, f); c.drawCircle(14.4f, 10.6f, 0.9f, f)
                val r = RectF(9.6f, 10.6f, 14.4f, 15.2f)
                c.drawArc(r, 20f, 140f, false, st)
                val curl = Path()
                curl.moveTo(12f, 5.4f); curl.quadTo(12.6f, 3.4f, 14.6f, 3.8f)
                c.drawPath(curl, st)
            }
            "sparkle" -> {
                val p = Path()
                p.moveTo(12f, 2f)
                p.rCubicTo(0.7f, 5.2f, 4.8f, 9.3f, 10f, 10f)
                p.rCubicTo(-5.2f, 0.7f, -9.3f, 4.8f, -10f, 10f)
                p.rCubicTo(-0.7f, -5.2f, -4.8f, -9.3f, -10f, -10f)
                p.rCubicTo(5.2f, -0.7f, 9.3f, -4.8f, 10f, -10f)
                p.close()
                c.drawPath(p, fill(color))
            }
            "wheel" -> {
                c.drawCircle(12f, 12f, 8f, st)
                val f = fill(color)
                c.drawCircle(12f, 4f, 1.7f, f); c.drawCircle(19f, 14f, 1.7f, f); c.drawCircle(6f, 16f, 1.7f, f)
            }
            "list" -> {
                c.drawLine(5f, 7f, 19f, 7f, st); c.drawLine(5f, 12f, 19f, 12f, st); c.drawLine(5f, 17f, 14f, 17f, st)
            }
            "lens" -> {
                c.drawCircle(11f, 11f, 6.5f, st)
                c.drawLine(16f, 16f, 20.5f, 20.5f, st)
            }
            "plus" -> {
                c.drawLine(12f, 5f, 12f, 19f, st); c.drawLine(5f, 12f, 19f, 12f, st)
            }
            "check" -> {
                val p = Path()
                p.moveTo(5f, 12.5f); p.lineTo(10f, 17.5f); p.lineTo(19f, 7f)
                c.drawPath(p, st)
            }
            "back" -> {
                val p = Path()
                p.moveTo(14.5f, 5.5f); p.lineTo(8f, 12f); p.lineTo(14.5f, 18.5f)
                c.drawPath(p, st)
            }
            "close" -> {
                c.drawLine(6f, 6f, 18f, 18f, st); c.drawLine(18f, 6f, 6f, 18f, st)
            }
            "gear" -> {
                c.drawCircle(12f, 12f, 3.2f, st)
                c.drawCircle(12f, 12f, 7f, st)
                for (k in 0 until 8) {
                    val a = Math.toRadians(k * 45.0)
                    val cs = Math.cos(a).toFloat()
                    val sn = Math.sin(a).toFloat()
                    c.drawLine(12f + 7f * cs, 12f + 7f * sn, 12f + 9.6f * cs, 12f + 9.6f * sn, st)
                }
            }
            "heart" -> {
                val p = Path()
                p.moveTo(12f, 20f)
                p.cubicTo(5f, 15f, 3f, 11f, 3f, 8.5f)
                p.cubicTo(3f, 6f, 5f, 4.5f, 7.2f, 4.5f)
                p.cubicTo(9.2f, 4.5f, 11f, 5.8f, 12f, 7.6f)
                p.cubicTo(13f, 5.8f, 14.8f, 4.5f, 16.8f, 4.5f)
                p.cubicTo(19f, 4.5f, 21f, 6f, 21f, 8.5f)
                p.cubicTo(21f, 11f, 19f, 15f, 12f, 20f)
                p.close()
                c.drawPath(p, st)
            }
            "drop" -> {
                val p = Path()
                p.moveTo(12f, 3.5f)
                p.cubicTo(12f, 3.5f, 5.5f, 10.5f, 5.5f, 14.5f)
                p.cubicTo(5.5f, 18.5f, 8.4f, 21f, 12f, 21f)
                p.cubicTo(15.6f, 21f, 18.5f, 18.5f, 18.5f, 14.5f)
                p.cubicTo(18.5f, 10.5f, 12f, 3.5f, 12f, 3.5f)
                p.close()
                c.drawPath(p, st)
            }
            "book" -> {
                val a = Path()
                a.moveTo(12f, 6.5f); a.lineTo(5f, 5f); a.lineTo(5f, 18f); a.lineTo(12f, 19.5f); a.close()
                c.drawPath(a, st)
                val b = Path()
                b.moveTo(12f, 6.5f); b.lineTo(19f, 5f); b.lineTo(19f, 18f); b.lineTo(12f, 19.5f); b.close()
                c.drawPath(b, st)
            }
            "close" -> {
                c.drawLine(6.5f, 6.5f, 17.5f, 17.5f, st)
                c.drawLine(17.5f, 6.5f, 6.5f, 17.5f, st)
            }
            "plus" -> {
                c.drawLine(12f, 5.5f, 12f, 18.5f, st)
                c.drawLine(5.5f, 12f, 18.5f, 12f, st)
            }
            "tasks" -> {
                c.drawLine(10f, 7f, 19f, 7f, st); c.drawLine(10f, 12f, 19f, 12f, st); c.drawLine(10f, 17f, 19f, 17f, st)
                val a = Path()
                a.moveTo(4.5f, 7f); a.lineTo(6f, 8.5f); a.lineTo(8f, 5.8f)
                c.drawPath(a, st)
                c.drawCircle(6f, 12f, 1.2f, st); c.drawCircle(6f, 17f, 1.2f, st)
            }
        }
    }
}
