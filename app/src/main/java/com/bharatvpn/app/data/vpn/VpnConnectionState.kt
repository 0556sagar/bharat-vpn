package com.bharatvpn.app.data.vpn

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
 * In-memory, bounded diagnostics shared by the VPN service and Compose UI.
 * Sensitive authentication material is redacted before a line is retained.
 */
object VpnConnectionState {
    private const val MAX_LOG_LINES = 300
    private val mutableState = MutableStateFlow(VpnConnectionUiState())
    val state = mutableState.asStateFlow()

    private val mutableLogs = MutableStateFlow<List<String>>(emptyList())
    val logs = mutableLogs.asStateFlow()

    @Synchronized
    fun clearLogs() {
        mutableLogs.value = emptyList()
    }

    @Synchronized
    fun addLog(rawLine: String) {
        val safe = sanitize(rawLine).trim().take(1200)
        if (safe.isBlank()) return
        val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        mutableLogs.value = (mutableLogs.value + "[$time] $safe").takeLast(MAX_LOG_LINES)
    }

    @Synchronized
    fun publish(
        status: VpnConnectionStatus,
        serverName: String = mutableState.value.serverName,
        message: String
    ) {
        mutableState.value = VpnConnectionUiState(status, serverName, message)
        addLog("STATE $status — $message")
    }

    private fun sanitize(input: String): String {
        var value = input
            .replace(Regex("(?i)(password|passwd|auth-token|private-key|client-key)(\\s*[=:]\\s*)[^\\s,;]+")) {
                "${it.groupValues[1]}${it.groupValues[2]}[REDACTED]"
            }
            .replace(Regex("(?i)(username)(\\s*[=:]\\s*)[^\\s,;]+")) {
                "${it.groupValues[1]}${it.groupValues[2]}[REDACTED]"
            }
        if (value.contains("-----BEGIN", ignoreCase = true) ||
            value.contains("PRIVATE KEY", ignoreCase = true) ||
            value.contains("<auth-user-pass>", ignoreCase = true)
        ) return "[Sensitive key or authentication block omitted]"
        return value
    }
}
