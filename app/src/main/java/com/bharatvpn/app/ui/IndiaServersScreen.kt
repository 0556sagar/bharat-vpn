package com.bharatvpn.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bharatvpn.app.data.vpn.ServerInfo

@Composable
fun IndiaServersScreen(selectedServer: ServerInfo?, onServerSelected: (ServerInfo) -> Unit, isFetching: Boolean = false) {
    val servers = listOfNotNull(selectedServer)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("India servers", style = MaterialTheme.typography.titleLarge)
        if (isFetching) {
            Text("Loading servers…", style = MaterialTheme.typography.bodyMedium)
        } else if (servers.isEmpty()) {
            Text("No server has been loaded yet. A real server source and VPN tunnel implementation are required before connecting.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(servers) { server ->
                    Card(Modifier.fillMaxWidth().clickable { onServerSelected(server) }) {
                        Column(Modifier.padding(16.dp)) {
                            Text(server.serverName, style = MaterialTheme.typography.titleMedium)
                            Text("${server.city}, ${server.countryCode}")
                            Row {
                                Text("${server.ping.toInt()} ms ping")
                                Text("  •  ${server.protocol}")
                            }
                        }
                    }
                }
            }
        }
    }
}
