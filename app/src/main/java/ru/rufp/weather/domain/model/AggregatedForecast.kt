package ru.rufp.weather.domain.model

/**
 * Агрегированный прогноз для локации.
 */
data class AggregatedForecast(
    val locationId: String,
    val locationName: String,
    val issuedAt: Long,
    val hours: List<AggregatedHour>,
    val precipInterval: PrecipInterval? = null,
    val sourcesDisagree: Boolean = false
)
