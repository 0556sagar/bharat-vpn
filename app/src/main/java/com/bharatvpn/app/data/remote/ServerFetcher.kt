package com.bharatvpn.app.data.remote

import android.content.Context
import com.bharatvpn.app.data.vpn.ServerInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Loads VPN Gate's public OpenVPN directory.
 * India is preferred; when it has no listed relays, nearby Asian countries are shown first.
 * VPN Gate relays are volunteer-operated and availability is not guaranteed.
 */
class ServerFetcher private constructor() {
    companion object {
        private const val DIRECTORY_URL = "https://www.vpngate.net/api/iphone/"
        private val COUNTRY_PRIORITY = listOf(
            "IN", "SG", "BD", "NP", "TH", "MY", "ID", "LK", "KH", "VN", "PH", "JP", "KR", "TW", "HK"
        ).withIndex().associate { it.value to it.index }

        @Volatile private var instance: ServerFetcher? = null

        fun getInstance(): ServerFetcher =
            instance ?: synchronized(this) {
                instance ?: ServerFetcher().also { instance = it }
            }
    }

    suspend fun fetchAllServers(context: Context): List<ServerInfo> = withContext(Dispatchers.IO) {
        val connection = (URL(DIRECTORY_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "BharatVPN-Gaming/1.0 (Android)")
            setRequestProperty("Accept", "text/csv,text/plain,*/*")
            setRequestProperty("Cache-Control", "no-cache")
        }

        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IllegalStateException("VPN Gate directory returned HTTP $responseCode")
            }

            val csv = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseServers(csv)
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseServers(csv: String): List<ServerInfo> {
        val lines = csv.lineSequence()
            .map { it.trim().removeSuffix("\r") }
            .filter { it.isNotBlank() && !it.startsWith("*") }
            .toList()

        val headerLine = lines.firstOrNull { it.startsWith("#HostName") }
            ?: throw IllegalStateException("VPN Gate returned an unexpected CSV format.")

        val headers = parseCsvLine(headerLine).mapIndexed { index, name ->
            name.trim().removePrefix("#").lowercase() to index
        }.toMap()

        fun column(name: String): Int = headers[name.lowercase()] ?: -1

        val hostIndex = column("HostName")
        val ipIndex = column("IP")
        val pingIndex = column("Ping")
        val countryIndex = column("CountryLong")
        val countryCodeIndex = column("CountryShort")
        val configIndex = column("OpenVPN_ConfigData_Base64")

        if (hostIndex < 0 || ipIndex < 0 || countryIndex < 0 ||
            countryCodeIndex < 0 || configIndex < 0
        ) {
            throw IllegalStateException("VPN Gate CSV is missing required server columns.")
        }

        return lines.asSequence()
            .filterNot { it == headerLine }
            .mapNotNull { line ->
                val fields = parseCsvLine(line)
                val maxIndex = maxOf(hostIndex, ipIndex, countryIndex, countryCodeIndex, configIndex)
                if (fields.size <= maxIndex) return@mapNotNull null

                val countryName = fields[countryIndex].trim()
                val countryCode = fields[countryCodeIndex].trim().uppercase()
                val host = fields[hostIndex].trim()
                val ip = fields[ipIndex].trim()
                val config = fields[configIndex].trim()
                if (countryName.isBlank() || countryCode.isBlank() ||
                    host.isBlank() || ip.isBlank() || config.isBlank()
                ) return@mapNotNull null

                ServerInfo(
                    address = ip,
                    port = 0,
                    configBase64 = config,
                    serverName = host,
                    city = countryName,
                    countryCode = countryCode,
                    protocol = "OpenVPN",
                    ping = pingIndex.takeIf { it >= 0 }
                        ?.let { fields.getOrNull(it)?.trim()?.toFloatOrNull() } ?: 0f
                )
            }
            .distinctBy { it.address }
            .sortedWith(
                compareBy<ServerInfo> { COUNTRY_PRIORITY[it.countryCode] ?: Int.MAX_VALUE }
                    .thenBy { if (it.ping > 0f) it.ping else Float.MAX_VALUE }
            )
            .toList()
    }

    /** CSV parser supporting quoted fields and escaped quote characters. */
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
