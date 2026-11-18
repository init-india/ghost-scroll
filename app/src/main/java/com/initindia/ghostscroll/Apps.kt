package com.initindia.ghostscroll

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

/** Decides which apps are watched (SPEC.md §5). */
object Apps {
    /** Short video, social and dating apps watched by default. */
    val WATCHED_DEFAULT = setOf(
        // Short video
        "com.google.android.youtube", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
        "video.like", "in.mohalla.video", "com.eterno.shortvideos", "com.next.innovation.takatak",
        "com.kwai.video", "com.kwai.bulldog",
        // Social
        "com.instagram.android", "com.facebook.katana", "com.facebook.lite", "com.snapchat.android",
        "com.twitter.android", "com.instagram.barcelona", "com.pinterest", "com.reddit.frontpage",
        "in.mohalla.sharechat", "com.tumblr",
        // Dating
        "com.tinder", "com.bumble.app", "co.hinge.app", "com.okcupid.okcupid", "com.badoo.mobile",
        "com.ftw_and_co.happn", "com.coffeemeetsbagel", "com.p1.mobile.putong", "com.aisle.app",
        "com.trulymadly.android.app", "com.grindrapp.android"
    )

    /** Educational apps that Android may label as games but are never watched. */
    private val EDUCATIONAL = setOf(
        "org.khankids.android", "mobi.abcmouse.academy_goo", "com.duolingo", "org.khanacademy.android"
    )

    private val gameCache = HashMap<String, Boolean>()

    fun isGame(ctx: Context, pkg: String): Boolean = gameCache.getOrPut(pkg) {
        try {
            val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
            ai.category == ApplicationInfo.CATEGORY_GAME
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun watchedByDefault(ctx: Context, pkg: String): Boolean {
        if (pkg == ctx.packageName) return false
        if (pkg in EDUCATIONAL) return false
        if (pkg in WATCHED_DEFAULT) return true
        return isGame(ctx, pkg)
    }

    fun isWatched(ctx: Context, pkg: String, prefs: Prefs): Boolean {
        if (pkg == ctx.packageName) return false
        if (pkg in prefs.forceUseful) return false
        if (pkg in prefs.forceWatched) return true
        return watchedByDefault(ctx, pkg)
    }
}
