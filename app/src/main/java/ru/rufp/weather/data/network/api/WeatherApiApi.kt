package ru.rufp.weather.data.network.api

import com.google.gson.annotations.SerializedName

/**
 * API WeatherAPI.com: forecast.
 * GET /v1/forecast.json?q=...&days=2&aqi=no
 */
data class WeatherApiForecastResponse(
    @SerializedName("forecast")
    val forecast: WeatherApiForecast?
)

data class WeatherApiForecast(
    @SerializedName("forecastday")
    val days: List<WeatherApiForecastDay>?
)

data class WeatherApiForecastDay(
    @SerializedName("hour")
    val hours: List<WeatherApiHour>?
)

data class WeatherApiHour(
    @SerializedName("time_epoch")
    val timeEpoch: Int? = null,

    @SerializedName("temp_c")
    val temperature: Double? = null,

    @SerializedName("feelslike_c")
    val feelsLike: Double? = null,

    @SerializedName("wind_mps")
    val windSpeed: Double? = null,

    @SerializedName("humidity")
    val humidity: Int? = null,

    @SerializedName("pressure_mb")
    val pressure: Double? = null,

    @SerializedName("precip_mm")
    val precipMm: Double? = null,

    @SerializedName("chanceofrain")
    val chanceOfRain: Int? = null,

    @SerializedName("condition")
    val condition: WeatherApiCondition? = null
)

data class WeatherApiCondition(
    @SerializedName("text")
    val text: String? = null,

    @SerializedName("code")
    val code: Int? = null
)
