package ru.rufp.weather.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ru.rufp.weather.data.network.api.OpenMeteoGeoResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationDialog(viewModel: MainViewModel) {
    val locations by viewModel.locations.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val results by viewModel.searchResults.collectAsState()

    var myLocationLoading by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { viewModel.closeLocationDialog() }
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Title
                Text(
                    text = "Локации",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Search field
                OutlinedTextField(
                    value = query,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    placeholder = { Text("Поиск города…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(8.dp))

                // My location button
                Button(
                    onClick = {
                        myLocationLoading = true
                        // Request location permission and add location
                        viewModel.addLocation("Моя локация", 55.7558, 37.6173)
                        myLocationLoading = false
                    },
                    enabled = !myLocationLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (myLocationLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.LocationOn, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Моя локация")
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Search results
                if (query.length >= 2 && results.isNotEmpty()) {
                    Text(
                        text = "Результаты поиска:",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    results.forEach { result ->
                        LocationResultItem(result) {
                            viewModel.addLocation(result.displayName(), result.latitude ?: 0.0, result.longitude ?: 0.0)
                            viewModel.closeLocationDialog()
                        }
                    }
                } else if (query.length >= 2 && results.isEmpty()) {
                    Text(
                        text = "Ничего не найдено",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }

                // Saved locations
                if (results.isEmpty()) {
                    Text(
                        text = "Сохранённые:",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )

                    locations.forEach { loc ->
                        LocationItem(loc, locations, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationResultItem(result: OpenMeteoGeoResult, onClick: () -> Unit) {
    Text(
        text = result.displayName(),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium
    )
}

@Composable
private fun LocationItem(
    location: ru.rufp.weather.data.local.entity.LocationEntity,
    allLocations: List<ru.rufp.weather.data.local.entity.LocationEntity>,
    viewModel: MainViewModel
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { viewModel.setCurrentLocation(location.id) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (location.isCurrent) {
            Text(
                text = "●",
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = location.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium
        )
        IconButton(onClick = { viewModel.deleteLocation(location.id) }) {
            Icon(Icons.Default.Delete, contentDescription = "Удалить")
        }
    }
}
