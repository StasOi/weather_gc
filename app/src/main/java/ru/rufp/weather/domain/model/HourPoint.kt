package ru.rufp.weather.domain.model

/**
 * Точка почасового прогноза от одного источника.
 */
data class HourPoint(
    val time: Long,          // epoch seconds
    val precipProbability: Double? = null,  // 0.0–1.0
    val precipIntensity: Double? = null,    // mm/h
    val precipType: PrecipType? = null,
    val temperature: Double? = null,        // °C
    val apparentTemperature: Double? = null,// °C
    val windSpeed: Double? = null,          // m/s
    val humidity: Double? = null,           // 0–100 %
    val pressure: Double? = null            // hPa / mb
)
