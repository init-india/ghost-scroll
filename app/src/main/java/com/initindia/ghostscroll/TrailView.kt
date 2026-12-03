package com.initindia.ghostscroll

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import kotlin.random.Random

/**
 * The fire exhaust behind Scrolly and the see-through message that trails out of it.
 * Lives in the not-touchable layer, so it never gets in the way of taps.
 */
class TrailView(context: Context) : View(context) {

    private data class P(val x: Float, val y: Float, val t: Long)

    private val pts = ArrayList<P>()
    private var message = ""
    private var fadeStart = 0L
    private var active = false

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    private val flame = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val smoke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 22f, resources.displayMetrics)
    }

    fun start(msg: String) {
        pts.clear()
        message = msg
        fadeStart = 0L
        active = true
        invalidate()
    }

    fun add(x: Float, y: Float) {
        pts.add(P(x, y, SystemClock.uptimeMillis()))
        invalidate()
    }

    fun end() {
        active = false
        fadeStart = SystemClock.uptimeMillis()
        postInvalidateOnAnimation()
    }

    fun clear() {
        pts.clear()
        active = false
        fadeStart = 0L
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (pts.size < 2) return
        val now = SystemClock.uptimeMillis()
        val fade = if (fadeStart > 0L) (1f - (now - fadeStart) / 2500f).coerceAtLeast(0f) else 1f
        if (fade <= 0f) {
            pts.clear()
            return
        }

        // path behind the tail, oldest → newest, written left-to-right so text is never upside down
        val behind = pts.filter { now - it.t > 90 || !active }
        if (behind.size >= 2) {
            val ordered = if (behind.last().x < behind.first().x) behind.reversed() else behind
            val path = Path()
            path.moveTo(ordered[0].x, ordered[0].y)
            for (i in 1 until ordered.size) path.lineTo(ordered[i].x, ordered[i].y)

            // faint smoke ribbon
            smoke.strokeWidth = dp(30f)
            smoke.color = Color.argb((38 * fade).toInt(), 120, 120, 130)
            canvas.drawPath(path, smoke)

            // see-through message, pinned to the middle of the screen so it is
            // "written" by the exhaust as Scrolly passes and stays there while it fades
            words.color = Color.argb((175 * fade).toInt(), 255, 255, 255)
            words.setShadowLayer(dp(3f), 0f, 0f, Color.argb((160 * fade).toInt(), 0, 0, 0))
            val centerX = width / 2f
            var dist = 0f
            var atCenter = -1f
            for (i in 1 until ordered.size) {
                val a = ordered[i - 1]
                val b = ordered[i]
                val seg = kotlin.math.hypot(b.x - a.x, b.y - a.y)
                if (atCenter < 0f && b.x >= centerX) {
                    val frac = if (b.x == a.x) 0f else ((centerX - a.x) / (b.x - a.x)).coerceIn(0f, 1f)
                    atCenter = dist + seg * frac
                }
                dist += seg
            }
            if (atCenter >= 0f) {
                val textW = words.measureText(message)
                val offset = (atCenter - textW / 2f).coerceAtLeast(0f)
                canvas.drawTextOnPath(message, path, offset, dp(8f), words)
            }
        }

        // fire sparks near the tail
        for (p in pts) {
            val age = (now - p.t) / 450f
            if (age >= 1f) continue
            val r = dp(9f) * (1f - age) + dp(2f)
            val g = (220 - 150 * age).toInt().coerceIn(0, 255)
            flame.color = Color.argb((200 * (1f - age) * fade).toInt(), 255, g, 40)
            canvas.drawCircle(p.x + Random.nextFloat() * dp(3f), p.y + Random.nextFloat() * dp(3f), r, flame)
        }

        if (active || fade > 0f) postInvalidateOnAnimation()
    }
}
