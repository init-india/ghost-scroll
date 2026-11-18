package com.initindia.ghostscroll

/** What the service is doing right now, shown on the app's home screen so the user can see it works. */
object Live {
    @Volatile var running = false
    @Volatile var pkg: String? = null
    @Volatile var watched = false
    @Volatile var sessionMs = 0L
    @Volatile var lastTick = 0L
    @Volatile var uiRefreshes = 0
    @Volatile var resumes = 0
    @Volatile var lastUiKey = -1
}
