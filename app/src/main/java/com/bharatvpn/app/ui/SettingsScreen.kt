package com.bharatvpn.app.ui

import android.os.Bundle
import androidx.activity.compose.extendedFloatingActionButton
import androidx.activity.compose.navArgument
import androidx.activity.compose.navigate
import androidx.activity.compose.rememberNavController
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bharatvpn.app.R
import com.bharatvpn.app.data.remote.ServerFetcher
import com.bharatvpn.app.data.vpn.ServerInfo
import com.bharatvpn.app.overlay.OverlayPingService

@Composable
fun SettingsScreen(
    var selectedServer: ServerInfo? = null,
    var isFetching: Boolean = false
) {
    val context = LocalContext.current
    var by by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .horizontalPadding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // VPN Preferences Card
        Card(modifier = Modifier.fillMaxWidth(), elevation = 4.dp) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "VPN Preferences",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimary
                )

                // Split tunneling
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Split Tunneling",
                        style = MaterialTheme.typography.body1,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = true,
                        onCheckedChange = { }
                    ) {
                        Text("Enable", style = MaterialTheme.typography.body2)
                    }
                }

                // DNS settings
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DNS Server",
                        style = MaterialTheme.typography.body1,
                        color = MaterialTheme.colorScheme.onSurface
    )
                    DropdownMenu<String>(
                        onDismissRequest = {},
                        expanded = false
                    ) {
                        DropdownMenuItem(value = "1.1.1.1", onClick = { }) {
                            Text("Cloudflare DNS (1.1.1.1)")
                        }
                        DropdownMenuItem(value = "8.8.8.8", onClick = { }) {
                            Text("Google DNS (8.8.8.8)")
                        }
                        DropdownMenuItem(value = "9.9.9.9", onClick = { }) {
                            Text("Quad9 DNS (9.9.9.9)")
                        }
                    }
                }

                // Overlay settings
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ping Overlay",
                        style = MaterialTheme.typography.body1,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = true,
                        onCheckedChange = { }
                    ) {
                        Text("Enable", style = MaterialTheme.typography.body2)
                    }
                }

                // Privacy information
                Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), elevation = 2.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Privacy Information",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "No VPN traffic or credentials are logged. All server lists are fetched from publicly available sources.",
                            style = MaterialTheme.typography.body1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // About section
                Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), elevation = 2.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "About BharatVPN Gaming",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Version 1.1.0",
                            style = MaterialTheme.typography.body1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "© 2026 BharatVPN. All rights reserved.",
                            style = MaterialTheme.typography.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Floating action button to return home
        FloatingActionButton(
            onClick = { /* Navigate back */ }
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = "Home"
            )
        }
    }
}