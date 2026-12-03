package com.initindia.ghostscroll

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts Ghost Scroll after the phone restarts or the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Permissions.allGranted(context)) GhostScrollService.start(context)
    }
}
