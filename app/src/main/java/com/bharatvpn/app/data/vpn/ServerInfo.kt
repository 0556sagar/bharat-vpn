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
    val isWhitelistMode: Boolean = true, // true = games only, false = all apps
    val isSelected: Boolean = false
) {
    // Color code based on ping quality
    val pingColor: Int
        get = when {
            ping < 60f -> 0xFF00C951 // Emerald Green
            ping < 110f -> 0xFFED9D00 // Amber/Yellow
            else -> 0xFFFF4444 // Red
        }

    // Status text for ping
    val pingStatus: String
        get = when {
            ping < 60f -> "Excellent"
            ping < 110f -> "Good"
            ping < 150f -> "Fair"
            else -> "Poor"
        }
}