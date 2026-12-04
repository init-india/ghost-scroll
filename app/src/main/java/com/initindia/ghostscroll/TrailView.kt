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
import kotlin.math.hypot
import kotlin.random.Random

/**
 * The fire exhaust behind Scrolly and the see-through message that trails out of it.
 * Lives in the not-touchable layer, so it never gets in the way of taps.
 * Long messages wrap onto two lines and stay a little longer so they can be read.
 */
class TrailView(context: Context) : View(context) {

    private data class P(val x: Float, val y: Float, val t: Long)

    private val pts = ArrayList<P>()
    private var lines: List<String> = emptyList()
    private var message = ""
    private var scary = false
    private var fadeStart = 0L
    private var fadeMs = 2500f
    private var active = false

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)
    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private val flame = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val smoke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }

    private var hint: String? = null
    private var hintX = 0f
    private var hintY = 0f
    private val hintText = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val hintBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    /** Small "Tap me!" label that travels just above Scrolly; null hides it. */
    fun setHint(text: String?, centerX: Float, topY: Float) {
        hint = text
        hintX = centerX
        hintY = topY
        invalidate()
    }

    fun start(msg: String, scaryMode: Boolean) {
        pts.clear()
        message = msg
        scary = scaryMode
        fadeStart = 0L
        active = true
        lines = emptyList()
        // a little longer for long messages: 2.5 s, up to 5 s
        fadeMs = (2500f + (msg.length - 25).coerceAtLeast(0) * 60f).coerceAtMost(5000f)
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

    /** Fit the message: one line at 22sp if it fits 88% of the width, else smaller, else two lines. */
    private fun layoutLines() {
        if (lines.isNotEmpty() || width == 0) return
        val maxW = width * 0.88f
        for (size in listOf(22f, 19f, 17f)) {
            words.textSize = sp(size)
            if (words.measureText(message) <= maxW) {
                lines = listOf(message); return
            }
        }
        // two lines, split near the middle at a space
        words.textSize = sp(19f)
        val mid = message.length / 2
        var cut = message.lastIndexOf(' ', mid)
        val after = message.indexOf(' ', mid)
        if (cut < 0 || (after in 0 until message.length && after - mid < mid - cut)) cut = after
        lines = if (cut <= 0) listOf(message) else listOf(message.substring(0, cut).trim(), message.substring(cut).trim())
        val widest = lines.maxOf { words.measureText(it) }
        if (widest > maxW) words.textSize = sp(19f) * (maxW / widest).coerceAtLeast(0.7f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (pts.size < 2) return
        val now = SystemClock.uptimeMillis()
        val fade = if (fadeStart > 0L) (1f - (now - fadeStart) / fadeMs).coerceAtLeast(0f) else 1f
        if (fade <= 0f) {
            pts.clear()
            return
        }
        layoutLines()

        // path behind the tail, written left-to-right so text is never upside down
        val behind = pts.filter { now - it.t > 90 || !active }
        if (behind.size >= 2) {
            val ordered = if (behind.last().x < behind.first().x) behind.reversed() else behind
            val path = Path()
            path.moveTo(ordered[0].x, ordered[0].y)
            for (i in 1 until ordered.size) path.lineTo(ordered[i].x, ordered[i].y)

            // faint smoke ribbon
            smoke.strokeWidth = dp(if (lines.size > 1) 52f else 30f)
            smoke.color = if (scary) Color.argb((60 * fade).toInt(), 40, 0, 0)
            else Color.argb((38 * fade).toInt(), 120, 120, 130)
            canvas.drawPath(path, smoke)

            // see-through message, pinned to the middle of the screen
            if (scary) {
                words.color = Color.argb((190 * fade).toInt(), 255, 205, 205)
                words.setShadowLayer(dp(4f), 0f, 0f, Color.argb((220 * fade).toInt(), 150, 0, 0))
            } else {
                words.color = Color.argb((175 * fade).toInt(), 255, 255, 255)
                words.setShadowLayer(dp(3f), 0f, 0f, Color.argb((160 * fade).toInt(), 0, 0, 0))
            }
            val centerX = width / 2f
            var dist = 0f
            var atCenter = -1f
            for (i in 1 until ordered.size) {
                val a = ordered[i - 1]
                val b = ordered[i]
                val seg = hypot(b.x - a.x, b.y - a.y)
                if (atCenter < 0f && b.x >= centerX) {
                    val frac = if (b.x == a.x) 0f else ((centerX - a.x) / (b.x - a.x)).coerceIn(0f, 1f)
                    atCenter = dist + seg * frac
                }
                dist += seg
            }
            if (atCenter >= 0f) {
                val lineH = words.textSize * 1.15f
                val firstV = if (lines.size > 1) -lineH * 0.35f else dp(8f)
                lines.forEachIndexed { i, line ->
                    val w = words.measureText(line)
                    val offset = (atCenter - w / 2f).coerceAtLeast(0f)
                    canvas.drawTextOnPath(line, path, offset, firstV + i * lineH, words)
                }
            }
        }

        // fire sparks near the tail (red in Scary mode)
        for (p in pts) {
            val age = (now - p.t) / 450f
            if (age >= 1f) continue
            val r = dp(9f) * (1f - age) + dp(2f)
            val a = (200 * (1f - age) * fade).toInt()
            flame.color = if (scary) Color.argb(a, 255, (90 - 80 * age).toInt().coerceIn(0, 255), 20)
            else Color.argb(a, 255, (220 - 150 * age).toInt().coerceIn(0, 255), 40)
            canvas.drawCircle(p.x + Random.nextFloat() * dp(3f), p.y + Random.nextFloat() * dp(3f), r, flame)
        }

        hint?.let { h ->
            hintText.textSize = sp(13f)
            val w = hintText.measureText(h)
            val padH = dp(10f)
            val top = (hintY - dp(30f)).coerceAtLeast(dp(4f))
            val left = (hintX - w / 2 - padH).coerceIn(dp(4f), (width - w - 2 * padH - dp(4f)).coerceAtLeast(dp(4f)))
            hintBg.color = Color.argb(215, 255, 255, 255)
            canvas.drawRoundRect(left, top, left + w + 2 * padH, top + dp(26f), dp(13f), dp(13f), hintBg)
            hintText.color = Color.rgb(28, 32, 51)
            canvas.drawText(h, left + padH, top + dp(18f), hintText)
        }

        if (active || fade > 0f) postInvalidateOnAnimation()
    }
}
