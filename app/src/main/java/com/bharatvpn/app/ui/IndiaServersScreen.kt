package com.bharatvpn.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bharatvpn.app.data.vpn.ServerInfo

@Composable
fun IndiaServersScreen(
    servers: List<ServerInfo>,
    selectedServer: ServerInfo?,
    onServerSelected: (ServerInfo) -> Unit,
    onConnect: (ServerInfo) -> Unit,
    isFetching: Boolean = false,
    errorMessage: String? = null,
    onRefresh: () -> Unit = {},
    autoSwitched: Boolean = false
) {
    val hasIndiaServers = servers.any { it.countryCode.equals("IN", ignoreCase = true) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Free servers", style = MaterialTheme.typography.titleLarge)
            Button(onClick = onRefresh, enabled = !isFetching) { Text("Refresh") }
        }

        Text(
            "${servers.size} live directory listing(s) • India preferred, nearby Asia next • Auto-refresh every 3 minutes",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (servers.isNotEmpty() && !hasIndiaServers) {
            Text(
                "No India relay is listed right now. Showing available nearby Asian countries first.",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (autoSwitched) {
            Text(
                "The previously selected server disappeared from the directory. Selection moved to the next available server.",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (isFetching) {
            CircularProgressIndicator()
            Text("Checking the live server directory…")
        } else if (errorMessage != null) {
            Text(errorMessage, color = MaterialTheme.colorScheme.error)
            Text("Check your internet connection and tap Refresh.")
        } else if (servers.isEmpty()) {
            Text(
                "VPN Gate did not return any usable OpenVPN servers. Try Refresh later; volunteer servers can appear or disappear at any time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(servers, key = { it.address }) { server ->
                    val isSelected = selectedServer?.address == server.address
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(server.serverName, style = MaterialTheme.typography.titleMedium)
                                    Text(server.city + " (" + server.countryCode + ")")
                                    Text(
                                        if (server.ping > 0f) "${server.ping.toInt()} ms directory ping • OpenVPN"
                                        else "Ping unavailable • OpenVPN",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (isSelected) {
                                    Text("Selected", color = MaterialTheme.colorScheme.primary)
                                } else {
                                    OutlinedButton(onClick = { onServerSelected(server) }) {
                                        Text("Select")
                                    }
                                }
                            }
                            Button(
                                onClick = { onConnect(server) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Connect")
                            }
                        }
                    }
                }
            }
        }

        Text(
            "VPN Gate servers are public volunteer relays. Selecting a server does not connect the VPN. The OpenVPN tunnel engine is not integrated in this app build yet, so Connect currently reports that limitation instead of showing a false Connected status.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
