package com.initindia.ghostscroll

import android.content.Context
import android.content.SharedPreferences

/** User settings, stored only on the phone. */
class Prefs(context: Context) {
    private val p: SharedPreferences =
        context.applicationContext.getSharedPreferences("ghost_scroll_settings", Context.MODE_PRIVATE)

    var kids: Boolean
        get() = p.getBoolean("kids", false)
        set(v) = p.edit().putBoolean("kids", v).apply()

    /** 0 = use the style's default (30 adult / 20 kids). */
    var customLimit: Int
        get() = p.getInt("custom_limit", 0)
        set(v) = p.edit().putInt("custom_limit", v).apply()

    val limitMin: Int
        get() = if (customLimit > 0) customLimit else if (kids) 20 else 30

    var blackScrolly: Boolean
        get() = p.getBoolean("black_scrolly", false)
        set(v) = p.edit().putBoolean("black_scrolly", v).apply()

    var scrollyOn: Boolean
        get() = p.getBoolean("scrolly_on", true)
        set(v) = p.edit().putBoolean("scrolly_on", v).apply()

    var greyTint: Boolean
        get() = p.getBoolean("grey_tint", false)
        set(v) = p.edit().putBoolean("grey_tint", v).apply()

    /** Demo mode: time runs 60× faster (1 second = 1 minute) so the app can be tried quickly. */
    var demoMode: Boolean
        get() = p.getBoolean("demo_mode", false)
        set(v) = p.edit().putBoolean("demo_mode", v).apply()

    /** Test only (set by the emulator test): slow, straight flight across the middle so it can be tapped. */
    val testFlight: Boolean
        get() = p.getBoolean("test_flight", false)

    var forceWatched: Set<String>
        get() = p.getStringSet("force_watched", emptySet())?.toSet() ?: emptySet()
        set(v) = p.edit().putStringSet("force_watched", v).apply()

    var forceUseful: Set<String>
        get() = p.getStringSet("force_useful", emptySet())?.toSet() ?: emptySet()
        set(v) = p.edit().putStringSet("force_useful", v).apply()
}
