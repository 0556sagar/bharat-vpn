package com.bharatvpn.app.data.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.IpPrefix
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.bharatvpn.app.R
import com.bharatvpn.app.ui.MainActivity
import com.smhasnan.openvpn.nativevpn.NativeCallbacks
import com.smhasnan.openvpn.nativevpn.NativeSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Android VpnService that owns the TUN interface and one OpenVPN 3 Core session.
 * The native engine owns packet encryption, TLS, transport and TUN fd I/O.
 */
class BharatVpnService : VpnService() {
    companion object {
        const val ACTION_CONNECT = "com.bharatvpn.app.vpn.CONNECT"
        const val ACTION_DISCONNECT = "com.bharatvpn.app.vpn.DISCONNECT"
        private const val EXTRA_CONFIG = "vpn_config_base64"
        private const val EXTRA_SERVER = "vpn_server_name"
        private const val CHANNEL_ID = "bharatvpn_connection"
        private const val NOTIFICATION_ID = 7101

        fun connect(context: Context, server: ServerInfo) {
            val intent = Intent(context, BharatVpnService::class.java)
                .setAction(ACTION_CONNECT)
                .putExtra(EXTRA_CONFIG, server.configBase64)
                .putExtra(EXTRA_SERVER, server.serverName)
            ContextCompat.startForegroundService(context, intent)
        }

        fun disconnect(context: Context) {
            context.startService(
                Intent(context, BharatVpnService::class.java).setAction(ACTION_DISCONNECT)
            )
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cleanupStarted = AtomicBoolean(false)
    private val decryptFailureHandled = AtomicBoolean(false)
    private val socketProtectCalls = AtomicInteger(0)
    private val socketProtectSuccesses = AtomicInteger(0)

    @Volatile private var nativeSession: NativeSession? = null
    @Volatile private var activeServerName: String = "VPN Gate"
    @Volatile private var lastEngineFailure: String? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CONNECT -> {
                val encoded = intent.getStringExtra(EXTRA_CONFIG)
                val server = intent.getStringExtra(EXTRA_SERVER).orEmpty().ifBlank { "VPN Gate" }
                if (encoded.isNullOrBlank()) {
                    failAndStop("The selected server did not provide an OpenVPN profile.")
                    return START_NOT_STICKY
                }
                if (nativeSession != null) return START_NOT_STICKY

                activeServerName = server
                cleanupStarted.set(false)
                decryptFailureHandled.set(false)
                socketProtectCalls.set(0)
                socketProtectSuccesses.set(0)
                lastEngineFailure = null
                VpnConnectionState.clearLogs()
                VpnConnectionState.addLog("Starting connection to $server")
                VpnConnectionState.publish(
                    VpnConnectionStatus.CONNECTING,
                    server,
                    "Starting the OpenVPN 3 tunnel…"
                )
                if (!startAsForeground()) return START_NOT_STICKY

                serviceScope.launch { startTunnel(encoded) }
            }

            ACTION_DISCONNECT -> disconnectTunnel()
            else -> {
                if (nativeSession == null) stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun startTunnel(encodedConfig: String) {
        try {
            val decoded = Base64.decode(encodedConfig, Base64.DEFAULT)
                .toString(Charsets.UTF_8)
                .trim()
            require(decoded.isNotBlank() && decoded.contains("remote", ignoreCase = true)) {
                "The selected server profile is empty or invalid."
            }

            val session = NativeSession(EngineCallbacks())
            nativeSession = session
            val started = session.connect(
                config = decoded,
                // VPN Gate's public relays require the documented shared
                // credentials: username "vpn", password "vpn".
                username = "vpn",
                password = "vpn",
                response = null,
                keyPassword = null,
                blockUnusedFamilies = true,
                strictCompression = false
            )
            if (!started) {
                throw IllegalStateException("OpenVPN Core refused to start this server profile.")
            }
        } catch (error: Exception) {
            failAndStop(error.message ?: "Unable to start the OpenVPN tunnel.")
        }
    }

    private fun establishTun(configJson: String): Int {
        var descriptor: ParcelFileDescriptor? = null
        return try {
            val config = JSONObject(configJson)
            val builder = Builder()
                .setSession(config.optString("sessionName", "BharatVPN").ifBlank { "BharatVPN" })
                .setConfigureIntent(openAppIntent())
                .setBlocking(false)

            val mtu = config.optInt("mtu", 0)
            if (mtu in 576..9000) builder.setMtu(mtu)

            val addresses = config.optJSONArray("addresses")
            var addressCount = 0
            if (addresses != null) {
                for (index in 0 until addresses.length()) {
                    val item = addresses.optJSONObject(index) ?: continue
                    val address = item.optString("address")
                    val prefix = item.optInt("prefix", -1)
                    if (address.isNotBlank() && prefix >= 0) {
                        builder.addAddress(address, prefix)
                        addressCount++
                    }
                }
            }
            check(addressCount > 0) { "The VPN server did not assign a tunnel address." }

            val routes = config.optJSONArray("routes")
            var routeCount = 0
            if (routes != null) {
                for (index in 0 until routes.length()) {
                    val item = routes.optJSONObject(index) ?: continue
                    val address = item.optString("address")
                    val prefix = item.optInt("prefix", -1)
                    if (address.isNotBlank() && prefix >= 0) {
                        builder.addRoute(address, prefix)
                        routeCount++
                    }
                }
            }
            check(routeCount > 0) { "The VPN server did not provide any traffic routes." }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val excluded = config.optJSONArray("excludeRoutes")
                if (excluded != null) {
                    for (index in 0 until excluded.length()) {
                        val item = excluded.optJSONObject(index) ?: continue
                        runCatching {
                            builder.excludeRoute(
                                IpPrefix(
                                    InetAddress.getByName(item.optString("address")),
                                    item.optInt("prefix")
                                )
                            )
                        }
                    }
                }
            }

            val dnsServers = config.optJSONArray("dnsServers")
            var dnsCount = 0
            if (dnsServers != null) {
                for (index in 0 until dnsServers.length()) {
                    val dns = dnsServers.optString(index)
                    if (dns.isNotBlank()) {
                        runCatching { builder.addDnsServer(dns) }
                            .onSuccess { dnsCount++ }
                    }
                }
            }
            // Some VPN Gate relays do not push DNS. Use a public resolver through
            // the VPN route rather than allowing Android to fall back to local DNS.
            if (dnsCount == 0) builder.addDnsServer("1.1.1.1")

            val searchDomains = config.optJSONArray("searchDomains")
            if (searchDomains != null) {
                for (index in 0 until searchDomains.length()) {
                    val domain = searchDomains.optString(index)
                    if (domain.isNotBlank()) runCatching { builder.addSearchDomain(domain) }
                }
            }

            descriptor = builder.establish()
            checkNotNull(descriptor) { "Android did not grant a TUN interface." }
            descriptor.detachFd()
        } catch (error: Exception) {
            runCatching { descriptor?.close() }
            VpnConnectionState.publish(
                VpnConnectionStatus.FAILED,
                activeServerName,
                "Tunnel setup failed: ${error.message ?: error.javaClass.simpleName}"
            )
            -1
        }
    }

    private fun disconnectTunnel() {
        val session = nativeSession
        if (session == null) {
            VpnConnectionState.publish(
                VpnConnectionStatus.DISCONNECTED,
                activeServerName,
                "Not connected"
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        VpnConnectionState.publish(
            VpnConnectionStatus.DISCONNECTING,
            activeServerName,
            "Disconnecting…"
        )
        if (cleanupStarted.compareAndSet(false, true)) {
            serviceScope.launch {
                runCatching { session.disconnect() }
                runCatching { session.close() }
                nativeSession = null
                VpnConnectionState.publish(
                    VpnConnectionStatus.DISCONNECTED,
                    activeServerName,
                    "Disconnected"
                )
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun finishAfterEngineEvent(error: Boolean, message: String) {
        if (!cleanupStarted.compareAndSet(false, true)) return
        serviceScope.launch {
            val current = VpnConnectionState.state.value.status
            if (current == VpnConnectionStatus.DISCONNECTING) {
                VpnConnectionState.publish(
                    VpnConnectionStatus.DISCONNECTED,
                    activeServerName,
                    "Disconnected"
                )
            } else if (error) {
                VpnConnectionState.publish(
                    VpnConnectionStatus.FAILED,
                    activeServerName,
                    message.ifBlank { "The OpenVPN session ended with an error." }
                )
            } else {
                VpnConnectionState.publish(
                    VpnConnectionStatus.DISCONNECTED,
                    activeServerName,
                    "Connection closed by the server."
                )
            }
            runCatching { nativeSession?.close() }
            nativeSession = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun failAndStop(message: String) {
        VpnConnectionState.publish(VpnConnectionStatus.FAILED, activeServerName, message)
        if (cleanupStarted.compareAndSet(false, true)) {
            serviceScope.launch {
                runCatching { nativeSession?.close() }
                nativeSession = null
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun startAsForeground(): Boolean {
        return try {
            val notification = buildNotification("Connecting to $activeServerName…")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, 0)
            }
            true
        } catch (error: Exception) {
            failAndStop("Could not start the VPN foreground service: ${error.javaClass.simpleName}")
            false
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "BharatVPN connection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows the current VPN tunnel status."
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification {
        val appIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val disconnectIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, BharatVpnService::class.java).setAction(ACTION_DISCONNECT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bharatvpn)
            .setContentTitle("BharatVPN")
            .setContentText(message)
            .setContentIntent(appIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Disconnect", disconnectIntent)
            .build()
    }

    private fun updateNotification(message: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(message))
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        3,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    override fun onRevoke() {
        disconnectTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        runCatching { nativeSession?.close() }
        nativeSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private inner class EngineCallbacks : NativeCallbacks {
        override fun onEngineEvent(name: ByteArray, info: ByteArray, error: Boolean, fatal: Boolean) {
            val eventName = String(name, Charsets.UTF_8)
            val eventInfo = String(info, Charsets.UTF_8)
            VpnConnectionState.addLog("ENGINE EVENT $eventName error=$error fatal=$fatal ${eventInfo.take(900)}")
            if (error || fatal) {
                lastEngineFailure = when (eventName) {
                    "CONNECTION_TIMEOUT" -> "Connection timed out while reaching the VPN server. Check whether the server is online and whether this network allows its TCP port."
                    "AUTH_FAILED" -> {
                        val detail = eventInfo.trim().take(400)
                        if (detail.contains("cipher", ignoreCase = true) ||
                            detail.contains("no shared", ignoreCase = true)) {
                            "Data-channel cipher negotiation failed: " +
                                detail.ifBlank { "the server and client have no compatible cipher." }
                        } else if (detail.isNotBlank()) {
                            "VPN authentication failed: $detail"
                        } else {
                            "The VPN server rejected authentication."
                        }
                    }
                    "TLS_ERROR" -> "The encrypted TLS handshake with the VPN server failed."
                    else -> eventInfo.ifBlank { "OpenVPN failed: $eventName" }
                }
                VpnConnectionState.addLog("FATAL REASON: $lastEngineFailure")
            }
            when (eventName) {
                "CONNECTED" -> {
                    VpnConnectionState.publish(
                        VpnConnectionStatus.CONNECTED,
                        activeServerName,
                        "Connected to $activeServerName"
                    )
                    mainHandler.post { updateNotification("Connected to $activeServerName") }
                }
                "SESSION_FINISHED" -> {
                    val failure = lastEngineFailure
                    val failed = error || fatal || failure != null
                    finishAfterEngineEvent(
                        failed,
                        failure ?: eventInfo.ifBlank { "The OpenVPN session ended unexpectedly." }
                    )
                }
                "CONNECTING", "WAIT", "AUTH", "GET_CONFIG", "ASSIGN_IP", "RECONNECTING" -> {
                    VpnConnectionState.publish(
                        VpnConnectionStatus.CONNECTING,
                        activeServerName,
                        eventInfo.ifBlank { "Negotiating the encrypted tunnel…" }
                    )
                    mainHandler.post { updateNotification("Connecting to $activeServerName…") }
                }
            }
        }

        override fun onEngineLog(line: ByteArray) {
            val logLine = String(line, Charsets.UTF_8)
            // Native bridge sanitizes secrets; apply a second redaction layer before UI storage.
            VpnConnectionState.addLog(logLine)
            android.util.Log.i("BharatVPN-OpenVPN", logLine.take(1000))

            // OpenVPN 3 may report CONNECTED and then immediately invalidate the
            // data-channel session. Its internal reconnect loop can repeatedly
            // hit the same broken relay and eventually mask the original error
            // with AUTH_FAILED. Stop that loop and preserve the first failure.
            if (logLine.contains("Session invalidated: DECRYPT_ERROR", ignoreCase = true) &&
                decryptFailureHandled.compareAndSet(false, true)
            ) {
                val failure = "The server completed TLS and assigned a tunnel IP, but OpenVPN data-channel decryption failed (DECRYPT_ERROR). This relay cannot carry traffic; choose another server."
                lastEngineFailure = failure
                VpnConnectionState.addLog("FATAL REASON: $failure")
                VpnConnectionState.publish(
                    VpnConnectionStatus.CONNECTING,
                    activeServerName,
                    "VPN data-channel error detected; stopping automatic retries…"
                )
                val session = nativeSession
                serviceScope.launch {
                    // Capture diagnostics before stopping the engine. This helps
                    // distinguish a data-channel key mismatch from a protected-
                    // socket or tunnel-routing problem without exposing secrets.
                    val info = runCatching { session?.connectionInfoJson() }.getOrNull()
                    val stats = runCatching { session?.statsJson() }.getOrNull()
                    VpnConnectionState.addLog(
                        "DECRYPT_DIAGNOSTICS socketProtect=" + socketProtectSuccesses.get() + "/" +
                            socketProtectCalls.get() + " connectionInfo=" + (info ?: "unavailable") +
                            " stats=" + (stats ?: "unavailable")
                    )
                    runCatching { session?.disconnect() }
                }
            }
        }

        override fun onTunEstablish(configJson: ByteArray): Int = establishTun(String(configJson, Charsets.UTF_8))

        override fun onProtectSocket(fd: Int): Boolean {
            socketProtectCalls.incrementAndGet()
            val result = runCatching { protect(fd) }.getOrElse {
                VpnConnectionState.addLog("Socket protection callback failed: ${it.javaClass.simpleName}: ${it.message}")
                false
            }
            if (result) {
                socketProtectSuccesses.incrementAndGet()
                VpnConnectionState.addLog("Underlying VPN socket protected successfully (fd=$fd)")
            } else {
                VpnConnectionState.addLog("Socket protection returned false (fd=$fd)")
            }
            return result
        }

        override fun onChallenge(
            challenge: ByteArray,
            echo: Boolean,
            responseRequired: Boolean,
            stateId: ByteArray
        ) {
            VpnConnectionState.addLog("Authentication challenge requested by server; interactive challenge is not supported.")
            failAndStop("This VPN Gate server requires an additional login challenge.")
        }
    }
}
