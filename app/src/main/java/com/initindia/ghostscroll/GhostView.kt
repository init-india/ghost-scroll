package com.initindia.ghostscroll

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** Scrolly, the friendly ghost, drawn in code (SPEC.md §8). */
class GhostView(context: Context, private val black: Boolean) : View(context) {
    var tired = false
        set(v) { field = v; invalidate() }
    var happy = false
        set(v) { field = v; invalidate() }

    private val body = Path().apply {
        moveTo(50f, 6f)
        cubicTo(24f, 6f, 10f, 26f, 10f, 50f)
        lineTo(10f, 92f)
        quadTo(18f, 104f, 26f, 94f)
        quadTo(34f, 104f, 42f, 94f)
        quadTo(50f, 104f, 58f, 94f)
        quadTo(66f, 104f, 74f, 94f)
        quadTo(82f, 104f, 90f, 92f)
        lineTo(90f, 50f)
        cubicTo(90f, 26f, 76f, 6f, 50f, 6f)
        close()
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f; strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()

    init {
        contentDescription = "Scrolly the ghost"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bodyColor = if (black) Color.rgb(30, 31, 36) else Color.WHITE
        val edgeColor = if (black) Color.rgb(74, 77, 90) else Color.rgb(200, 205, 224)
        val eyeColor = if (black) Color.WHITE else Color.rgb(43, 47, 74)

        canvas.save()
        canvas.scale(width / 100f, height / 110f)

        fill.color = bodyColor
        canvas.drawPath(body, fill)
        line.color = edgeColor; line.strokeWidth = 2f
        canvas.drawPath(body, line)

        // eyes
        if (happy) {
            line.color = eyeColor; line.strokeWidth = 3.5f
            val p = Path()
            p.moveTo(32f, 48f); p.quadTo(38f, 42f, 44f, 48f)
            p.moveTo(56f, 48f); p.quadTo(62f, 42f, 68f, 48f)
            canvas.drawPath(p, line)
        } else {
            val ry = if (tired) 4.5f else 8f
            fill.color = eyeColor
            rect.set(32f, 49f - ry, 44f, 49f + ry); canvas.drawOval(rect, fill)
            rect.set(56f, 49f - ry, 68f, 49f + ry); canvas.drawOval(rect, fill)
            if (!tired) {
                fill.color = bodyColor
                canvas.drawCircle(40f, 45f, 2f, fill)
                canvas.drawCircle(64f, 45f, 2f, fill)
            }
        }

        // smile
        line.color = eyeColor; line.strokeWidth = 3f
        val mouth = Path().apply { moveTo(42f, 65f); quadTo(50f, if (happy) 74f else 71f, 58f, 65f) }
        canvas.drawPath(mouth, line)

        // cheeks
        fill.color = Color.argb(190, 255, 179, 193)
        rect.set(22f, 56.5f, 34f, 63.5f); canvas.drawOval(rect, fill)
        rect.set(66f, 56.5f, 78f, 63.5f); canvas.drawOval(rect, fill)

        canvas.restore()
    }
}
