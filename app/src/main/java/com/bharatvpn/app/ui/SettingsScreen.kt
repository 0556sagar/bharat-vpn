package com.bharatvpn.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.bharatvpn.app.data.vpn.VpnConnectionState

@Composable
fun SettingsScreen() {
    var splitTunneling by remember { mutableStateOf(true) }
    var overlayEnabled by remember { mutableStateOf(false) }
    var dnsMenuExpanded by remember { mutableStateOf(false) }
    var dnsServer by remember { mutableStateOf("Cloudflare (1.1.1.1)") }
    var showDiagnostics by remember { mutableStateOf(false) }
    val logs by VpnConnectionState.logs.collectAsState()
    val clipboard = LocalClipboardManager.current

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Split tunneling", modifier = Modifier.weight(1f))
                    Switch(checked = splitTunneling, onCheckedChange = { splitTunneling = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Ping overlay", modifier = Modifier.weight(1f))
                    Switch(checked = overlayEnabled, onCheckedChange = { overlayEnabled = it })
                }
                Text("DNS server", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { dnsMenuExpanded = true }) { Text(dnsServer) }
                DropdownMenu(expanded = dnsMenuExpanded, onDismissRequest = { dnsMenuExpanded = false }) {
                    listOf("Cloudflare (1.1.1.1)", "Google (8.8.8.8)", "Quad9 (9.9.9.9)").forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = {
                            dnsServer = option
                            dnsMenuExpanded = false
                        })
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("VPN diagnostics", style = MaterialTheme.typography.titleMedium)
                Text(
                    "OpenVPN engine events and connection errors captured on this phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("${logs.size} log entries", style = MaterialTheme.typography.labelMedium)
                TextButton(onClick = { showDiagnostics = true }) { Text("View diagnostics") }
            }
        }

        Text("These preferences are currently local UI state; VPN enforcement is not yet implemented.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (showDiagnostics) {
        val diagnosticText = logs.joinToString(separator = "\n").ifBlank {
            "No diagnostics captured yet. Start a VPN connection, wait for it to fail or connect, then open this screen again."
        }
        AlertDialog(
            onDismissRequest = { showDiagnostics = false },
            title = { Text("VPN diagnostics") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        diagnosticText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(diagnosticText))
                }) { Text("Copy logs") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        VpnConnectionState.clearLogs()
                    }) { Text("Clear") }
                    TextButton(onClick = { showDiagnostics = false }) { Text("Close") }
                }
            }
        )
    }
}
