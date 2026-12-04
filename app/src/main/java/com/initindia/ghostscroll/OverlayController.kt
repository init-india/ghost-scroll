package com.initindia.ghostscroll

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Everything Ghost Scroll draws over watched apps (SPEC.md §7–§9):
 *  - a NOT-touchable full-screen layer: the light tint + Scrolly's fire trail and see-through message
 *  - Scrolly himself, a small window that flies across the screen in ~2 s and can be caught (tapped)
 *  - after a catch, a small question bubble: "Are you watching something useful?"
 *
 * Android 12+ only lets taps pass through an overlay whose window alpha is <= 0.8,
 * so the pass-through layer uses window alpha 0.8 and colours are scaled to match.
 */
class OverlayController(private val ctx: Context, private val listener: Listener, private val testFlight: () -> Boolean = { false }) {

    interface Listener {
        fun onTakeBreak()
        fun onUseful()
    }

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val main = Handler(Looper.getMainLooper())
    private var layer: FrameLayout? = null
    private var tint: View? = null
    private var trail: TrailView? = null
    private var tintColor = Color.TRANSPARENT
    private var tintAnim: ValueAnimator? = null

    private var ghost: GhostView? = null
    private var flying = false
    private var flightFrame: Runnable? = null
    private var caught = false
    private var bubble: View? = null
    private val bubbleTimeout = Runnable { closeCatch() }

    private val passAlpha = 0.8f
    /** Why the last overlay could not be shown, if it failed. */
    var lastError: String? = null
    private val overlayType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

    private fun dp(v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt()

    private fun isNight(): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun screenW(): Int = layer?.width?.takeIf { it > 0 } ?: ctx.resources.displayMetrics.widthPixels
    private fun screenH(): Int = layer?.height?.takeIf { it > 0 } ?: ctx.resources.displayMetrics.heightPixels

    private fun ensureLayer(): Boolean {
        if (layer != null) return true
        val root = FrameLayout(ctx)
        val t = View(ctx)
        val tr = TrailView(ctx)
        val match = FrameLayout.LayoutParams.MATCH_PARENT
        root.addView(t, FrameLayout.LayoutParams(match, match))
        root.addView(tr, FrameLayout.LayoutParams(match, match))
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
        lp.gravity = Gravity.TOP or Gravity.START
        lp.alpha = passAlpha
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        try {
            wm.addView(root, lp)
        } catch (e: Exception) {
            Log.e("GhostScroll", "could not add tint layer", e)
            lastError = e.javaClass.simpleName + ": " + (e.message ?: "")
            return false // permission missing; nothing is shown
        }
        layer = root
        tint = t
        trail = tr
        tintColor = Color.TRANSPARENT
        return true
    }

    /** color: the visible tint colour including its alpha (max 10%). */
    fun setTint(color: Int) {
        if (color == tintColor && layer != null) return
        if (Color.alpha(color) == 0 && layer == null) return
        if (!ensureLayer()) return
        val v = tint ?: return
        val a = (Color.alpha(color) / passAlpha).toInt().coerceIn(0, 255) // compensate for window alpha 0.8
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
        closeCatch()
        removeGhost()
        tintAnim?.cancel()
        layer?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        layer = null
        tint = null
        trail = null
        tintColor = Color.TRANSPARENT
    }

    fun busy(): Boolean = flying || caught

    /**
     * Scrolly flies from one side of the screen to the other in ~2 s, leaving a fire trail
     * with a see-through message. If catchable, tapping him asks "Are you watching something useful?".
     */
    @SuppressLint("ClickableViewAccessibility")
    fun fly(message: String, label: String, black: Boolean, catchable: Boolean, scary: Boolean = false, hint: String? = null): Boolean {
        if (busy()) { lastError = "Scrolly was still busy"; return false }
        if (!ensureLayer()) return false
        val tr = trail ?: return false
        val sw = screenW().toFloat()
        val sh = screenH().toFloat()
        val gw = dp(150f)
        val gh = (gw * GhostView.VH / GhostView.VW).toInt()
        val s = gw / GhostView.VW
        val test = testFlight()
        val ltr = if (test) true else Random.nextBoolean()
        val startX = if (ltr) -gw.toFloat() else sw
        val endX = if (ltr) sw else -gw.toFloat()
        val startY = if (test) sh * 0.4f else sh * (0.12f + Random.nextFloat() * 0.55f)
        // long messages need a level flight so the two lines stay readable and on screen
        val long = message.length > 28
        val endY = when {
            test -> sh * 0.4f
            long -> startY + sh * (Random.nextFloat() * 0.08f - 0.04f)
            else -> sh * (0.12f + Random.nextFloat() * 0.55f)
        }
        val wobble = when {
            test -> 0f
            long -> dp(10f).toFloat()
            else -> dp(if (scary) 40f else 26f).toFloat()
        }

        val g = GhostView(ctx, black, scary).apply { facingLeft = !ltr; this.label = label }
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!catchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val lp = WindowManager.LayoutParams(gw, gh, overlayType, flags, PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = startX.toInt()
        lp.y = startY.toInt()
        if (!catchable) lp.alpha = passAlpha
        try {
            wm.addView(g, lp)
        } catch (e: Exception) {
            Log.e("GhostScroll", "could not add Scrolly", e)
            lastError = e.javaClass.simpleName + ": " + (e.message ?: "")
            return false
        }
        lastError = null
        Log.i("GhostScroll", "Scrolly flying, ltr=$ltr")
        ghost = g
        caught = false
        tr.start(message, scary)

        if (catchable) {
            g.setOnTouchListener { _, ev ->
                if (ev.action == MotionEvent.ACTION_DOWN && !caught) {
                    caught = true
                    tr.setHint(null, 0f, 0f)
                    Log.i("GhostScroll", "Scrolly caught")
                    flightFrame?.let { main.removeCallbacks(it) }
                    flying = false
                    tr.end()
                    g.happy = true
                    showCatchQuestion(lp.y + gh, black, label, scary)
                }
                true
            }
        }

        // Frame loop driven by the clock, so it also works when the phone's
        // "animation scale" / "remove animations" setting is off.
        val startAt = SystemClock.uptimeMillis()
        val durationMs = if (test) 8000f else if (!catchable) 3000f else 1900f
        val frame = object : Runnable {
            override fun run() {
                if (ghost !== g || caught) return
                val t = ((SystemClock.uptimeMillis() - startAt) / durationMs).coerceAtMost(1f)
                val x = startX + (endX - startX) * t
                val y = startY + (endY - startY) * t + sin(t * 2 * PI).toFloat() * wobble
                lp.x = x.toInt()
                lp.y = y.toInt()
                try { wm.updateViewLayout(g, lp) } catch (_: Exception) {}
                g.invalidate()
                val tailX = x + (if (ltr) GhostView.TAIL_X else GhostView.VW - GhostView.TAIL_X) * s
                val tailY = y + GhostView.TAIL_Y * s
                tr.add(tailX, tailY)
                tr.setHint(hint, x + gw / 2f, y)
                if (t < 1f) {
                    main.postDelayed(this, 16)
                } else {
                    flying = false
                    tr.setHint(null, 0f, 0f)
                    tr.end()
                    removeGhost()
                }
            }
        }
        flying = true
        flightFrame = frame
        main.post(frame)
        return true
    }

    private fun removeGhost() {
        flightFrame?.let { main.removeCallbacks(it) }
        flightFrame = null
        flying = false
        ghost?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        ghost = null
    }

    private fun showCatchQuestion(belowY: Int, black: Boolean, label: String, scary: Boolean) {
        val night = isNight()
        val surface = if (night) Color.argb(235, 32, 33, 38) else Color.argb(235, 255, 255, 255)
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

        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(14f), dp(16f), dp(10f))
            background = GradientDrawable().apply { cornerRadius = dp(20f).toFloat(); setColor(surface) }
        }
        box.addView(TextView(ctx).apply {
            text = "You caught me! 👻"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(onSurface)
            gravity = Gravity.CENTER
        })
        box.addView(TextView(ctx).apply {
            text = "Are you watching something useful?"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(onSurface)
            gravity = Gravity.CENTER
            setPadding(0, dp(4f), 0, dp(8f))
        })
        fun button(t: String, primary: Boolean, onClick: () -> Unit): TextView = TextView(ctx).apply {
            text = t
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            minHeight = dp(46f)
            setPadding(dp(10f), 0, dp(10f), 0)
            isClickable = true
            isFocusable = true
            if (primary) {
                setTextColor(onAccent)
                background = GradientDrawable().apply { cornerRadius = dp(14f).toFloat(); setColor(accent) }
            } else {
                setTextColor(muted)
            }
            setOnClickListener { onClick() }
        }
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(button("Yes, keep watching", true) {
            closeCatch()
            listener.onUseful()
            main.postDelayed({ fly(if (scary) "Fine… I'll be back 👻" else "Enjoy! I'll stay quiet 🙂", label, black, false, scary) }, 250)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(button("No, take a break 🌳", false) {
            closeCatch()
            listener.onTakeBreak()
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        box.addView(row)

        val lp = WindowManager.LayoutParams(
            dp(310f),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        lp.y = belowY.coerceIn(dp(40f), screenH() - dp(200f))
        try {
            wm.addView(box, lp)
        } catch (e: Exception) {
            closeCatch()
            return
        }
        bubble = box
        main.removeCallbacks(bubbleTimeout)
        main.postDelayed(bubbleTimeout, 8_000)
    }

    private fun closeCatch() {
        main.removeCallbacks(bubbleTimeout)
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        bubble = null
        if (caught) {
            caught = false
            removeGhost()
        }
    }

    /** Between flights: Scrolly's glowing eyes appear for a moment at a random edge ("he is watching"). */
    fun peekEyes(scary: Boolean, kids: Boolean) {
        if (busy()) return
        if (!ensureLayer()) return
        val root = layer ?: return
        val w = dp(64f)
        val h = dp(28f)
        val v = EyesView(ctx, scary, kids)
        val lp = FrameLayout.LayoutParams(w, h)
        val sw = screenW()
        val sh = screenH()
        when (Random.nextInt(3)) {
            0 -> { lp.gravity = Gravity.TOP or Gravity.START; lp.leftMargin = dp(6f); lp.topMargin = (sh * (0.2f + Random.nextFloat() * 0.5f)).toInt() }
            1 -> { lp.gravity = Gravity.TOP or Gravity.START; lp.leftMargin = sw - w - dp(6f); lp.topMargin = (sh * (0.2f + Random.nextFloat() * 0.5f)).toInt() }
            else -> { lp.gravity = Gravity.TOP or Gravity.START; lp.leftMargin = (sw * (0.2f + Random.nextFloat() * 0.6f)).toInt(); lp.topMargin = dp(70f) }
        }
        root.addView(v, lp)
        // timing by the clock so it also works with animations turned off
        main.postDelayed({ v.scaleY = 0.1f }, 700)
        main.postDelayed({ v.scaleY = 1f }, 850)
        main.postDelayed({ v.alpha = 0.5f }, 1300)
        main.postDelayed({ try { root.removeView(v) } catch (_: Exception) {} }, 1600)
        Log.i("GhostScroll", "Scrolly pips (eyes)")
    }
}
