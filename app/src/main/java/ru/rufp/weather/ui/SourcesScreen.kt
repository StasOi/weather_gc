package ru.rufp.weather.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModelScope
import ru.rufp.weather.domain.model.SourceMetrics
import ru.rufp.weather.domain.model.SourceStateEntity
import ru.rufp.weather.domain.util.WeightCalculator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesScreen(viewModel: MainViewModel) {
    val states by viewModel.sourceStates.collectAsState()
    val metrics by viewModel.sourceMetrics?.let { flow ->
        flow.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    } ?: remember { mutableStateOf(emptyList<SourceMetrics>()) }

    val (weights, isWarmUp) = remember(metrics) {
        WeightCalculator.computeWeights(metrics)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Источники") }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // WarmUp banner
            if (isWarmUp) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFFFF9C4)
                        )
                    ) {
                        Text(
                            text = "Метрики точности собираются. Период «разогрева».",
                            modifier = Modifier.padding(12.dp),
                            fontSize = 13.sp,
                            color = Color(0xFFF57F17)
                        )
                    }
                }
            }

            // Source cards
            items(states) { state ->
                SourceCard(state, metrics, weights)
            }
        }
    }
}

@Composable
fun SourceCard(
    state: SourceStateEntity,
    metrics: List<SourceMetrics>,
    weights: Map<String, Double>
) {
    val metric = metrics.find { it.sourceId == state.sourceId }
    val weight = weights[state.sourceId] ?: 0.0
    val weightPercent = (weight * 100).toInt()

    val statusText = when {
        !state.enabled -> "Отключён"
        state.lastStatus == "OK" -> "OK"
        state.lastStatus == "ERROR" -> "Ошибка"
        else -> "OK"
    }

    val statusColor = when {
        !state.enabled -> Color.Gray
        state.lastStatus == "OK" -> Color.Green
        state.lastStatus == "ERROR" -> Color.Red
        else -> Color.Gray
    }

    Card {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header: name + switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.sourceId,
                    fontWeight = FontWeight.Bold
                )
                Switch(
                    checked = state.enabled,
                    onCheckedChange = { enabled ->
                        viewModel.toggleSource(state.sourceId, enabled)
                    }
                )
            }

            // Status
            Text(
                text = statusText,
                color = statusColor,
                fontSize = 12.sp
            )

            // Metrics row
            if (metric != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text("Вес: ${weightPercent}%")
                    Text("Brier: ${metric.brier?.let { String.format("%.3f", it) } ?: "—"}")
                    Text("Hit: ${metric.hitRate?.let { String.format("%.0f", it * 100) } }%")
                }
            }

            // Last data
            state.lastSuccessAt?.let { ts ->
                Text(
                    text = "Данные от ${java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ts))}",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
