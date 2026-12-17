package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Reliable BroadcastReceiver dedicated to stopping Athan playback and dismissing
 * its notification immediately (works on Android 12–15 even when the app is backgrounded
 * or locked, and handles both the "إيقاف الأذان" action button and swipe-to-dismiss).
 */
class AthanStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action == null || action == AthanPlaybackService.ACTION_STOP_ATHAN) {
            AthanPlaybackService.stopAthan(context)
        }
    }
}
