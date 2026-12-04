package com.initindia.ghostscroll

/** What the service is doing right now, shown on the app's home screen so the user can see it works. */
object Live {
    @Volatile var running = false
    @Volatile var pkg: String? = null
    @Volatile var watched = false
    @Volatile var sessionMs = 0L
    @Volatile var lastTick = 0L
    /** Session time (ms) when Scrolly's next flight is due, or -1 if none is planned. */
    @Volatile var nextFlightInMs = -1L
    @Volatile var limitMs = 0L
    @Volatile var useful = false
    @Volatile var demo = false
    /** Result of the last flight, shown on the home screen: "shown at 21:35" or the reason it failed. */
    @Volatile var lastFlight: String? = null
    @Volatile var lastFlightOk = true
    /** Requests from the home screen, handled by the service on its next tick. */
    @Volatile var testFlightRequested = false
    @Volatile var resumeRequested = false
}
