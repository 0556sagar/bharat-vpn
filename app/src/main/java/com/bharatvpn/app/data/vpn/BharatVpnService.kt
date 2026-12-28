package com.bharatvpn.app.data.vpn

import android.content.Context
import android.net.VpnService
import com.bharatvpn.app.data.remote.ServerFetcher
import com.bharatvpn.app.ui.overlay.OverlayPingService

// Companion object for VPN service callbacks and state management
object VpnState {
    const val STATE_DISCONNECTED = 0
    const val STATE_CONNECTING = 1
    const val STATE_CONNECTED = 2
    const val STATE_ERROR = 3
}

abstract class BharatVpnService : VpnService() {

    abstract fun onStateChanged(state: Int)
    abstract fun onServerSelected(server: ServerInfo)
    abstract fun onConnectionError(error: String)

    private var currentState = VpnState.STATE_DISCONNECTED
    private var selectedServer: ServerInfo? = null

    fun getCurrentState(): Int = currentState

    // Connect to the selected VPN server
    fun connectToServer(context: Context, server: ServerInfo) {
        selectedServer = server
        currentState = VpnState.STATE_CONNECTING
        onStateChanged(VpnState.STATE_CONNECTING)

        val intent = android.content.Intent(context, BharatVpnService::class.java)
        intent.action = "com.bharatvpn.app.CONNECT"
        intent.putExtra("server_address", server.address)
        intent.putExtra("server_port", server.port)
        intent.putExtra("server_config_base64", server.configBase64)

        // Build the VPN interface configuration
        builder = VpnService.Builder()
            .setSession("bharatvpn-gaming")
            .addAddress("10.0.0.2", 24)
            .addDns("1.1.1.1")
            .addRoute("0.0.0.0", "0.0.0.0") // Default route
            .setMtu(1380) // Optimal mobile MTU

        // Apply split tunneling - whitelist mode by default
        // Only game traffic and IP checker go through VPN
        if (server.isWhitelistMode) {
            builder.setAllowedApplications(
                VpnService.ALLOWED_APPLICATIONS_WHITELIST
            )
        }

        // Connect with the configured builder
        connect(builder.build()) { success ->
            if (success) {
                currentState = VpnState.STATE_CONNECTED
                onStateChanged(VpnState.STATE_CONNECTED)
                onServerSelected(server)
            } else {
                currentState = VpnState.STATE_ERROR
                onConnectionError("Failed to establish VPN connection")
                onStateChanged(VpnState.STATE_ERROR)
            }
        }
    }

    // Disconnect the VPN tunnel
    fun disconnectVpn() {
        currentState = VpnState.STATE_DISCONNECTED
        onStateChanged(VpnState.STATE_DISCONNECTED)
        selectedServer = null
        // Android VpnService built-in disconnect
        // This will be called from the callback after disconnect()
        try {
            java.lang.reflect.Method(VpnService::class.java, "disconnect").invoke(this)
        } catch (e: Exception) {
            // Fallback: stop the service
            stopSelf()
        }
    }

    // Check if VPN is currently connected
    fun isVpnConnected(): Boolean = isConnected
}