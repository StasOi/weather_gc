package ru.rufp.weather.domain.model

/**
 * Интервал осадков с информацией о пике.
 */
data class PrecipInterval(
    val start: Long,
    val end: Long,
    val peakTime: Long,
    val peakProbability: Double,
    val type: PrecipType
)
