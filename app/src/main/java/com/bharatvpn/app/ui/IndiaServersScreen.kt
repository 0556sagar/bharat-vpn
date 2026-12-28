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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    var searchQuery by remember { mutableStateOf("") }
    val normalizedQuery = searchQuery.trim()
    // Show only endpoints that answered the latest active TCP socket check.
    // This does not prove OpenVPN authentication or a stable data tunnel.
    val responsiveServers = remember(servers) { servers.filter { it.isReachable == true } }
    val visibleServers = remember(responsiveServers, normalizedQuery) {
        if (normalizedQuery.isBlank()) responsiveServers
        else responsiveServers.filter { server ->
            server.serverName.contains(normalizedQuery, ignoreCase = true) ||
                server.city.contains(normalizedQuery, ignoreCase = true) ||
                server.countryCode.contains(normalizedQuery, ignoreCase = true) ||
                server.address.contains(normalizedQuery, ignoreCase = true)
        }
    }
    val hasIndiaServers = responsiveServers.any { it.countryCode.equals("IN", ignoreCase = true) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Free servers", style = MaterialTheme.typography.titleLarge)
            Button(onClick = onRefresh, enabled = !isFetching) { Text("Refresh") }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search servers") },
            placeholder = { Text("Country, country code, server name or IP") }
        )

        val reachableTcpCount = responsiveServers.size
        Text(
            "${reachableTcpCount} server(s) passed the latest TCP reachability check • all countries",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (servers.isNotEmpty() && reachableTcpCount == 0) {
            Text(
                "No server passed the latest TCP reachability check. Offline/unreachable listings are hidden. Tap Refresh to check again.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        if (reachableTcpCount > 0) {
            Text(
                "Only TCP-responsive servers are shown. This check does not guarantee OpenVPN login, a stable tunnel, or working internet; the app verifies those only after you connect.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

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
        } else if (responsiveServers.isEmpty()) {
            Text(
                "No TCP-responsive servers are available in the current check. The full directory is intentionally hidden so offline listings are not presented as available.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            if (visibleServers.isEmpty()) {
                Text(
                    "No responsive servers match \"$normalizedQuery\". Try a country name (Japan), country code (JP), server name or IP.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Text(
                    "Showing ${visibleServers.size} matching server(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(visibleServers, key = { it.address }) { server ->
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
                                        when (server.isReachable) {
                                            true -> "TCP responding • ${server.measuredLatencyMs ?: "?"} ms • VPN not yet verified"
                                            false -> "TCP port not responding • may be offline"
                                            null -> "Reachability not checked"
                                        },
                                        color = when (server.isReachable) {
                                            true -> MaterialTheme.colorScheme.primary
                                            false -> MaterialTheme.colorScheme.error
                                            null -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        if (server.ping > 0f) "${server.ping.toInt()} ms VPN Gate directory ping"
                                        else "VPN Gate directory ping unavailable",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
        }

        Text(
            "VPN Gate relays are public volunteer servers. Availability and speed can change at any time. Connection status is taken from the OpenVPN engine, not from the selected-server state.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
