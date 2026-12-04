package com.initindia.ghostscroll

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import kotlin.random.Random

/**
 * Scrolly: a hooded, cloaked ghost riding a scythe, with a fire exhaust at the tail
 * and a cloth on the shoulder showing how long the user has been scrolling (SPEC.md §8).
 * Drawn in a 190 × 120 box, facing right; mirrored when flying left.
 */
class GhostView(context: Context, private val black: Boolean, private val scary: Boolean = false) : View(context) {

    companion object {
        const val VW = 190f
        const val VH = 120f
        /** Tail tip (where the fire comes out), in the 190 × 120 box, facing right. */
        const val TAIL_X = 32f
        const val TAIL_Y = 86f
    }

    var facingLeft = false
        set(v) { field = v; invalidate() }
    /** Shown on the shoulder cloth, e.g. "1h 05m". */
    var label = ""
        set(v) { field = v; invalidate() }
    var happy = false
        set(v) { field = v; invalidate() }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val rect = RectF()

    // Shapes, in the box before the 20-unit shift that leaves room for the flame.
    private val cloak = Path().apply {
        moveTo(75f, 16f)
        cubicTo(96f, 16f, 104f, 34f, 101f, 52f)
        lineTo(106f, 90f)
        quadTo(98f, 98f, 91f, 90f)
        quadTo(84f, 99f, 77f, 90f)
        quadTo(69f, 99f, 62f, 89f)
        cubicTo(48f, 86f, 30f, 82f, 12f, 86f)
        cubicTo(26f, 74f, 44f, 64f, 52f, 48f)
        cubicTo(55f, 28f, 62f, 16f, 75f, 16f)
        close()
    }
    private val blade = Path().apply {
        moveTo(148f, 79f)
        quadTo(168f, 50f, 140f, 28f)
        quadTo(158f, 54f, 142f, 77f)
        close()
    }
    private val cloth = Path().apply {
        moveTo(68f, 42f)
        quadTo(38f, 35f, 6f, 41f)
        quadTo(11f, 51f, 4f, 63f)
        quadTo(34f, 58f, 66f, 64f)
        close()
    }
    private val arm = Path().apply { moveTo(96f, 56f); quadTo(104f, 70f, 112f, 83f) }

    // ---- Scary mode shapes (same 190 × 120 box, before the 20-unit shift) ----
    private val scaryCloak = Path().apply {
        moveTo(79f, 7f)
        cubicTo(97f, 15f, 104f, 33f, 101f, 52f)
        lineTo(106f, 90f)
        lineTo(101f, 106f); lineTo(95f, 91f); lineTo(89f, 110f); lineTo(83f, 92f)
        lineTo(76f, 105f); lineTo(69f, 91f); lineTo(60f, 102f); lineTo(53f, 89f)
        lineTo(42f, 95f); lineTo(36f, 86f); lineTo(24f, 93f); lineTo(12f, 86f)
        lineTo(21f, 80f); lineTo(16f, 74f); lineTo(30f, 72f)
        cubicTo(42f, 64f, 48f, 58f, 52f, 48f)
        cubicTo(55f, 27f, 64f, 12f, 79f, 7f)
        close()
    }
    private val scaryCloth = Path().apply {
        moveTo(68f, 42f)
        quadTo(38f, 35f, 6f, 41f)
        lineTo(10f, 47f); lineTo(4f, 52f); lineTo(9f, 57f); lineTo(4f, 63f)
        quadTo(34f, 58f, 66f, 64f)
        close()
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun drawScary(canvas: Canvas) {
        // dark red aura
        glow.shader = RadialGradient(78f, 55f, 72f, Color.argb(120, 110, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(78f, 55f, 72f, glow)
        glow.shader = null

        // red fire exhaust
        val f = Random.nextFloat() * 5f
        val flame = Path().apply {
            moveTo(13f, 81f); quadTo(-2f, 76f - f, -18f - f, 86f); quadTo(-2f, 96f + f, 13f, 91f); close()
        }
        fill.color = Color.argb(235, 200, 16, 42)
        canvas.drawPath(flame, fill)
        val core = Path().apply {
            moveTo(13f, 83f); quadTo(4f, 82f, -7f - f, 86f); quadTo(4f, 90f, 13f, 89f); close()
        }
        fill.color = Color.argb(240, 255, 122, 58)
        canvas.drawPath(core, fill)

        // scythe
        line.color = Color.rgb(59, 42, 30); line.strokeWidth = 4.5f
        canvas.drawLine(14f, 100f, 150f, 78f, line)
        fill.color = Color.rgb(154, 160, 170)
        canvas.drawPath(blade, fill)
        line.color = Color.rgb(70, 74, 84); line.strokeWidth = 1.5f
        canvas.drawPath(blade, line)

        // tattered black cloak
        fill.color = Color.rgb(17, 17, 20)
        canvas.drawPath(scaryCloak, fill)
        line.color = Color.rgb(74, 15, 22); line.strokeWidth = 1.6f
        canvas.drawPath(scaryCloak, line)

        // sleeve
        line.color = Color.rgb(17, 17, 20); line.strokeWidth = 7f
        canvas.drawPath(arm, line)

        // bony fingers around the handle
        line.color = Color.rgb(216, 210, 196); line.strokeWidth = 1.7f
        canvas.drawLine(107.5f, 79.5f, 111f, 86.5f, line)
        canvas.drawLine(110.5f, 78.5f, 114f, 85.5f, line)
        canvas.drawLine(113.5f, 78.5f, 117f, 84.5f, line)
        fill.color = Color.rgb(216, 210, 196)
        canvas.drawCircle(107.5f, 79.5f, 1.3f, fill)
        canvas.drawCircle(110.5f, 78.5f, 1.3f, fill)
        canvas.drawCircle(113.5f, 78.5f, 1.3f, fill)

        // empty black face
        fill.color = Color.BLACK
        rect.set(77f, 24f, 99f, 53f); canvas.drawOval(rect, fill)

        // glowing, slanted red eyes
        for (cx in floatArrayOf(84f, 92f)) {
            glow.shader = RadialGradient(cx, 38.5f, 7f, Color.argb(200, 255, 20, 20), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, 38.5f, 7f, glow)
        }
        glow.shader = null
        fill.color = Color.rgb(255, 40, 40)
        canvas.drawPath(Path().apply { moveTo(80.5f, 35.5f); lineTo(87.5f, 39f); lineTo(81f, 41f); close() }, fill)
        canvas.drawPath(Path().apply { moveTo(95.5f, 35.5f); lineTo(88.5f, 39f); lineTo(95f, 41f); close() }, fill)

        // jagged grin
        line.color = Color.rgb(232, 224, 208); line.strokeWidth = 1.2f
        canvas.drawPath(Path().apply {
            moveTo(80.5f, 45f); lineTo(82.5f, 48.5f); lineTo(84.5f, 45.5f); lineTo(86.5f, 49f)
            lineTo(88.5f, 45.5f); lineTo(90.5f, 49f); lineTo(92.5f, 45.5f); lineTo(94.5f, 48.5f); lineTo(96f, 45f)
        }, line)

        // dark red cloth on the shoulder
        fill.color = Color.rgb(94, 11, 20)
        canvas.drawPath(scaryCloth, fill)
        line.color = Color.rgb(40, 4, 8); line.strokeWidth = 1.2f
        canvas.drawPath(scaryCloth, line)
    }

    init {
        contentDescription = "Scrolly the ghost. Tap if you are watching something useful."
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = width / VW
        val cloakColor = if (black) Color.rgb(29, 30, 36) else Color.rgb(242, 243, 247)
        val edgeColor = if (black) Color.rgb(84, 88, 104) else Color.rgb(176, 182, 200)
        val faceColor = Color.rgb(11, 12, 16)
        val eyeColor = Color.rgb(255, 233, 138)

        canvas.save()
        canvas.scale(s, s)
        if (facingLeft) canvas.scale(-1f, 1f, VW / 2f, 0f)
        canvas.translate(20f, 0f)

        if (scary) {
            drawScary(canvas)
            canvas.restore()
            drawClothText(canvas, s)
            return
        }

        // fire exhaust at the tail
        val f = Random.nextFloat() * 4f
        val flame = Path().apply {
            moveTo(13f, 81f); quadTo(0f, 78f - f, -16f - f, 86f); quadTo(0f, 94f + f, 13f, 91f); close()
        }
        fill.color = Color.argb(230, 255, 120, 30)
        canvas.drawPath(flame, fill)
        val core = Path().apply {
            moveTo(13f, 83f); quadTo(4f, 82f, -6f - f, 86f); quadTo(4f, 90f, 13f, 89f); close()
        }
        fill.color = Color.argb(240, 255, 221, 87)
        canvas.drawPath(core, fill)

        // scythe handle and blade
        line.color = Color.rgb(110, 88, 66); line.strokeWidth = 4.5f
        canvas.drawLine(14f, 100f, 150f, 78f, line)
        fill.color = Color.rgb(205, 210, 220)
        canvas.drawPath(blade, fill)
        line.color = Color.rgb(140, 146, 160); line.strokeWidth = 1.5f
        canvas.drawPath(blade, line)

        // cloak
        fill.color = cloakColor
        canvas.drawPath(cloak, fill)
        line.color = edgeColor; line.strokeWidth = 2f
        canvas.drawPath(cloak, line)

        // arm holding the scythe
        line.color = cloakColor; line.strokeWidth = 7f
        canvas.drawPath(arm, line)
        fill.color = cloakColor
        canvas.drawCircle(112f, 83f, 4.5f, fill)

        // face inside the hood
        fill.color = faceColor
        rect.set(78f, 26f, 98f, 50f); canvas.drawOval(rect, fill)
        fill.color = eyeColor
        if (happy) {
            line.color = eyeColor; line.strokeWidth = 2.2f
            val p = Path().apply {
                moveTo(81.5f, 39f); quadTo(84f, 35f, 86.5f, 39f)
                moveTo(89.5f, 39f); quadTo(92f, 35f, 94.5f, 39f)
            }
            canvas.drawPath(p, line)
        } else {
            rect.set(81.6f, 34.5f, 86.4f, 41.5f); canvas.drawOval(rect, fill)
            rect.set(89.6f, 34.5f, 94.4f, 41.5f); canvas.drawOval(rect, fill)
        }
        line.color = Color.argb(200, 255, 233, 138); line.strokeWidth = 1.6f
        val mouth = Path().apply { moveTo(85f, 45f); quadTo(88f, if (happy) 48.5f else 47f, 91f, 45f) }
        canvas.drawPath(mouth, line)

        // cloth on the shoulder
        fill.color = Color.rgb(142, 31, 43)
        canvas.drawPath(cloth, fill)
        line.color = Color.rgb(96, 18, 28); line.strokeWidth = 1.2f
        canvas.drawPath(cloth, line)

        canvas.restore()

        drawClothText(canvas, s)
    }

    /** "SCROLLING 1h 05m" on the shoulder cloth, never mirrored. */
    private fun drawClothText(canvas: Canvas, s: Float) {
        val cx = (if (facingLeft) VW - 56f else 56f) * s
        text.textSize = 8.5f * s
        canvas.drawText("SCROLLING", cx, 50f * s, text)
        text.textSize = 11f * s
        canvas.drawText(label, cx, 61.5f * s, text)
    }
}
