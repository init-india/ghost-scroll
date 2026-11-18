package com.initindia.ghostscroll

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

/** Daily statistics, stored only on the phone (SPEC.md §12). */
object Stats {
    private fun p(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences("ghost_scroll_stats", Context.MODE_PRIVATE)

    private fun day(offset: Long = 0): String = LocalDate.now().minusDays(offset).toString()

    fun ensureInstallDay(ctx: Context) {
        val prefs = p(ctx)
        if (!prefs.contains("install_day")) prefs.edit().putString("install_day", day()).apply()
    }

    fun addWatched(ctx: Context, ms: Long) {
        val prefs = p(ctx)
        val k = "w_" + day()
        prefs.edit().putLong(k, prefs.getLong(k, 0L) + ms).apply()
    }

    fun updateLongest(ctx: Context, sessionMs: Long) {
        val prefs = p(ctx)
        val k = "l_" + day()
        if (sessionMs > prefs.getLong(k, 0L)) prefs.edit().putLong(k, sessionMs).apply()
    }

    fun addBreak(ctx: Context) {
        val prefs = p(ctx)
        val k = "b_" + day()
        prefs.edit().putInt(k, prefs.getInt(k, 0) + 1).apply()
    }

    fun addSession(ctx: Context) {
        val prefs = p(ctx)
        val k = "s_" + day()
        prefs.edit().putInt(k, prefs.getInt(k, 0) + 1).apply()
    }

    fun markOver(ctx: Context) {
        p(ctx).edit().putBoolean("o_" + day(), true).apply()
    }

    fun watchedMs(ctx: Context, offset: Long = 0): Long = p(ctx).getLong("w_" + day(offset), 0L)
    fun longestMs(ctx: Context, offset: Long = 0): Long = p(ctx).getLong("l_" + day(offset), 0L)
    fun breaks(ctx: Context, offset: Long = 0): Int = p(ctx).getInt("b_" + day(offset), 0)
    fun sessions(ctx: Context, offset: Long = 0): Int = p(ctx).getInt("s_" + day(offset), 0)
    private fun over(ctx: Context, offset: Long): Boolean = p(ctx).getBoolean("o_" + day(offset), false)

    fun weekMs(ctx: Context, weeksAgo: Int = 0): Long =
        (0L until 7L).sumOf { watchedMs(ctx, it + 7L * weeksAgo) }

    /** Days in a row (including today) where no session went past the limit + 5 min. */
    fun streak(ctx: Context): Int {
        val install = p(ctx).getString("install_day", day()) ?: day()
        var n = 0
        var offset = 0L
        while (offset < 3650) {
            val d = day(offset)
            if (d < install) break
            if (over(ctx, offset)) break
            n++
            offset++
        }
        return n
    }
}
