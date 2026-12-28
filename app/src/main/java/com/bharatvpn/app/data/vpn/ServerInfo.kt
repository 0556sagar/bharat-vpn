package com.bharatvpn.app.data.vpn

data class ServerInfo(
    val address: String,
    val port: Int,
    val configBase64: String,
    val serverName: String,
    val city: String,
    val countryCode: String = "IN",
    val protocol: String = "SOCKS5_UDP",
    val ping: Float = 0f,
    val jitter: Float = 0f,
    val packetLoss: Float = 0f,
    val isWhitelistMode: Boolean = true,
    val isSelected: Boolean = false,
    /** null means the transport cannot be safely probed (for example UDP). */
    val isReachable: Boolean? = null,
    /** Measured TCP connect time, not the directory's reported ping. */
    val measuredLatencyMs: Long? = null
) {
    val pingColor: Int
        get() = when {
            ping < 60f -> 0xFF00C951.toInt()
            ping < 110f -> 0xFFED9D00.toInt()
            else -> 0xFFFF4444.toInt()
        }

    val pingStatus: String
        get() = when {
            ping < 60f -> "Excellent"
            ping < 110f -> "Good"
            ping < 150f -> "Fair"
            else -> "Poor"
        }
}
