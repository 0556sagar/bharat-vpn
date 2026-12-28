package com.bharatvpn.app.data.remote

import android.content.Context
import com.bharatvpn.app.data.vpn.ServerInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reads the official VPN Gate public relay CSV and returns only currently
 * advertised India (IN) OpenVPN relays. These are volunteer-operated servers.
 */
class ServerFetcher private constructor() {
    companion object {
        private const val DIRECTORY_URL = "https://www.vpngate.net/api/iphone/"

        @Volatile private var instance: ServerFetcher? = null

        fun getInstance(): ServerFetcher =
            instance ?: synchronized(this) {
                instance ?: ServerFetcher().also { instance = it }
            }
    }

    suspend fun fetchAllServers(context: Context): List<ServerInfo> = withContext(Dispatchers.IO) {
        val connection = (URL(DIRECTORY_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", "BharatVPN-Gaming/1.0")
            setRequestProperty("Accept", "text/plain")
        }

        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("VPN Gate directory returned HTTP ${connection.responseCode}")
            }

            val csv = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseIndiaServers(csv)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseIndiaServers(csv: String): List<ServerInfo> {
        val result = mutableListOf<ServerInfo>()
        var headerFound = false

        csv.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("*")) return@forEach

            if (!headerFound) {
                if (line.startsWith("#HostName")) headerFound = true
                return@forEach
            }

            val fields = parseCsvLine(line)
            if (fields.size < 15) return@forEach

            val countryCode = fields[6].trim().uppercase()
            val countryName = fields[5].trim()
            if (countryCode != "IN" && !countryName.equals("India", ignoreCase = true)) {
                return@forEach
            }

            val ip = fields[1].trim()
            val config = fields[14].trim()
            if (ip.isBlank() || config.isBlank()) return@forEach

            result += ServerInfo(
                address = ip,
                port = 0,
                configBase64 = config,
                serverName = fields[0].trim().ifBlank { "India VPN server" },
                city = countryName.ifBlank { "India" },
                countryCode = "IN",
                protocol = "OpenVPN",
                ping = fields[3].toFloatOrNull() ?: 0f
            )
        }

        return result.distinctBy { it.address }.sortedBy { it.ping }
    }

    /** Small RFC-4180-compatible CSV row parser (including quoted commas). */
    private fun parseCsvLine(line: String): List<String> {
        val values = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var index = 0

        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && quoted && index + 1 < line.length && line[index + 1] == '"' -> {
                    cell.append('"')
                    index++
                }
                char == '"' -> quoted = !quoted
                char == ',' && !quoted -> {
                    values += cell.toString()
                    cell.setLength(0)
                }
                else -> cell.append(char)
            }
            index++
        }

        values += cell.toString()
        return values
    }
}
