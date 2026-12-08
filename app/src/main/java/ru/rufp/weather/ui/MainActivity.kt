package ru.rufp.weather.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val viewModel: MainViewModel = viewModel()
            val showLocationDialog by viewModel.showLocationDialog.collectAsState()

            MaterialTheme {
                val navController = rememberNavController()
                val navItems = Screen.entries
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            navItems.forEach { screen ->
                                val route = screen::class.java.name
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
                                    selected = currentRoute == route,
                                    onClick = {
                                        navController.navigate(route) {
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
