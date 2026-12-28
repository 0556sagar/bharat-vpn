package com.bharatvpn.app.ui

import android.os.Bundle
import androidx.activity.compose.extendedFloatingActionButton
import androidx.activity.compose.navArgument
import androidx.activity.compose.navigate
import androidx.activity.compose.rememberNavController
import androidx.activity.compose.NavBackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroller
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.intDp
import com.bharatvpn.app.R
import com.bharatvpn.app.data.remote.ServerFetcher
import com.bharatvpn.app.data.vpn.ServerInfo
import com.bharatvpn.app.overlay.OverlayPingService
import androidx.navigation.NavHostController
import androidx.navigation.NavBackHandler
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.route.route
import androidx.navigation.navigateUp

@Composable
fun MainScreen(navController: NavHostController) {
    val context = LocalContext.current
    var by by remember { mutableStateOf("") }
    var isOverlayEnabled by remember { mutableStateOf(true) }
    var selectedServer by remember { mutableStateOf<ServerInfo?>(null) }
    var isFetching by remember { mutableStateOf(false) }
    var showGamesOnly by remember { mutableStateOf(true) }

    Scaffold(
        bottomBar = {
            BottomAppBar(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // VPN Connect/Disconnect card
                    Card(modifier = Modifier.weight(1f)) {
                        androidx.compose.material3.Button(
                            onClick = { navController.navigate("vpn_control") }
                        ) {
                            Text("Connect VPN", style = MaterialTheme.typography.body1)
                        }
                    }

                    // Games toggle
                    Card(modifier = Modifier.weight(1f)) {
                        androidx.compose.material3.ToggleButtons(
                            modifier = Modifier.weight(1f),
                            values = intArrayOf(1, 2),
                            selectedIndex = if (showGamesOnly) 0 else 1
                        ) {
                            androidx.compose.material3.ToggleButton(
                                value = 1,
                                selected = true,
                                onClick = { showGamesOnly = true }
                            ) {
                                Text("Games Only", style = MaterialTheme.typography.body1)
                            }
                            androidx.compose.material3.ToggleButton(
                                value = 2,
                                selected = false,
                                onClick = { showGamesOnly = false }
                            ) {
                                Text("All Apps", style = MaterialTheme.typography.body1)
                            }
                        }
                    }
                }
            }
        }
    ) {
        MaterialTheme {
            NavHost(
                modifier = Modifier.fillMaxSize(),
                navController = navController,
                initialDestination = "servers"
            ) {
                composable(route = "servers") {
                    IndiaServersScreen(
                        selectedServer = selectedServer,
                        onServerSelected = { server ->
                            selectedServer = server
                        },
                        isFetching = isFetching
                    )
                }
                composable(route = "settings") {
                    SettingsScreen()
                }
            }
        }

        // Floating ping overlay button
        FloatingActionButton(
            modifier = Modifier.align(BottomStart, offset = Offset(0f, -24.dp)),
            onClick = { navController.navigate("overlay") }
        ) {
            Icon(
                painter = painterResource(id = R.drawable.dot_green),
                contentDescription = "Ping overlay"
            )
        }
    }
}