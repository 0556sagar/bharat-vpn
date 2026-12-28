package com.bharatvpn.app.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.vpn.VpnService
import android.os.Build
import android.util.Log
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
import com.bharatvpn.app.R
import com.bharatvpn.app.data.remote.ServerFetcher
import com.bharatvpn.app.data.vpn.ServerInfo
import com.bharatvpn.app.overlay.OverlayPingService
import kotlin.coroutines.resumeWith
import kotlin.coroutines.resume
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch

@Composable
fun BharatVPNApp() {
    val context = LocalContext.current
    var by by remember { mutableStateOf("") }
    var isOverlayEnabled by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.Start
    ) {
        // Connect/Disconnect area
        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BharatVPN Gaming",
                    style = MaterialTheme.typography.titleLarge,
                    color = androidx.compose.ui.graphics.Color.OnPrimary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Connect/Disconnect button area
                androidx.compose.material3.Button(
                    onClick = {},
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Connect", style = MaterialTheme.typography.body1)
                }
                // Pill toggle
                androidx.compose.material3.Switch(
                    checked = isOverlayEnabled,
                    onCheckedChange = { isOverlayEnabled = it }
                ) {
                    Text("Pill", style = MaterialTheme.typography.body1)
                }
            }
        }

        // Telemetry cards (when connected)
        androidx.compose.material3.Spacer(modifier = Modifier.height(8.dp))
        if (isOverlayEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.Card(
                    modifier = androidx.compose.ui.layout.weight(1f)
                ) {
                    androidx.compose.material3.CardContent {
                        Column(
                            verticalArrangement = androidx.compose.foundation.Arrangement.Center,
                            horizontalAlignment = androidx.compose.ui.Alignment.Start
                        ) {
                            Text(
                                text = "Game Ping",
                                style = MaterialTheme.typography.body1,
                                color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
                            )
                            Text(
                                text = "42 ms",
                                style = MaterialTheme.typography.h4,
                                color = androidx.compose.ui.colors.color(0xFF00C951)
                            )
                            Text(
                                text = "2ms jitter",
                                style = MaterialTheme.typography.body2,
                                color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
                            )
                        }
                    }
                }
                androidx.compose.material3.Card(
                    modifier = androidx.compose.ui.layout.weight(1f)
                ) {
                    androidx.compose.material3.CardContent {
                        Column(
                            verticalArrangement = androidx.compose.foundation.Arrangement.Center,
                            horizontalAlignment = androidx.compose.ui.Alignment.Start
                        ) {
                            Text(
                                text = "Active Node",
                                style = MaterialTheme.typography.body1,
                                color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
                            )
                            Text(
                                text = "Mumbai, IN",
                                style = MaterialTheme.typography.body2,
                                color = androidx.compose.ui.graphics.Color.OnSurface
                            )
                            Text(
                                text = "SOCKS5 UDP",
                                style = MaterialTheme.typography.caption,
                                color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.ToggleButtons(
                    modifier = Modifier.width(160.dp),
                    values = intArrayOf(1, 2),
                    selectedIndex = 0
                ) {
                    androidx.compose.material3.ToggleButton(
                        value = 1,
                        selected = true,
                        onClick = { }
                    ) {
                        Text("Games Only")
                    }
                    androidx.compose.material3.ToggleButton(
                        value = 2,
                        selected = false,
                        onClick = { }
                    ) {
                        Text("All Apps")
                    }
                }
            }
        }
    }
}