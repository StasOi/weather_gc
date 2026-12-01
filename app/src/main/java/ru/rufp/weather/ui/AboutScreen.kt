package ru.rufp.weather.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModelScope
import ru.rufp.weather.domain.model.SourceMetrics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(viewModel: MainViewModel) {
    val updateInfo by viewModel.updateInfo.collectAsState()
    val metrics by viewModel.sourceMetrics?.let { flow ->
        flow.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    } ?: remember { mutableStateOf(emptyList<SourceMetrics>()) }

    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("О приложении") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // Version
            Text(
                text = "Версия ${ru.rufp.weather.BuildConfig.VERSION_NAME} (code ${ru.rufp.weather.BuildConfig.VERSION_CODE})",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Description
            Text(
                text = "Агрегированный прогноз осадков с оценкой точности источников.\n\n" +
                    "Без аналитики и трекеров.\n" +
                    "Координаты округляются перед отправкой.",
                fontSize = 14.sp,
                color = Color.Gray
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Check updates button
            Button(
                onClick = { viewModel.checkUpdate() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Проверить обновления")
            }

            // Update result
            updateInfo?.let { info ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFE8F5E9)
                    )
                ) {
                    Text(
                        text = "Доступно обновление v${info.version}",
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Accumulation statistics
            Text(
                text = "Накопление метрик",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(12.dp))

            metrics.forEach { metric ->
                SourceMetricsCard(metric)
            }

            if (metrics.isEmpty()) {
                Text(
                    text = "Нет данных для анализа",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
fun SourceMetricsCard(metric: SourceMetrics) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = metric.sourceId,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Brier bar
            metric.brier?.let { brier ->
                MetricBar(
                    label = "Brier",
                    value = String.format("%.3f", brier),
                    goodThreshold = 0.25,
                    maxThreshold = 0.5,
                    lowerIsBetter = true
                )
            }

            // MAE bar
            metric.maeTemperature?.let { mae ->
                MetricBar(
                    label = "MAE",
                    value = String.format("%.1f°", mae),
                    goodThreshold = 2.0,
                    maxThreshold = 5.0,
                    lowerIsBetter = true
                )
            }

            // Hit rate bar
            metric.hitRate?.let { hr ->
                MetricBar(
                    label = "Hit rate",
                    value = String.format("%.0f%%", hr * 100),
                    goodThreshold = 0.6,
                    maxThreshold = 1.0,
                    lowerIsBetter = false
                )
            }

            // Sample count
            Text(
                text = "Наблюдений: ${metric.sampleCount}",
                fontSize = 11.sp,
                color = Color.Gray,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun MetricBar(
    label: String,
    value: String,
    goodThreshold: Double,
    maxThreshold: Double,
    lowerIsBetter: Boolean
) {
    val currentValue = value.replace("°", "").toDoubleOrNull() ?: 0.0
    val ratio = (currentValue / maxThreshold).coerceIn(0.0, 1.0)

    val color = when {
        lowerIsBetter -> {
            if (currentValue <= goodThreshold) Color.Green
            else if (ratio > 0.5) Color(0xFFFFA726)
            else Color.Red
        }
        else -> {
            if (currentValue >= goodThreshold) Color.Green
            else if (ratio < 0.5) Color(0xFFFFA726)
            else Color.Red
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            modifier = Modifier.width(60.dp)
        )
        // Bar
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .background(color.copy(alpha = 0.3f), MaterialTheme.shapes.small)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = ratio.toFloat())
                    .background(color, MaterialTheme.shapes.small)
            )
        }
        Text(
            text = value,
            fontSize = 12.sp,
            modifier = Modifier.width(50.dp),
            color = color
        )
    }
}
