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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
    isFetching: Boolean = false,
    errorMessage: String? = null,
    onRefresh: () -> Unit = {}
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Free India servers", style = MaterialTheme.typography.titleLarge)
            Button(onClick = onRefresh, enabled = !isFetching) { Text("Refresh") }
        }

        Text(
            "${servers.size} online listing(s) • Free community relays",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (isFetching) {
            CircularProgressIndicator()
            Text("Checking the live server directory…")
        } else if (errorMessage != null) {
            Text(errorMessage, color = MaterialTheme.colorScheme.error)
            Text("Check your internet connection and tap Refresh.")
        } else if (servers.isEmpty()) {
            Text(
                "No free India server is currently listed by VPN Gate. Try Refresh later; volunteer servers can appear or disappear at any time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(servers, key = { it.address }) { server ->
                    Card(
                        Modifier.fillMaxWidth().clickable { onServerSelected(server) }
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(server.serverName, style = MaterialTheme.typography.titleMedium)
                            Text("${server.city}, India")
                            Text(
                                if (server.ping > 0f) "${server.ping.toInt()} ms ping • OpenVPN"
                                else "Ping unavailable • OpenVPN",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (selectedServer?.address == server.address) {
                                Text("Selected", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        Text(
            "Source: VPN Gate volunteer directory. Listing a server does not mean BharatVPN can connect to it yet; the OpenVPN tunnel integration is still required.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
