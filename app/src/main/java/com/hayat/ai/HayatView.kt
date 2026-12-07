package com.hayat.ai

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class HayatView(ctx: Context) : View(ctx) {
    private val bmp: Bitmap = BitmapFactory.decodeResource(resources, R.drawable.girl)
    private val cols = 12
    private val rows = 16
    private val verts = FloatArray((cols + 1) * (rows + 1) * 2)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val twoPi = (2.0 * Math.PI).toFloat()
    private var t = 0f
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 4000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            t = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        anim.start()
    }

    override fun onDetachedFromWindow() {
        anim.cancel()
        super.onDetachedFromWindow()
    }

    private fun wy(v: Float): Float = when {
        v < 0.12f -> 0.15f
        v < 0.4f -> 0.15f + (v - 0.12f) / 0.28f * 0.85f
        v < 0.6f -> 1f - (v - 0.4f) / 0.2f
        else -> 0f
    }

    override fun onDraw(c: Canvas) {
        val s = min(width.toFloat() / bmp.width, height.toFloat() / bmp.height)
        val dw = bmp.width * s
        val dh = bmp.height * s
        val left = (width - dw) / 2f
        val top = (height - dh) / 2f
        val amp = 6f * resources.displayMetrics.density
        val gust = 0.75f + 0.25f * sin(twoPi * t)
        var k = 0
        for (j in 0..rows) {
            val v = j.toFloat() / rows
            for (i in 0..cols) {
                val u = i.toFloat() / cols
                val wx = ((abs(u - 0.40f) - 0.04f) / 0.12f).coerceIn(0f, 1f)
                val w = wx * wy(v)
                val ph = twoPi * (t * 2f - v * 1.5f - u * 0.6f)
                val dx = amp * w * gust * (0.8f * sin(ph) + 0.4f * sin(twoPi * t))
                val dy = amp * 0.3f * w * cos(ph)
                verts[k++] = left + u * dw + dx
                verts[k++] = top + v * dh + dy
            }
        }
        c.drawBitmapMesh(bmp, cols, rows, verts, 0, null, 0, paint)
    }
}

class RingView(ctx: Context, private val color: Int, private val mode: Int) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(cx, cy) - 6f * d
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        p.color = color
        p.shader = null
        when (mode) {
            0 -> {
                p.strokeWidth = 3f * d
                p.pathEffect = null
                for (a in 0 until 4) c.drawArc(rect, a * 90f + 10f, 55f, false, p)
            }
            1 -> {
                p.strokeWidth = 1.5f * d
                p.pathEffect = DashPathEffect(floatArrayOf(4f * d, 8f * d), 0f)
                c.drawCircle(cx, cy, r, p)
            }
            3 -> {
                p.strokeWidth = 5f * d
                p.pathEffect = null
                p.shader = SweepGradient(
                    cx, cy,
                    intArrayOf(0xFFF472B6.toInt(), 0xFF8B5CF6.toInt(), 0xFF60A5FA.toInt(), 0xFFF472B6.toInt()),
                    null
                )
                c.drawCircle(cx, cy, r, p)
            }
            else -> {
                p.strokeWidth = 5f * d
                p.pathEffect = null
                for (a in 0 until 3) c.drawArc(rect, a * 120f + 20f, 25f, false, p)
            }
        }
    }
}
