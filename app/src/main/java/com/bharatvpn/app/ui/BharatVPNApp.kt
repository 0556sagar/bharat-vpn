package com.bharatvpn.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.bharatvpn.app.data.vpn.ServerInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SERVER_REFRESH_INTERVAL_MS = 180_000L

@Composable
fun BharatVPNApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var servers by remember { mutableStateOf<List<ServerInfo>>(emptyList()) }
    var selectedServer by remember { mutableStateOf<ServerInfo?>(null) }
    var isFetching by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var autoSwitched by remember { mutableStateOf(false) }
    var connectDialogServer by remember { mutableStateOf<ServerInfo?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun refreshServers() {
        if (isFetching) return
        scope.launch {
            isFetching = true
            errorMessage = null
            autoSwitched = false
            try {
                val latestServers = ServerFetcher.getInstance().fetchAllServers(context)
                servers = latestServers

                val currentAddress = selectedServer?.address
                val currentStillListed = currentAddress != null &&
                    latestServers.any { it.address == currentAddress }

                if (!currentStillListed) {
                    val replacement = latestServers.firstOrNull()
                    selectedServer = replacement
                    autoSwitched = currentAddress != null && replacement != null
                } else {
                    selectedServer = latestServers.firstOrNull { it.address == currentAddress }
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

    if (connectDialogServer != null) {
        AlertDialog(
            onDismissRequest = { connectDialogServer = null },
            title = { Text("VPN engine unavailable") },
            text = {
                Text(
                    "You selected ${connectDialogServer?.serverName}. The server is selected, but this app build does not yet contain an OpenVPN tunnel engine. No VPN connection has been started. The engine must be integrated before this button can establish a real VPN tunnel."
                )
            },
            confirmButton = {
                TextButton(onClick = { connectDialogServer = null }) { Text("OK") }
            }
        )
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("BharatVPN Gaming", style = MaterialTheme.typography.headlineSmall)
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Servers") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Settings") })
        }
        if (selectedTab == 0) {
            IndiaServersScreen(
                servers = servers,
                selectedServer = selectedServer,
                onServerSelected = { selectedServer = it },
                onConnect = { server ->
                    selectedServer = server
                    connectDialogServer = server
                },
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
