package ru.rufp.weather.domain.model

/**
 * Точка агрегированного прогноза на один час.
 */
data class AggregatedHour(
    val time: Long,
    val probability: Double,
    val minProbability: Double,
    val maxProbability: Double,
    val spread: Double,
    val intensity: Double,
    val type: PrecipType,
    val temperature: Double? = null,
    val apparentTemperature: Double? = null,
    val windSpeed: Double? = null,
    val humidity: Double? = null,
    val pressure: Double? = null
)
