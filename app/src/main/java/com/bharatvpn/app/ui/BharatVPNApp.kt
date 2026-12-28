package com.bharatvpn.app.ui

import android.app.Activity
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bharatvpn.app.data.remote.ServerFetcher
import com.bharatvpn.app.data.vpn.BharatVpnService
import com.bharatvpn.app.data.vpn.ServerInfo
import com.bharatvpn.app.data.vpn.VpnConnectionState
import com.bharatvpn.app.data.vpn.VpnConnectionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SERVER_REFRESH_INTERVAL_MS = 600_000L

@Composable
fun BharatVPNApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var servers by remember { mutableStateOf<List<ServerInfo>>(emptyList()) }
    var selectedServer by remember { mutableStateOf<ServerInfo?>(null) }
    var isFetching by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var autoSwitched by remember { mutableStateOf(false) }
    var pendingServer by remember { mutableStateOf<ServerInfo?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vpnState by VpnConnectionState.state.collectAsState()

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val server = pendingServer
        pendingServer = null
        if (result.resultCode == Activity.RESULT_OK && server != null) {
            BharatVpnService.connect(context, server)
        } else if (server != null) {
            VpnConnectionState.publish(
                VpnConnectionStatus.DISCONNECTED,
                server.serverName,
                "VPN permission was not granted."
            )
        }
    }

    fun connectToServer(server: ServerInfo) {
        selectedServer = server
        pendingServer = server
        val permissionIntent = VpnService.prepare(context)
        if (permissionIntent == null) {
            pendingServer = null
            BharatVpnService.connect(context, server)
        } else {
            vpnPermissionLauncher.launch(permissionIntent)
        }
    }

    fun refreshServers() {
        if (isFetching) return
        scope.launch {
            isFetching = true
            errorMessage = null
            autoSwitched = false
            try {
                val latestServers = ServerFetcher.getInstance().fetchAllServers(context)
                servers = latestServers

                val currentProfile = selectedServer?.configBase64
                val currentStillListed = currentProfile != null &&
                    latestServers.any { it.configBase64 == currentProfile }

                if (!currentStillListed) {
                    // Prefer a relay whose TCP port answered, but retain UDP and
                    // unprobed entries as a fallback instead of selecting none.
                    val replacement = latestServers.firstOrNull { it.isReachable == true }
                        ?: latestServers.firstOrNull()
                    selectedServer = replacement
                    autoSwitched = currentProfile != null && replacement != null
                } else {
                    selectedServer = latestServers.firstOrNull { it.configBase64 == currentProfile }
                }
            } catch (error: Exception) {
                errorMessage = error.message ?: "Unable to refresh the free server directory."
            } finally {
                isFetching = false
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshServers()
        while (true) {
            delay(SERVER_REFRESH_INTERVAL_MS)
            refreshServers()
        }
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("BharatVPN Gaming", style = MaterialTheme.typography.headlineSmall)
        if (vpnState.status != VpnConnectionStatus.DISCONNECTED) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    when (vpnState.status) {
                        VpnConnectionStatus.CONNECTING -> "Connecting"
                        VpnConnectionStatus.CONNECTED -> "Connected"
                        VpnConnectionStatus.DISCONNECTING -> "Disconnecting"
                        VpnConnectionStatus.FAILED -> "Connection failed"
                        VpnConnectionStatus.DISCONNECTED -> "Disconnected"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (vpnState.status == VpnConnectionStatus.CONNECTED)
                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(vpnState.message, style = MaterialTheme.typography.bodySmall)
                if (vpnState.status == VpnConnectionStatus.CONNECTING ||
                    vpnState.status == VpnConnectionStatus.CONNECTED
                ) {
                    TextButton(onClick = { BharatVpnService.disconnect(context) }) {
                        Text("Disconnect")
                    }
                }
            }
        }
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Servers") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Settings") })
        }
        if (selectedTab == 0) {
            IndiaServersScreen(
                servers = servers,
                selectedServer = selectedServer,
                onServerSelected = { selectedServer = it },
                onConnect = ::connectToServer,
                isFetching = isFetching,
                errorMessage = errorMessage,
                onRefresh = ::refreshServers,
                autoSwitched = autoSwitched
            )
        } else {
            SettingsScreen()
        }
    }
}
