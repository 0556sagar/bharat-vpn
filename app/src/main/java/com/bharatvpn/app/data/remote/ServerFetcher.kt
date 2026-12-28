package com.bharatvpn.app.data.remote

import android.content.Context
import android.util.Base64
import com.bharatvpn.app.data.vpn.ServerInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

/**
 * Loads VPN Gate's public OpenVPN directory and actively checks TCP endpoints.
 * Directory ping is only a directory-provided estimate; it is not proof that a
 * volunteer relay is accepting connections.
 */
class ServerFetcher private constructor() {
    companion object {
        private const val DIRECTORY_URL = "https://www.vpngate.net/api/iphone/"
        private const val TCP_CONNECT_TIMEOUT_MS = 1_800
        private const val MAX_PROBE_CANDIDATES = 120
        private const val MAX_PARALLEL_PROBES = 12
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
        val csv = java.net.URL(DIRECTORY_URL).openConnection().let { raw ->
            val connection = raw as java.net.HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 20_000
                connection.readTimeout = 30_000
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("User-Agent", "BharatVPN-Gaming/1.1 (Android)")
                connection.setRequestProperty("Accept", "text/csv,text/plain,*/*")
                connection.setRequestProperty("Cache-Control", "no-cache")
                val responseCode = connection.responseCode
                if (responseCode !in 200..299) {
                    throw IllegalStateException("VPN Gate directory returned HTTP $responseCode")
                }
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }

        val allServers = parseServers(csv)
        if (allServers.isEmpty()) return@withContext emptyList()

        // Keep the complete directory in the UI. Probe a country-balanced sample
        // so early countries cannot crowd Japan and other regions out.
        val probeCandidates = selectProbeCandidates(allServers)
        val semaphore = Semaphore(MAX_PARALLEL_PROBES)
        val checked = coroutineScope {
            probeCandidates.map { server ->
                async(Dispatchers.IO) {
                    semaphore.withPermit { checkReachability(server) }
                }
            }.awaitAll()
        }
        val checkedByProfile = checked.associateBy { it.configBase64 }
        val merged = allServers.map { server -> checkedByProfile[server.configBase64] ?: server }

        // Responsive TCP relays sort first; untested entries remain visible and searchable.
        merged.sortedWith(
            compareBy<ServerInfo> { when (it.isReachable) { true -> 0; null -> 1; false -> 2 } }
                .thenBy { COUNTRY_PRIORITY[it.countryCode] ?: Int.MAX_VALUE }
                .thenBy { it.measuredLatencyMs ?: Long.MAX_VALUE }
                .thenBy { if (it.ping > 0f) it.ping else Float.MAX_VALUE }
        )
    }

    private fun selectProbeCandidates(servers: List<ServerInfo>): List<ServerInfo> {
        val countryQueues = servers
            .groupBy { it.countryCode }
            .values
            .map { countryServers ->
                countryServers.sortedBy { if (it.ping > 0f) it.ping else Float.MAX_VALUE }
            }
        val selected = ArrayList<ServerInfo>(MAX_PROBE_CANDIDATES)
        var index = 0
        while (selected.size < MAX_PROBE_CANDIDATES) {
            var addedThisRound = false
            for (countryServers in countryQueues) {
                val candidate = countryServers.getOrNull(index) ?: continue
                selected += candidate
                addedThisRound = true
                if (selected.size >= MAX_PROBE_CANDIDATES) break
            }
            if (!addedThisRound) break
            index++
        }
        return selected
    }

    private data class RemoteEndpoint(val host: String, val port: Int, val transport: String)

    private fun checkReachability(server: ServerInfo): ServerInfo {
        val endpoint = runCatching {
            val config = String(Base64.decode(server.configBase64, Base64.DEFAULT), Charsets.UTF_8)
            parseEndpoint(config, server.address)
        }.getOrNull() ?: return server.copy(isReachable = null)

        if (!endpoint.transport.startsWith("tcp")) {
            return server.copy(
                port = endpoint.port,
                protocol = "OpenVPN UDP",
                isReachable = null
            )
        }

        val start = System.nanoTime()
        val reachable = runCatching {
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.connect(
                    InetSocketAddress(endpoint.host, endpoint.port),
                    TCP_CONNECT_TIMEOUT_MS
                )
                true
            }
        }.getOrDefault(false)
        val latency = if (reachable) {
            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
        } else {
            null
        }

        return server.copy(
            address = endpoint.host,
            port = endpoint.port,
            protocol = "OpenVPN TCP",
            isReachable = reachable,
            measuredLatencyMs = latency
        )
    }

    private fun parseEndpoint(config: String, fallbackHost: String): RemoteEndpoint {
        var globalTransport = ""
        val remotes = mutableListOf<RemoteEndpoint>()

        config.lineSequence().forEach { raw ->
            val line = raw.substringBefore("#").substringBefore(";").trim()
            if (line.isBlank()) return@forEach
            val parts = line.split(Regex("\\s+"))
            when (parts[0].lowercase()) {
                "proto" -> if (parts.size > 1) globalTransport = parts[1].lowercase()
                "remote" -> if (parts.size >= 2) {
                    val host = parts[1].trim()
                    val port = parts.getOrNull(2)?.toIntOrNull() ?: 1194
                    val transport = parts.getOrNull(3)?.lowercase()
                        ?.takeIf { it.startsWith("tcp") || it.startsWith("udp") }
                        ?: globalTransport
                    if (host.isNotBlank() && port in 1..65535) {
                        remotes += RemoteEndpoint(host, port, transport)
                    }
                }
            }
        }

        val resolvedRemotes = remotes.map { remote ->
            if (remote.transport.isBlank()) remote.copy(transport = globalTransport) else remote
        }
        val chosen = resolvedRemotes.firstOrNull { it.transport.startsWith("tcp") }
            ?: resolvedRemotes.firstOrNull()
            ?: throw IllegalArgumentException("No usable remote endpoint in OpenVPN profile.")
        return chosen.copy(host = chosen.host.ifBlank { fallbackHost })
    }

    internal fun parseServers(csv: String): List<ServerInfo> {
        val lines = csv.lineSequence()
            .map { it.trim().removeSuffix("\\r") }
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
            .distinctBy { it.configBase64 }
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
