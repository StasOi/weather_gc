package ru.rufp.weather.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val viewModel: MainViewModel = viewModel()
            val locations by viewModel.locations.collectAsState()
            val currentLocation by viewModel.currentLocation.collectAsState()
            val showLocationDialog by viewModel.showLocationDialog.collectAsState()

            // Set current location if none exists
            LaunchedEffect(Unit) {
                if (currentLocation == null && locations.isEmpty()) {
                    // Default location will be created on first sync
                }
            }

            MaterialTheme {
                val navController = rememberNavController()
                val navItems = Screen.entries

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            navItems.forEach { screen ->
                                NavigationBarItem(
                                    icon = {
                                        Icon(
                                            when (screen) {
                                                is Screen.Now -> Icons.Default.Home
                                                is Screen.Sources -> Icons.Default.Cloud
                                                is Screen.About -> Icons.Default.Info
                                            },
                                            contentDescription = null
                                        )
                                    },
                                    label = { Text(getString(screen.labelRes)) },
                                    selected = navController.currentBackStackEntryFlow.value
                                        .any { it.destination.route == screen::class.java.name },
                                    onClick = {
                                        navController.navigate(screen::class.java.name) {
                                            popUpTo(navController.graph.startDestinationId) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                ) { padding ->
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Now::class.java.name,
                        modifier = Modifier.padding(padding)
                    ) {
                        composable(Screen.Now::class.java.name) {
                            NowScreen(viewModel = viewModel)
                        }
                        composable(Screen.Sources::class.java.name) {
                            SourcesScreen(viewModel = viewModel)
                        }
                        composable(Screen.About::class.java.name) {
                            AboutScreen(viewModel = viewModel)
                        }
                    }
                }

                if (showLocationDialog) {
                    LocationDialog(viewModel = viewModel)
                }
            }
        }
    }
}
