package com.bharatvpn.app.data.vpn

import android.content.Intent
import android.net.VpnService
import android.util.Log

object VpnState {
    const val STATE_DISCONNECTED = 0
    const val STATE_CONNECTING = 1
    const val STATE_CONNECTED = 2
    const val STATE_ERROR = 3
}

/**
 * Android VPN service shell. It intentionally does not establish a tunnel:
 * a protocol-specific authenticated transport must be implemented first.
 */
class BharatVpnService : VpnService() {
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.w(TAG, "No VPN transport is configured; refusing to create a non-functional tunnel.")
        stopSelf(startId)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?) = super.onBind(intent)

    companion object {
        private const val TAG = "BharatVpnService"
    }
}
