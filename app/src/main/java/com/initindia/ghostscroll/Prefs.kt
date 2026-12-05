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

    /** Scary mode (Adult style only). */
    var scaryMode: Boolean
        get() = p.getBoolean("scary_mode", false)
        set(v) = p.edit().putBoolean("scary_mode", v).apply()

    /** Scary mode is never used in Kids style. */
    val scaryActive: Boolean
        get() = scaryMode && !kids

    var soundOn: Boolean
        get() = p.getBoolean("sound_on", true)
        set(v) = p.edit().putBoolean("sound_on", v).apply()

    /** Percent of the phone's media volume (default 60). */
    var soundVolume: Int
        get() = p.getInt("sound_volume", 60)
        set(v) = p.edit().putInt("sound_volume", v).apply()

    /** No scary sounds from 10 pm to 6 am. */
    var quietNight: Boolean
        get() = p.getBoolean("quiet_night", true)
        set(v) = p.edit().putBoolean("quiet_night", v).apply()

    /** SoundSynth.Sound name, "MIX" or "SILENT". */
    var scarySound: String
        get() = p.getString("scary_sound", "MIX") ?: "MIX"
        set(v) = p.edit().putString("scary_sound", v).apply()

    var normalSound: String
        get() = p.getString("normal_sound", "WHOOSH_FIRE") ?: "WHOOSH_FIRE"
        set(v) = p.edit().putString("normal_sound", v).apply()

    var kidsSound: String
        get() = p.getString("kids_sound", "BOO") ?: "BOO"
        set(v) = p.edit().putString("kids_sound", v).apply()

    /** 30 s of suspense sounds before Scrolly's first flight in a session. */
    var arrivalOn: Boolean
        get() = p.getBoolean("arrival_on", true)
        set(v) = p.edit().putBoolean("arrival_on", v).apply()

    var lastArrival: String
        get() = p.getString("last_arrival", "") ?: ""
        set(v) = p.edit().putString("last_arrival", v).apply()

    /** "Watching something useful? Tap me!" label and pips on some flights. */
    var catchHint: Boolean
        get() = p.getBoolean("catch_hint", true)
        set(v) = p.edit().putBoolean("catch_hint", v).apply()

    /** Minutes between Scrolly's flights after the limit (default 5). */
    var flightIntervalMin: Int
        get() = p.getInt("flight_interval", 5)
        set(v) = p.edit().putInt("flight_interval", v).apply()

    /** Halfway between flights Scrolly pips once (sound + glowing eyes). */
    var pipOn: Boolean
        get() = p.getBoolean("pip_on", true)
        set(v) = p.edit().putBoolean("pip_on", v).apply()

    /** Break that resets the timer: 10 min for kids, 15 min for adults. */
    val breakMin: Int
        get() = if (kids) 10 else 15

    /** The user's own sound files (content:// links from the file picker); blank = built-in sound. */
    var customFlight: String
        get() = p.getString("custom_flight", "") ?: ""
        set(v) = p.edit().putString("custom_flight", v).apply()

    var customPip: String
        get() = p.getString("custom_pip", "") ?: ""
        set(v) = p.edit().putString("custom_pip", v).apply()

    var customArrival: String
        get() = p.getString("custom_arrival", "") ?: ""
        set(v) = p.edit().putString("custom_arrival", v).apply()

    /** Demo mode: time runs 60× faster (1 second = 1 minute) so the app can be tried quickly. */
    var demoMode: Boolean
        get() = p.getBoolean("demo_mode", false)
        set(v) = p.edit().putBoolean("demo_mode", v).apply()

    /** Test only (set by the emulator test): slow, straight flight across the middle so it can be tapped. */
    val testFlight: Boolean
        get() = BuildConfig.DEBUG && p.getBoolean("test_flight", false)

    var forceWatched: Set<String>
        get() = p.getStringSet("force_watched", emptySet())?.toSet() ?: emptySet()
        set(v) = p.edit().putStringSet("force_watched", v).apply()

    var forceUseful: Set<String>
        get() = p.getStringSet("force_useful", emptySet())?.toSet() ?: emptySet()
        set(v) = p.edit().putStringSet("force_useful", v).apply()
}
