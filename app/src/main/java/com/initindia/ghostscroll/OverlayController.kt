package com.initindia.ghostscroll

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.random.Random

/**
 * Draws everything Ghost Scroll shows over watched apps (SPEC.md §7–§9):
 *  - one NOT-touchable full-screen layer holding the tint, Scrolly's peeks and banners
 *  - one small touchable window for the pop-up card
 *
 * Android 12+ only lets taps pass through an overlay whose window alpha is <= 0.8,
 * so the pass-through layer always uses window alpha 0.8 and colours are scaled to match.
 */
class OverlayController(private val ctx: Context, private val listener: Listener) {

    interface Listener {
        fun onTakeBreak()
        fun onKeepWatching()
        fun onUseful()
    }

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val main = Handler(Looper.getMainLooper())
    private var layer: FrameLayout? = null
    private var tint: View? = null
    private var tintColor = Color.TRANSPARENT
    private var tintAnim: ValueAnimator? = null
    private var card: View? = null
    private val cardTimeout = Runnable { hideCard() }

    private val passAlpha = 0.8f

    private fun dp(v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt()

    private val overlayType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

    private fun isNight(): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun ensureLayer(): FrameLayout {
        layer?.let { return it }
        val root = FrameLayout(ctx)
        val t = View(ctx)
        root.addView(t, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.alpha = passAlpha
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        try {
            wm.addView(root, lp)
        } catch (e: Exception) {
            return root // permission missing; nothing is shown
        }
        layer = root
        tint = t
        tintColor = Color.TRANSPARENT
        return root
    }

    /** colour: the visible tint colour including its alpha (max ~10%). */
    fun setTint(color: Int) {
        if (color == tintColor && layer != null) return
        if (Color.alpha(color) == 0 && layer == null) return
        ensureLayer()
        val v = tint ?: return
        // compensate for the window alpha of 0.8
        val a = (Color.alpha(color) / passAlpha).toInt().coerceIn(0, 255)
        val target = Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
        val from = (v.tag as? Int) ?: Color.TRANSPARENT
        tintAnim?.cancel()
        tintAnim = ValueAnimator.ofArgb(from, target).apply {
            duration = 1500
            addUpdateListener {
                val c = it.animatedValue as Int
                v.setBackgroundColor(c)
                v.tag = c
            }
            start()
        }
        tintColor = color
    }

    fun hideAll() {
        hideCard()
        tintAnim?.cancel()
        layer?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        layer = null
        tint = null
        tintColor = Color.TRANSPARENT
    }

    fun showPeek(sizeDp: Int, black: Boolean) {
        val root = ensureLayer()
        if (layer == null) return
        val w = dp(sizeDp.toFloat())
        val h = (w * 1.1f).toInt()
        val g = GhostView(ctx, black)
        val side = Random.nextInt(3)
        val lp = FrameLayout.LayoutParams(w, h)
        when (side) {
            0 -> { lp.gravity = Gravity.START or Gravity.CENTER_VERTICAL }
            1 -> { lp.gravity = Gravity.END or Gravity.TOP; lp.topMargin = root.height / 3 }
            else -> { lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL }
        }
        root.addView(g, lp)
        val hidden: Float
        val shown: Float
        when (side) {
            0 -> { hidden = -w.toFloat(); shown = -w * 0.35f; g.translationX = hidden }
            1 -> { hidden = w.toFloat(); shown = w * 0.35f; g.translationX = hidden; g.scaleX = -1f }
            else -> { hidden = -h.toFloat(); shown = -h * 0.4f; g.translationY = hidden; g.rotation = 180f }
        }
        val anim = g.animate().setDuration(550).setInterpolator(DecelerateInterpolator())
        if (side == 2) anim.translationY(shown) else anim.translationX(shown)
        anim.withEndAction {
            g.postDelayed({
                val back = g.animate().setDuration(450)
                if (side == 2) back.translationY(hidden) else back.translationX(hidden)
                back.withEndAction { root.removeView(g) }.start()
            }, 1300)
        }.start()
    }

    fun showBanner(text: String, sizeDp: Int, black: Boolean, withGhost: Boolean, tired: Boolean) {
        val root = ensureLayer()
        if (layer == null) return
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), 0, dp(12f), 0)
        }
        if (withGhost) {
            val g = GhostView(ctx, black).apply { this.tired = tired }
            val w = dp(sizeDp.toFloat())
            row.addView(g, LinearLayout.LayoutParams(w, (w * 1.1f).toInt()))
        }
        val night = isNight()
        val bubble = TextView(ctx).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (night) Color.WHITE else Color.rgb(28, 32, 51))
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
            background = GradientDrawable().apply {
                cornerRadius = dp(16f).toFloat()
                setColor(if (night) Color.rgb(40, 42, 50) else Color.WHITE)
                setStroke(dp(2f), if (night) Color.rgb(74, 77, 90) else Color.rgb(200, 205, 224))
            }
        }
        row.addView(bubble, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.TOP
        lp.topMargin = dp(90f)
        root.addView(row, lp)
        val width = ctx.resources.displayMetrics.widthPixels.toFloat()
        row.translationX = -width
        row.animate().translationX(0f).setDuration(700).setInterpolator(DecelerateInterpolator()).withEndAction {
            row.postDelayed({
                row.animate().translationX(width).setDuration(700).withEndAction { root.removeView(row) }.start()
            }, 7000)
        }.start()
    }

    fun showCard(head: String, message: String, fact: String, tryText: String, black: Boolean, tired: Boolean) {
        hideCard()
        val night = isNight()
        val surface = if (night) Color.rgb(32, 33, 38) else Color.WHITE
        val onSurface = if (night) Color.rgb(236, 237, 242) else Color.rgb(28, 32, 51)
        val muted = if (night) Color.rgb(176, 180, 196) else Color.rgb(88, 94, 118)
        val accent: Int
        val onAccent: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            accent = ctx.getColor(if (night) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
            onAccent = ctx.getColor(if (night) android.R.color.system_accent1_900 else android.R.color.system_accent1_0)
        } else {
            accent = if (night) Color.rgb(220, 222, 232) else Color.rgb(28, 32, 51)
            onAccent = if (night) Color.rgb(28, 32, 51) else Color.WHITE
        }

        val frame = FrameLayout(ctx)
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(62f), dp(20f), dp(14f))
            background = GradientDrawable().apply { cornerRadius = dp(26f).toFloat(); setColor(surface) }
            elevation = dp(12f).toFloat()
        }
        fun text(t: String, sp: Float, color: Int, bold: Boolean = false): TextView = TextView(ctx).apply {
            text = t
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(4f), 0, dp(4f))
        }
        box.addView(text(head, 21f, onSurface, true))
        box.addView(text(message, 17f, onSurface))
        box.addView(text(fact, 13f, muted))
        if (tryText.isNotBlank()) box.addView(text("Try: $tryText", 14f, muted))

        val primary = TextView(ctx).apply {
            text = "I'll take a break 🌳"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(onAccent)
            gravity = Gravity.CENTER
            minHeight = dp(54f)
            background = GradientDrawable().apply { cornerRadius = dp(16f).toFloat(); setColor(accent) }
            isClickable = true
            isFocusable = true
            setOnClickListener { hideCard(); listener.onTakeBreak() }
        }
        val plp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        plp.topMargin = dp(10f)
        box.addView(primary, plp)

        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        fun small(t: String, onClick: () -> Unit): TextView = TextView(ctx).apply {
            text = t
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(muted)
            gravity = Gravity.CENTER
            minHeight = dp(48f)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        row.addView(small("Keep watching") { hideCard(); listener.onKeepWatching() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(small("I'm watching something useful") { hideCard(); listener.onUseful() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f))
        box.addView(row)

        val blp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        blp.topMargin = dp(60f)
        frame.addView(box, blp)

        val ghost = GhostView(ctx, black).apply { this.tired = tired; elevation = dp(14f).toFloat() }
        val glp = FrameLayout.LayoutParams(dp(112f), dp(122f))
        glp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        frame.addView(ghost, glp)
        frame.setPadding(dp(14f), 0, dp(14f), dp(18f))

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM
        try {
            wm.addView(frame, lp)
        } catch (e: Exception) {
            return
        }
        card = frame
        frame.translationY = dp(60f).toFloat()
        frame.alpha = 0f
        frame.animate().translationY(0f).alpha(1f).setDuration(450).start()
        main.removeCallbacks(cardTimeout)
        main.postDelayed(cardTimeout, 30_000)
    }

    fun hideCard() {
        main.removeCallbacks(cardTimeout)
        card?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        card = null
    }

    fun cardShowing(): Boolean = card != null

    /** Scrolly waves goodbye after "I'll take a break". */
    fun showGoodbye(black: Boolean) {
        val root = FrameLayout(ctx)
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val g = GhostView(ctx, black).apply { happy = true }
        col.addView(g, LinearLayout.LayoutParams(dp(120f), dp(132f)))
        val night = isNight()
        col.addView(TextView(ctx).apply {
            text = "See you outside! 🌳"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (night) Color.WHITE else Color.rgb(28, 32, 51))
            setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
            background = GradientDrawable().apply { cornerRadius = dp(14f).toFloat(); setColor(if (night) Color.rgb(32, 33, 38) else Color.WHITE) }
        })
        val clp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        clp.gravity = Gravity.CENTER
        root.addView(col, clp)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.alpha = passAlpha
        try { wm.addView(root, lp) } catch (e: Exception) { return }
        col.animate().translationY(-dp(140f).toFloat()).alpha(0f).setStartDelay(900).setDuration(1100)
            .withEndAction { try { wm.removeView(root) } catch (_: Exception) {} }.start()
    }
}
