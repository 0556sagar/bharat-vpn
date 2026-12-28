package com.bharatvpn.app.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.vpn.VpnService
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication.click
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBound
import androidx.compose.ui.draw.painter.contentAlpha
import androidx.compose.ui.draw.painter.contentColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.*
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEvent.Actions
import androidx.compose.ui.input.key.KeyEvents
import androidx.compose.ui.input.key.KeyModifier
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.contextOf
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.layout.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.intDp
import com.bharatvpn.app.R
import com.bharatvpn.app.data.remote.ServerFetcher
import com.bharatvpn.app.data.vpn.ServerInfo
import com.bharatvpn.app.overlay.OverlayPingService
import com.bharatvpn.app.data.vpn.VpnState

@Composable
fun BharatVPNApp() {
    val context = LocalContext.current
    var by by remember { mutableStateOf(VpnState.STATE_DISCONNECTED) }
    var serverList by remember { mutableStateOf<List<ServerInfo>>(emptyList()) }
    var selectedServer by remember { mutableStateOf<ServerInfo?>(null) }
    var isOverlayEnabled by remember { mutableStateOf(true) }
    var tunnelMode by remember { mutableStateOf(true) } // true = games only, false = all apps

    // Check SYSTEM_ALERT_WINDOW permission
    val canDrawOverlays = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        android.provider.Settings.canDrawOverlays(context)
    } else {
        true
    }

    // VPNGate API fetch - simplified for now
    val ipApiUrl = "http://ip-api.com/json/"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.Start
    ) {
        // Connect/Disconnect Power Button
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            elevation = 4.dp,
            colors = CardColors(
                container = androidx.compose.ui.graphics.ColorTransformer { color ->
                    if (color == androidx.compose.ui.graphics.Color.Unset)
                        androidx.compose.ui.graphics.Color.Transparent
                    else if (by == VpnState.STATE_CONNECTED) {
                        androidx.compose.ui.graphics.Color(
                            (color >> 16 and 0xFF) to ((color and 0xFF00) >> 8) to ((color and 0xFF0000) >> 16) to (color and 0xFF)
                        )
                    } else color
                }
            )
        ) {
            val connectColor = when (by) {
                VpnState.STATE_CONNECTED -> androidx.compose.ui.graphics.Color.EmeraldGreen
                VpnState.STATE_CONNECTING -> androidx.compose.ui.colors.color(0xFFED9D00)
                VpnState.STATE_ERROR -> androidx.compose.ui.colors.color(0xFFFF4444)
                else -> androidx.compose.ui.colors.color(0xFF6B35)
            }

            val connectText = when (by) {
                VpnState.STATE_DISCONNECTED -> "Connect"
                VpnState.STATE_CONNECTING -> "Connecting..."
                VpnState.STATE_CONNECTED -> "Connected"
                else -> "Connect"
            }

            val statusText = when (by) {
                VpnState.STATE_DISCONNECTED -> "Idle"
                VpnState.STATE_CONNECTING -> "Scanning India Nodes..."
                VpnState.STATE_CONNECTED -> "Connected - Low Ping Active"
                VpnState.STATE_ERROR -> "Connection Error"
                else -> "Idle"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = connectText,
                    style = MaterialTheme.typography.h5,
                    color = connectColor,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.body2,
                    color = androidx.compose.ui.graphics.Color.OnSurface,
                )
            }

            // Quick toggle for floating ping pill
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Switch(
                    checked = isOverlayEnabled,
                    onCheckedChange = { isOverlayEnabled = it },
                    modifier = Modifier.width(80.dp)
                ) {
                    Text("Pill", style = MaterialTheme.typography.body1)
                }
            }
        }

        // Quick telemetry cards
        if (by == VpnState.STATE_CONNECTED && selectedServer != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Game Ping Card
                Card(modifier = Modifier.width(0f, 1f).weight(1f)) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "Game Ping",
                            style = MaterialTheme.typography.body1,
                            color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
                        )
                        Text(
                            text = "${selectedServer.ping.round()} ms",
                            style = MaterialTheme.typography.h4,
                            color = selectedServer.pingColor,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Text(
                            text = "${selectedServer.jitter.round()} ms jitter",
                            style = MaterialTheme.typography.body2,
                            color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
                        )
                    }
                }

                // Active Node Card
                Card(modifier = Modifier.width(0f, 1f).weight(1f)) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "Active Node",
                            style = MaterialTheme.typography.body1,
                            color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
                        )
                        Text(
                            text = "${selectedServer.city}, ${selectedServer.countryCode}",
                            style = MaterialTheme.typography.body2,
                            color = androidx.compose.ui.graphics.Color.OnSurface
                        )
                        Text(
                            text = "${selectedServer.protocol}",
                            style = MaterialTheme.typography.caption,
                            color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
                        )
                    }
                }
            }

            // Tunnel Mode toggle
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToggleGroup(
                    selectedValue = tunnelMode,
                    onValueChanged = { tunnelMode = it },
                    modifier = Modifier.width(160.dp)
                ) {
                    ToggleGroup.LabeledValue(
                        value = true,
                        label = { Text("Games Only") },
                        selected = tunnelMode == true
                    )
                    ToggleGroup.LabeledValue(
                        value = false,
                        label = { Text("All Apps") },
                        selected = tunnelMode == false
                    )
                }
            }
        }
    }
}