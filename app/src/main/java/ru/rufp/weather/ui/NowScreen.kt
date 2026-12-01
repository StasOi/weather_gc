package ru.rufp.weather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.rufp.weather.R
import ru.rufp.weather.data.update.UpdateInfo
import ru.rufp.weather.domain.model.*
import ru.rufp.weather.domain.util.*
import ru.rufp.weather.ui.components.HourlyChartCanvas

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowScreen(viewModel: MainViewModel) {
    val cachedForecast by viewModel.cachedForecast.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val updateInfo by viewModel.updateInfo.collectAsState()
    val currentLocation by viewModel.currentLocation.collectAsState()

    var refreshing by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(currentLocation?.name ?: "Weather")
                },
                actions = {
                    // Location chip
                    IconButton(onClick = { viewModel.openLocationDialog() }) {
                        Icon(Icons.Default.LocationOn, contentDescription = null)
                    }
                    // Refresh chip
                    IconButton(onClick = {
                        if (syncState !is SyncState.Loading) {
                            viewModel.refresh()
                        }
                    }) {
                        if (syncState is SyncState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                cachedForecast != null -> {
                    val forecast = cachedForecast!!
                    PullToRefreshBox(
                        isRefreshing = refreshing,
                        onRefresh = {
                            refreshing = true
                            viewModel.refresh()
                            refreshing = false
                        }
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Hero block
                            item {
                                HeroBlock(forecast, viewModel)
                            }

                            // Precip interval text
                            forecast.precipInterval?.let { interval ->
                                item {
                                    PrecipIntervalText(interval, viewModel)
                                }
                            }

                            // Condition tiles
                            item {
                                ConditionTiles(forecast, viewModel)
                            }

                            // 24h chart
                            item {
                                HourlyChart(forecast.hours, viewModel)
                            }

                            // Hourly cards
                            item {
                                HourlyCards(forecast.hours, viewModel)
                            }

                            // Sources disagree
                            if (forecast.sourcesDisagree) {
                                item {
                                    val probs = forecast.hours.map { it.probability }
                                    val minP = probs.minOrNull() ?: 0.0
                                    val maxP = probs.maxOrNull() ?: 0.0
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = Color(0xFFFFF3E0)
                                        )
                                    ) {
                                        Text(
                                            text = "Источники расходятся: " +
                                                "${String.format("%.0f", minP * 100)}% – " +
                                                "${String.format("%.0f", maxP * 100)}%",
                                            modifier = Modifier.padding(12.dp),
                                            color = Color(0xFFE65100)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                syncState is SyncState.Error -> {
                    // Check if we have cache
                    if (cachedForecast == null) {
                        Text(
                            text = "Нет данных от источников",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    } else {
                        // Offline banner
                        Text(
                            text = "Данные от ${viewModel.formatDataTime(cachedForecast!!.issuedAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                }

                syncState is SyncState.Loading -> {
                    CircularProgressIndicator()
                }

                else -> {
                    Text(
                        text = "Загрузка…",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }

    // Update banner
    updateInfo?.let { info ->
        UpdateBanner(info, viewModel)
    }
}

@Composable
fun HeroBlock(forecast: ru.rufp.weather.domain.model.AggregatedForecast, viewModel: MainViewModel) {
    val currentHour = forecast.hours.firstOrNull { it.time >= System.currentTimeMillis() / 1000 }
        ?: forecast.hours.firstOrNull() ?: return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Temperature large
        Text(
            text = "${viewModel.formatTemp(currentHour.temperature)}",
            fontSize = 64.sp,
            fontWeight = FontWeight.Bold
        )

        // Precip type icon + name
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Text(
                text = currentHour.type.glyph,
                fontSize = 32.sp
            )
            Text(
                text = viewModel.precipTypeLabel(currentHour.type),
                fontSize = 20.sp,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        // Feels like
        currentHour.apparentTemperature?.let { temp ->
            Text(
                text = "Ощущается как ${viewModel.formatTemp(temp)}",
                fontSize = 14.sp,
                color = Color.Gray
            )
        }

        // Intensity + probability
        Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            if (currentHour.intensity > 0) {
                Text(
                    text = "${String.format("%.1f", currentHour.intensity)} мм/ч",
                    fontSize = 14.sp
                )
                Text(" • ", fontSize = 14.sp)
            }
            Text(
                text = "${String.format("%.0f", currentHour.probability * 100)}%",
                fontSize = 14.sp
            )
        }
    }
}

@Composable
fun PrecipIntervalText(interval: PrecipInterval, viewModel: MainViewModel) {
    val typeLabel = viewModel.precipTypeLabel(interval.type)
    val start = viewModel.formatTime(interval.start)
    val end = viewModel.formatTime(interval.end)
    val peak = viewModel.formatTime(interval.peakTime)

    Text(
        text = "Осадки $typeLabel с $start до $end, пик около $peak",
        fontSize = 14.sp,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
fun ConditionTiles(forecast: ru.rufp.weather.domain.model.AggregatedForecast, viewModel: MainViewModel) {
    val currentHour = forecast.hours.firstOrNull { it.time >= System.currentTimeMillis() / 1000 }
        ?: forecast.hours.firstOrNull() ?: return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        // Wind
        currentHour.windSpeed?.let { wind ->
            ConditionTile(
                label = "Ветер",
                value = "${String.format("%.1f", wind)} м/с"
            )
        }

        // Humidity
        currentHour.humidity?.let { hum ->
            ConditionTile(
                label = "Влажность",
                value = "${hum.toInt()}%"
            )
        }

        // Pressure
        currentHour.pressure?.let { pres ->
            ConditionTile(
                label = "Давление",
                value = "${viewModel.formatPressure(pres)} мм"
            )
        }

        // Intensity
        if (currentHour.intensity > 0) {
            ConditionTile(
                label = "Интенсивность",
                value = "${String.format("%.1f", currentHour.intensity)} мм/ч"
            )
        }
    }
}

@Composable
private fun ConditionTile(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, fontSize = 12.sp, color = Color.Gray)
        Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun HourlyChart(hours: List<ru.rufp.weather.domain.model.AggregatedHour>, viewModel: MainViewModel) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .height(150.dp)
    ) {
        // Compose Canvas chart
        HourlyChartCanvas(hours)
    }
}

@Composable
fun HourlyCards(hours: List<ru.rufp.weather.domain.model.AggregatedHour>, viewModel: MainViewModel) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(hours.take(24)) { hour ->
            HourlyCard(hour, viewModel)
        }
    }
}

@Composable
fun HourlyCard(hour: ru.rufp.weather.domain.model.AggregatedHour, viewModel: MainViewModel) {
    val probColor = when {
        hour.probability > 0.8 -> Color.Red
        hour.probability > 0.6 -> MaterialTheme.colorScheme.primary
        hour.probability > 0.3 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        modifier = Modifier
            .width(70.dp)
            .height(100.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(
                text = viewModel.formatTime(hour.time),
                fontSize = 10.sp
            )
            Text(
                text = hour.type.glyph,
                fontSize = 16.sp
            )
            // Probability bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .background(probColor, MaterialTheme.shapes.small)
            )
            Text(
                text = "${String.format("%.0f", hour.probability * 100)}%",
                fontSize = 9.sp
            )
        }
    }
}

@Composable
fun UpdateBanner(info: UpdateInfo, viewModel: MainViewModel) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFE8F5E9)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Доступно обновление v${info.version}",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Скачать",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
            Button(onClick = { viewModel.downloadAndInstall(info) }) {
                Text("Скачать")
            }
        }
    }
}
