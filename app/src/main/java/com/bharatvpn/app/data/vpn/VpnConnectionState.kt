package com.bharatvpn.app.data.vpn

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VpnConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    FAILED
}

data class VpnConnectionUiState(
    val status: VpnConnectionStatus = VpnConnectionStatus.DISCONNECTED,
    val serverName: String = "",
    val message: String = "Not connected"
)

/**
 * UI state is updated only from service lifecycle and OpenVPN Core events.
 * In particular, CONNECTED is emitted only after Core reports CONNECTED.
 */
object VpnConnectionState {
    private val mutableState = MutableStateFlow(VpnConnectionUiState())
    val state = mutableState.asStateFlow()

    fun publish(
        status: VpnConnectionStatus,
        serverName: String = mutableState.value.serverName,
        message: String
    ) {
        mutableState.value = VpnConnectionUiState(status, serverName, message)
    }
}
