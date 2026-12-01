package ru.rufp.weather.domain.model

import java.util.Double.NaN

/**
 * Метрики точности одного источника для локации.
 */
data class SourceMetrics(
    val sourceId: String,
    val locationId: String,
    val leadBucket: String,
    val brier: Double? = null,
    val maeTemperature: Double? = null,
    val hitRate: Double? = null,
    val falseAlarmRate: Double? = null,
    val csi: Double? = null,
    val typeAccuracy: Double? = null,
    val sampleCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isWarmUp: Boolean
        get() = brier == null && sampleCount > 0 || sampleCount < 20
}

/**
 * Результат агрегации с весами.
 */
data class AggregationResult(
    val forecast: AggregatedForecast,
    val sourceWeights: Map<String, Double>,
    val isWarmUp: Boolean
)
