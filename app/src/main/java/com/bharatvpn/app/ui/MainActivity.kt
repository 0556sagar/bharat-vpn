package com.bharatvpn.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.navigateUp

@Composable
fun MainActivity() {
    val context = LocalContext.current
    val navController = rememberNavController()

    setContent {
        MaterialTheme {
            val scaffoldState = rememberScaffoldState()
            Scaffold(
                scaffoldState = scaffoldState,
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
                            // VPN Connect/Disconnect area
                            Card(modifier = Modifier.weight(1f)) {
                                androidx.compose.material3.Button(
                                    onClick = { /* TODO: Connect/Disconnect */ }
                                ) {
                                    <Text(text = "Connect", style = MaterialTheme.typography.body1)}
                                }
                            }

                            // Games toggle
                            Card(modifier = Modifier.weight(1f)) {
                                androidx.compose.material3.ToggleButtons(
                                    modifier = Modifier.weight(1f),
                                    values = intArrayOf(1, 2),
                                    selectedIndex = 0
                                ) {
                                    androidx.compose.material3.ToggleButton(
                                        value = 1,
                                        selected = true,
                                        onClick = { }
                                    ) {
                                        Text("Games Only", style = MaterialTheme.typography.body1)
                                    }
                                    androidx.compose.material3.ToggleButton(
                                        value = 2,
                                        selected = false,
                                        onClick = { }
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
                                selectedServer = null,
                                onServerSelected = { server ->
                                    // Handle server selection
                                },
                                isFetching = false
                            )
                        }
                        composable(route = "settings") {
                            SettingsScreen()
                        }
                    }
                }
            }
        }
    }
}