package com.initindia.ghostscroll

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

/**
 * Scrolly's glowing eyes, shown for a moment at the edge of the screen when he "pips"
 * between flights, to show he is still watching. Yellow and round normally, red and slanted
 * in Scary mode, big and friendly for Kids.
 */
class EyesView(context: Context, private val scary: Boolean, private val kids: Boolean) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val eye = if (scary) Color.rgb(255, 40, 40) else Color.rgb(255, 233, 138)
        val glowC = if (scary) Color.argb(170, 255, 0, 0) else Color.argb(140, 255, 220, 90)
        for (cx in floatArrayOf(w * 0.3f, w * 0.7f)) {
            glow.shader = RadialGradient(cx, h / 2, h * 0.9f, glowC, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, h / 2, h * 0.9f, glow)
        }
        glow.shader = null
        fill.color = eye
        val r = if (kids) h * 0.32f else h * 0.22f
        if (scary) {
            val left = android.graphics.Path().apply {
                moveTo(w * 0.18f, h * 0.3f); lineTo(w * 0.42f, h * 0.55f); lineTo(w * 0.2f, h * 0.7f); close()
            }
            val right = android.graphics.Path().apply {
                moveTo(w * 0.82f, h * 0.3f); lineTo(w * 0.58f, h * 0.55f); lineTo(w * 0.8f, h * 0.7f); close()
            }
            canvas.drawPath(left, fill)
            canvas.drawPath(right, fill)
        } else {
            for (cx in floatArrayOf(w * 0.3f, w * 0.7f)) {
                rect.set(cx - r * 0.8f, h / 2 - r * 1.2f, cx + r * 0.8f, h / 2 + r * 1.2f)
                canvas.drawOval(rect, fill)
            }
        }
    }
}
