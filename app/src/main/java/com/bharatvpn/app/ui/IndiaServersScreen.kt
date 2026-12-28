package com.bharatvpn.app.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.result.ActivityLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroller
import androidx.compose.foundation.clickable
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
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

@Composable
fun IndiaServersScreen(
    var selectedServer: ServerInfo?,
    onServerSelected: (ServerInfo) -> Unit,
    var isFetching: Boolean = false
) {
    val context = LocalContext.current
    val fetcher = ServerFetcher.getInstance()
    val lifecycleScope = rememberCoroutineScope()

    // Trigger server fetch when screen is composed or refresh is requested
    val fetchTrigger = remember { mutableStateOf(0) }

    LaunchedEffect(fetchTrigger.value) {
        // Only fetch when explicitly triggered or on first composition
        if (serverList.isEmpty() || fetchTrigger.value > 0) {
            fetchServers()
        }
    }

    var by by remember { mutableStateOf("") }

    // Track fetch state
    val fetchState by remember { mutableStateOf<FetchState?>(null) }

    enum class FetchState {
        IDLE,
        FETCHING,
        ERROR,
        COMPLETE
    }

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
                color = MaterialTheme.colorScheme.onPrimary
            )
            Button(
                onClick = { fetchTrigger.value++ },
                modifier = Modifier.width(80.dp),
                enabled = fetchState != FetchState.FETCHING
            ) {
                Text(
                    if (fetchState == FetchState.FETCHING) "Refreshing..." else "Refresh",
                    style = MaterialTheme.typography.body1
                )
            }
        }

        // Fetch state display
        when (fetchState) {
            FetchState.FETCHING -> {
                SectionLoading()
            }
            FetchState.ERROR -> {
                SectionError(
                    onRetry = { fetchTrigger.value++ }
                )
            }
            else -> {
                // Server list or empty state
                if (serverList.isEmpty()) {
                    SectionEmpty(onRefresh = { fetchTrigger.value++ })
                } else {
                    ServerListContent(
                        serverList = serverList,
                        selectedServer = selectedServer,
                        onServerSelected = onServerSelected
                    )
                }
            }
        }
    }

    // State for server list
    private val serverList by remember { mutableStateOf<List<ServerInfo>>(emptyList()) }

    private fun fetchServers() {
        if (fetchState == FetchState.FETCHING) return

        fetchState = FetchState.FETCHING
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val servers = fetcher.fetchAllServers(context)
                // Update UI on main thread
                withContext(Dispatchers.Main) {
                    serverList = servers
                    fetchState = FetchState.COMPLETE
                }
            } catch (e: Exception) {
                Log.e("IndiaServersScreen", "Failed to fetch servers", e)
                withContext(Dispatchers.Main) {
                    fetchState = FetchState.ERROR
                }
            }
        }
    }

    // UI composition functions

    @Composable
    private fun SectionLoading() {
        Spacer(modifier = Modifier.height(24.dp))
        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontal))
        Spacer(modifier = Modifier.height(24.dp))
        Text("Testing ping & jitter on Indian nodes...", style = MaterialTheme.typography.body1)
        Spacer(modifier = Modifier.height(24.dp))
    }

    @Composable
    private fun SectionError(onRetry: () -> Unit) {
        Spacer(modifier = Modifier.height(48.dp))
        Column(
            modifier = Modifier.align(Alignment.CenterHorizontal),
            horizontalAlignment = Alignment.CenterHorz
        ) {
            Icon(
                painter = painterResource(id = androidx.compose.R.drawable.ic_error_outline),
                contentDescription = "Error",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.width(64.dp).height(64.dp)
            )
            Text(
                text = "Failed to load servers",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Could not fetch Indian server list. Please try again.",
                style = MaterialTheme.typography.body1,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onRetry) {
                Text("Retry", style = MaterialTheme.typography.body1)
            }
            Spacer(modifier = Modifier.height(48.dp))
        }
    }

    @Composable
    private fun SectionEmpty(onRefresh: () -> Unit) {
        Spacer(modifier = Modifier.height(48.dp))
        Column(
            modifier = Modifier.align(Alignment.CenterHorizontal),
            horizontalAlignment = Alignment.CenterHorz
        ) {
            Icon(
                painter = painterResource(id = androidx.compose.R.drawable.ic_error_outline),
                contentDescription = "No servers",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(64.dp).height(64.dp)
            )
            Text(
                text = "No servers available",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "No Indian VPN servers found. Try refreshing.",
                style = MaterialTheme.typography.body1,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onRefresh) {
                Text("Refresh", style = MaterialTheme.typography.body1)
            }
            Spacer(modifier = Modifier.height(48.dp))
        }
    }

    @Composable
    private fun ServerListContent(
        serverList: List<ServerInfo>,
        selectedServer: ServerInfo?,
        onServerSelected: (ServerInfo) -> Unit
    ) {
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
                    color = MaterialTheme.colorScheme.onSurface,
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
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    color = MaterialTheme.colorScheme.onSurface,
                )
                // Status indicator
                Circle(
                    modifier = Modifier.width(8.dp).height(8.dp),
                    color = when {
                        server.ping < 60 -> MaterialTheme.colorScheme.primary
                        server.ping < 110 -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.error
                    }
                )
            }
        }
    }