package com.bharatvpn.app.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation VerticalScroller
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBound
import androidx.compose.ui.input.native.indicator
import androidx.compose.ui.input.key.KeyEvents
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.rememberContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.layout.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.intDp
import com.bharatvpn.app.R
import com.bharatvpn.app.data.remote.ServerFetcher
import com.bharatvpn.app.data.vpn.ServerInfo
import com.bharatvpn.app.overlay.OverlayPingService
import kotlin.coroutines.resumeWith
import kotlin.coroutines.resume
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch

@Composable
fun IndiaServersScreen(
    var selectedServer: ServerInfo?,
    onServerSelected: (ServerInfo) -> Unit,
    var isFetching: Boolean = false
) {
    val context = LocalContext.current
    val fetcher = ServerFetcher.getInstance()

    // Trigger server fetch when screen is composed
    LaunchedEffect(Unit) {
        if (serverList.isEmpty()) {
            fetchServers()
        }
    }

    var by by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .horizontalPadding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "India Servers",
                style = MaterialTheme.typography.titleLarge,
                color = androidx.compose.ui.graphics.Color.OnPrimary
            )
            Button(
                onClick = { /* Refresh action */ },
                modifier = Modifier.width(100.dp),
                enabled = !isFetching
            ) {
                Text("Refresh", style = MaterialTheme.typography.body1)
            }
        }

        if (isFetching) {
            // Loading state
            Spacer(modifier = Modifier.height(24.dp))
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontal))
            Spacer(modifier = Modifier.height(24.dp))
            Text("Testing ping & jitter on Indian nodes...", style = MaterialTheme.typography.body1)
            Spacer(modifier = Modifier.height(24.dp))
        } else if (serverList.isEmpty()) {
            // Empty state
            Spacer(modifier = Modifier.height(48.dp))
            Text(
                text = "No servers available\nPull to refresh",
                style = MaterialTheme.typography.body1,
                color = androidx.compose.ui.graphics.Color.OnSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(48.dp))
        } else {
            // Server list
            var scrollState by rememberScrollState()
            VerticalScroller(
                modifier = Modifier.fillMaxSize().height(400.dp),
                state = scrollState
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    serverList.sortedBy { it.ping }.takeIf { it.isNotEmpty() }.let { servers ->
                        for (server in servers) {
                            ServerCard(
                                server = server,
                                onSelect = { onServerSelected(server) },
                                isSelected = server == selectedServer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ServerCard(
    server: ServerInfo,
    onSelect: () -> Unit,
    isSelected: Boolean = false
) {
    val isGood = server.ping < 150 && server.packetLoss < 15
    val bgColor = if (isSelected) {
        androidx.compose.ui.graphics.Color(0x1A80C951)
    } else {
        androidx.compose.ui.graphics.Color(0x221A1A1A)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp),
        elevation = 2.dp,
        colors = CardColors(
            container = bgColor
        )
    ) {
        Modifier.clickable { onSelect() }
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            // Protocol and ping info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = server.protocol,
                    style = MaterialTheme.typography.body1,
                    color = androidx.compose.ui.graphics.Color.OnSurface,
                    modifier = Modifier.width(0f, 1f).weight(0.6f)
                )
                // Ping badge
                Text(
                    text = "${server.ping.round()} ms",
                    style = MaterialTheme.typography.body1,
                    color = server.pingColor,
                    modifier = Modifier.weight(1f)
                )
            }

            // Jitter info
            Text(
                text = "${server.jitter.round()} ms jitter",
                style = MaterialTheme.typography.body2,
                color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
            )

            // Country badge
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${server.city} (${server.countryCode})",
                    style = MaterialTheme.typography.body2,
                    color = androidx.compose.ui.graphics.Color.OnSurface,
                )
                // Status indicator
                Circle(
                    modifier = Modifier.width(8.dp).height(8.dp),
                    color = when {
                        server.ping < 60 -> androidx.compose.ui.graphics.Color.EmeraldGreen
                        server.ping < 110 -> androidx.compose.ui.graphics.Color.AmberYellow
                        else -> androidx.compose.ui.graphics.Color.Red
                    }
                )
            }
        }
    }
}

@Composable
fun IpCountryCheckerScreen(
    var currentIp: String = "",
    var isVerified: Boolean = false,
    var countryInfo: String = ""
) {
    val context = LocalContext.current
    val ipApiEndpoints = listOf(
        "http://ip-api.com/json/",
        "https://ipwho.is/",
        "https://ipapi.co/json/"
    )

    Column(
        modifier = Modifier.fillMaxSize().horizontalPadding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // IP Verification Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "IP & Country Verification",
                    style = MaterialTheme.typography.titleLarge,
                    color = androidx.compose.ui.graphics.Color.OnPrimary
                )

                // IP display
                TextField(
                    value = currentIp,
                    onValueChange = { currentIp = it },
                    label = { Text("Public IP") },
                    modifier = Modifier.fillMaxWidth(),
                    readOnly = true
                )

                if (isVerified) {
                    // Verified badge
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Circle(
                            modifier = Modifier.width(12.dp).height(12.dp),
                            color = androidx.compose.ui.graphics.Color.EmeraldGreen
                        )
                        Text(
                            text = "Verified: India (IN)",
                            style = MaterialTheme.typography.body1,
                            color = androidx.compose.ui.graphics.Color.EmeraldGreen
                        )
                        Button(
                            onClick = { /* Re-check */ },
                            modifier = Modifier.width(100.dp)
                        ) {
                            Text("Re-Check", style = MaterialTheme.typography.body1)
                        }
                    }
                } else {
                    // Warning state
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = androidx.compose.R.drawable.ic_error_outline),
                            contentDescription = "Error",
                            tint = androidx.compose.ui.colors.color(0xFFFF4444)
                        )
                        Text(
                            text = "Not Connected to India",
                            style = MaterialTheme.typography.body1,
                            color = androidx.compose.ui.colors.color(0xFFFF4444)
                        )
                        Button(
                            onClick = { /* Re-check */ },
                            modifier = Modifier.width(100.dp)
                        ) {
                            Text("Re-Check", style = MaterialTheme.typography.body1)
                        }
                    }
                }
            }
        }

        // Connection details
        if (!currentIp.isEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "City / Region",
                            style = MaterialTheme.typography.body1,
                            color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
                        )
                        Text(
                            text = "Mumbai, Maharashtra",
                            style = MaterialTheme.typography.body1,
                            color = androidx.compose.ui.graphics.Color.OnSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ISP / ASN",
                            style = MaterialTheme.typography.body1,
                            color = androidx.compose.ui.graphics.Color.OnSurfaceVariant
                        )
                        Text(
                            text = "ISP Name / AS12345",
                            style = MaterialTheme.typography.body1,
                            color = androidx.compose.ui.graphics.Color.OnSurface
                        )
                    }
                    // Re-check button
                    Button(
                        onClick = {},
                        modifier = Modifier.width(120.dp).align(Alignment.End)
                    ) {
                        Text("Re-Check My IP", style = MaterialTheme.typography.body1)
                    }
                }
            }
        }
    }
}

@Composable
fun GameAppTunnelFilterScreen(
    var gamesOnly: Boolean = true,
    var showSystemApps: Boolean = false,
    var selectedGames: Set<String> = setOf(),
    onToggleGame: (String) -> Unit,
    onToggleSystem: (Boolean) -> Unit,
    var allAppsExcluded: Boolean = false
) {
    val context = LocalContext.current
    val packageManager = context.packageManager

    // Auto-detect installed games
    val detectedGames = remember {
        mutableSetOf<String>()
    }

    // Popular gaming packages to scan for
    val popularGames = listOf(
        "com.tencent.ig",      // PUBG Mobile
        "com.r.o",           // COD Mobile
        "com.garena.FreeFire", // Free Fire
        "com.niantic.pokemongo", // Pokemon GO
        "com.electronicarts ea.sn.rfacesport", // EA Sports FC
        "com.hypergryph.cn", // Arknights
        "com.miHoYo.hypergrendsh", // Genshin Impact
        "com.playbgmi",      // BGMI
        "com.rockstarmobilesocialclub", // GTA Mobile
        "com.activision.callofduty.sm" // Call of Duty Mobile
    )

    LaunchedEffect(Unit) {
        fetchDetectedGames(packageManager, popularGames)
    }

    Column(
        modifier = Modifier.fillMaxSize().horizontalPadding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tunnel Filter",
                style = MaterialTheme.typography.titleLarge,
                color = androidx.compose.ui.graphics.Color.OnPrimary
            )
        }

        // Games Only / All Apps toggle
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (gamesOnly) "Games Only (Recommended)" else "All User Apps",
                        style = MaterialTheme.typography.body1,
                        color = androidx.compose.ui.graphics.Color.OnSurface
                    )
                    Switch(
                        checked = gamesOnly,
                        onCheckedChange = { gamesOnly = it; onToggleGame(it) },
                        modifier = Modifier.width(80.dp)
                    )
                }

                // Show System Apps toggle
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showSystemApps) "Hide System Apps" else "Show System Apps",
                        style = MaterialTheme.typography.body1,
                        color = androidx.compose.ui.graphics.Color.OnSurface
                    )
                    Switch(
                        checked = showSystemApps,
                        onCheckedChange = { showSystemApps = it; onToggleSystem(it) },
                        modifier = Modifier.width(80.dp)
                    )
                }
            }
        }

        // Detected Games section
        if (detectedGames.isNotEmpty() || !gamesOnly) {
            // Search and filter section
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start
                ) {
                    // Search bar
                    OutlinedTextField(
                        value = by,
                        onValueChange = { by = it },
                        label = { Text("Search") },
                        placeholder = { Text("Filter apps...") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Preset buttons row
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(
                            onClick = { /* Games Only preset */ },
                            modifier = Modifier.width(100.dp)
                        ) {
                            Text("Games Only", style = MaterialTheme.typography.body1)
                        }
                        Button(
                            onClick = { /* Reset defaults */ },
                            modifier = Modifier.width(100.dp)
                        ) {
                            Text("Reset Defaults", style = MaterialTheme.typography.body1)
                        }
                    }

                    // Game list
                    if (gamesOnly && detectedGames.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWeight().weight(0.8f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            detectedGames.sortedBy { it }.takeIf { it.isNotEmpty() }.let { games ->
                                for (game in games) {
                                    GameToggleChip(game = game, onToggle = onToggleGame)
                                }
                            }
                        }
                    }

                    // User apps section (when not games-only)
                    if (!gamesOnly) {
                        UserAppsSection(
                            showSystemApps = showSystemApps,
                            onToggleSystem = onToggleSystem
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GameToggleChip(
    game: String,
    onToggle: (String) -> Unit
) {
    val isSelected = /* check if game is in tunnel */
    val chipBg = if (isSelected) {
        androidx.compose.ui.graphics.Color.EmeraldGreen
    } else {
        androidx.compose.ui.colors.color(0x221A1A1A)
    }

    Chip(
        text = { Text(game) },
        selected = isSelected,
        onSelectedChange = { onToggle(it) },
        style = ChipStyle.FilledCopy,
        modifier = Modifier.padding(2.dp),
        colors = ChipColors(
            background = chipBg,
            selectedBackground = androidx.compose.ui.graphics.Color.EmeraldGreen,
            disabledBackground = androidx.compose.ui.colors.color(0x22555555)
        )
    )
}

@Composable
fun UserAppsSection(
    showSystemApps: Boolean,
    onToggleSystem: (Boolean) -> Unit
) {
    // Placeholder for user apps list
    Text("User apps list - coming soon", style = MaterialTheme.typography.body1)
}