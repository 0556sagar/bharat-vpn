package com.bharatvpn.app.overlay

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log

/**
 * Overlay service placeholder. Live ping metrics are not displayed until a
 * real VPN transport and measurement source are implemented.
 */
class OverlayPingService : Service() {
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.w(TAG, "Ping overlay is unavailable until a live connection metric source exists.")
        stopSelf(startId)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "OverlayPingService"
    }
}
