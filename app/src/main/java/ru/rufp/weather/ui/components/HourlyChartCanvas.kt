package ru.rufp.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import ru.rufp.weather.domain.model.AggregatedHour

/**
 * Canvas-график вероятности осадков на 24 часа.
 */
@Composable
fun HourlyChartCanvas(hours: List<AggregatedHour>) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
    ) {
        if (hours.isEmpty()) return@Canvas

        val padding = 10.dp.toPx()
        val chartWidth = size.width - padding * 2
        val chartHeight = size.height - padding * 2
        val pointCount = hours.size.coerceAtMost(24)

        // Find max probability for scaling
        val maxProb = hours.take(pointCount).maxOfOrNull { it.probability } ?: 1.0
        val scaledMax = maxOf(maxProb, 0.5)

        // Draw filled area
        val fillPath = Path()
        val linePath = Path()

        for (i in 0 until pointCount) {
            val x = padding + (i.toFloat() / (pointCount - 1)) * chartWidth
            val y = padding + chartHeight - (hours[i].probability / scaledMax) * chartHeight

            if (i == 0) {
                fillPath.moveTo(x, padding + chartHeight)
                linePath.moveTo(x, y)
            } else {
                fillPath.lineTo(x, y)
                linePath.lineTo(x, y)
            }
        }

        fillPath.lineTo(padding + chartWidth, padding + chartHeight)
        fillPath.close()

        // Fill area
        drawPath(
            path = fillPath,
            color = Color(0xFF90CAF9).copy(alpha = 0.3f)
        )

        // Draw line
        drawPath(
            path = linePath,
            color = Color(0xFF1976D2),
            style = Stroke(width = 2f)
        )

        // Draw points
        for (i in 0 until pointCount) {
            val x = padding + (i.toFloat() / (pointCount - 1)) * chartWidth
            val y = padding + chartHeight - (hours[i].probability / scaledMax) * chartHeight
            drawCircle(
                color = Color(0xFF1976D2),
                radius = 3f,
                center = Offset(x, y)
            )
        }

        // Y-axis labels
        drawContext.canvas?.let {
            // 0%
            drawContext.canvas?.let { canvas ->
                // Simple labels at bottom
            }
        }
    }
}
