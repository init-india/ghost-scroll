package com.initindia.ghostscroll

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log

/**
 * Counts ghost-scroll time in watched apps and drives the tint, Scrolly and pop-ups.
 * Timeline and break rules: SPEC.md §6–§7.
 */
class GhostScrollService : Service(), OverlayController.Listener {

    companion object {
        private const val CHANNEL = "ghost_scroll_status"
        private const val MIN = 60_000L
        const val TAG = "GhostScroll"

        fun start(ctx: Context) {
            val i = Intent(ctx, GhostScrollService::class.java)
            try {
                ctx.startForegroundService(i)
            } catch (e: Exception) {
                Log.e(TAG, "could not start service", e)
            }
        }
    }

    private lateinit var prefs: Prefs
    private lateinit var overlay: OverlayController
    private lateinit var sound: ScrollySound
    private lateinit var usm: UsageStatsManager
    private lateinit var power: PowerManager
    private val handler = Handler(Looper.getMainLooper())

    private var lastPkg: String? = null
    private var firstQuery = true
    private var lastPkgTime = 0L
    private var lastTick = SystemClock.elapsedRealtime()

    // session state
    private var sessionMs = 0L
    private var awayMs = 0L
    private var lastMoment = -1
    private var useful = false
    private var markedOver = false
    private var tickCount = 0
    private var arrivalPlayed = false
    private var lastPip = -1

    private val loop = object : Runnable {
        override fun run() {
            try {
                tick()
            } catch (e: Exception) {
                Log.e(TAG, "tick failed", e)
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        overlay = OverlayController(this, this) { prefs.testFlight }
        sound = ScrollySound(this, prefs)
        usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        power = getSystemService(Context.POWER_SERVICE) as PowerManager
        Stats.ensureInstallDay(this)
        goForeground()
        Live.running = true
        Log.i(TAG, "service created")
        handler.post(loop)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(loop)
        overlay.hideAll()
        sound.release()
        Live.running = false
        Log.i(TAG, "service destroyed")
        super.onDestroy()
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Ghost Scroll status", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n: Notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Ghost Scroll is on")
            .setContentText("Quietly keeping an eye on ghost scrolling")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    /**
     * Finds the app on screen from Android's usage events. Looks back a full minute every time
     * (events can arrive late on some phones) and keeps the most recent "app opened" event.
     */
    @Suppress("DEPRECATION")
    private fun updateForegroundApp() {
        val now = System.currentTimeMillis()
        val from = if (firstQuery) now - 60 * MIN else now - MIN
        firstQuery = false
        val events = usm.queryEvents(from, now) ?: return
        val e = UsageEvents.Event()
        var bestTime = lastPkgTime
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND && e.timeStamp >= bestTime) {
                bestTime = e.timeStamp
                lastPkg = e.packageName
            }
        }
        lastPkgTime = bestTime
    }

    private fun limitMs(): Long = prefs.limitMin * MIN

    private fun tick() {
        val nowEl = SystemClock.elapsedRealtime()
        val dtReal = (nowEl - lastTick).coerceIn(0L, 5_000L)
        lastTick = nowEl
        val dt = if (prefs.demoMode) dtReal * 60 else dtReal

        val interactive = power.isInteractive
        if (interactive) updateForegroundApp()
        val pkg = lastPkg
        val watched = interactive && pkg != null && Apps.isWatched(this, pkg, prefs)
        val limit = limitMs()
        Live.pkg = pkg
        Live.watched = watched
        Live.sessionMs = sessionMs
        Live.lastTick = System.currentTimeMillis()
        if (++tickCount % 5 == 0 || watched) {
            Log.d(TAG, "tick pkg=$pkg watched=$watched interactive=$interactive demo=${prefs.demoMode} session=${sessionMs / 1000}s limit=${limit / 1000}s")
        }

        if (watched) {
            if (sessionMs == 0L) Stats.addSession(this)
            awayMs = 0L
            if (!useful) {
                sessionMs += dt
                Stats.addWatched(this, dt)
            }
            Stats.updateLongest(this, sessionMs)
            // 30 seconds of suspense before Scrolly's first flight of the session
            val speed = if (prefs.demoMode) 60L else 1L
            if (!arrivalPlayed && !useful && sessionMs < limit && limit - sessionMs <= 30_000L * speed) {
                arrivalPlayed = true
                Log.i(TAG, "arrival signal")
                sound.playArrival()
            }
            if (!markedOver && sessionMs > limit + 5 * MIN) {
                markedOver = true
                Stats.markOver(this)
            }
            evaluateMoments(limit, Apps.isGame(this, pkg!!))
            overlay.setTint(tintColor(limit))
        } else {
            overlay.hideAll()
            sound.stopArrival()
            if (sessionMs > 0L) {
                awayMs += dt
                val need = prefs.breakMin * MIN // 10 min for kids, 15 min for adults
                if (awayMs >= need) endSession(limit)
            }
        }
    }

    private fun endSession(limit: Long) {
        if (sessionMs >= limit) Stats.addBreak(this)
        sessionMs = 0L
        awayMs = 0L
        lastMoment = -1
        useful = false
        markedOver = false
        arrivalPlayed = false
        lastPip = -1
    }

    /** SPEC.md §7 tint: light orange 1→10% from L to 2L, then light red 1→10% from 2L to 3L, then holds. */
    private fun tintColor(limit: Long): Int {
        if (useful || sessionMs < limit) return Color.TRANSPARENT
        val grey = prefs.greyTint
        return if (sessionMs < 2 * limit) {
            val t = (sessionMs - limit).toFloat() / limit
            val a = ((0.01f + 0.09f * t) * 255).toInt()
            if (grey) Color.argb(a, 128, 128, 128) else Color.argb(a, 255, 150, 40)
        } else {
            val t = ((sessionMs - 2 * limit).toFloat() / limit).coerceAtMost(1f)
            val a = ((0.01f + 0.09f * t) * 255).toInt()
            if (grey) Color.argb(a, 110, 110, 110) else Color.argb(a, 230, 40, 40)
        }
    }

    private fun label(ms: Long): String {
        val totalMin = (ms / MIN).toInt()
        return "${totalMin / 60}h ${(totalMin % 60).toString().padStart(2, '0')}m"
    }

    /**
     * After the limit Scrolly flies across the screen every [Prefs.flightIntervalMin] minutes (default 5),
     * and halfway between flights he pips once (ghostly sound + glowing eyes) to show he is watching.
     * About 3 in 10 flights, chosen at random, carry the "Tap me!" label. He can be caught on every flight.
     */
    private fun evaluateMoments(limit: Long, isGame: Boolean) {
        if (useful || sessionMs < limit) return
        val interval = prefs.flightIntervalMin.coerceIn(1, 60) * MIN
        val since = sessionMs - limit
        val k = (since / interval).toInt()
        if (k > lastMoment) {
            lastMoment = k
            lastPip = k - 1
            if (!prefs.scrollyOn) return
            val scary = prefs.scaryActive
            val msg = Messages.pickFlight(sessionMs / MIN.toDouble(), prefs.limitMin, prefs.kids, scary)
            val showHint = prefs.catchHint && kotlin.random.Random.nextInt(10) < 3
            val hint = when {
                !showHint -> null
                prefs.kids -> "Catch me! 👆"
                else -> "Watching something useful? Tap me! 👆"
            }
            Log.i(TAG, "flight k=$k scary=$scary hint=${hint != null} msg=$msg")
            if (!overlay.busy()) {
                sound.stopArrival()
                // when the "Tap me!" label is shown it is the only text, so the two never clash
                val trail = if (hint != null) "" else msg
                overlay.fly(trail, label(sessionMs), prefs.blackScrolly, catchable = true, scary = scary, hint = hint)
                sound.playForFlight(msg)
            }
            return
        }
        // the pip, halfway to the next flight
        if (prefs.pipOn && prefs.scrollyOn && k > lastPip && since - k * interval >= interval / 2) {
            lastPip = k
            Log.i(TAG, "pip k=$k")
            sound.playPips()
            overlay.peekEyes(prefs.scaryActive, prefs.kids)
        }
    }

    // ---- after the user catches Scrolly ----

    override fun onTakeBreak() {
        Log.i(TAG, "user says: taking a break")
        overlay.hideAll()
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            startActivity(home)
        } catch (_: Exception) {
        }
    }

    override fun onUseful() {
        Log.i(TAG, "user says: watching something useful")
        sound.stopArrival()
        useful = true
        overlay.setTint(Color.TRANSPARENT)
    }
}
