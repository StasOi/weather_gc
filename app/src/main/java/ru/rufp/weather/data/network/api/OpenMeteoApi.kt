package ru.rufp.weather.data.network.api

import com.google.gson.annotations.SerializedName

/**
 * API Open-Meteo: прогноз.
 * GET /v1/forecast?latitude=...&longitude=...&hourly=...&past_days=...&forecast_days=1
 */
data class OpenMeteoForecastResponse(
    @SerializedName("hourly")
    val hourly: OpenMeteoHourly?
)

data class OpenMeteoHourly(
    @SerializedName("time")
    val times: List<String>? = null,

    @SerializedName("temperature_2m")
    val temperature: List<Double?>? = null,

    @SerializedName("precipitation")
    val precipitation: List<Double?>? = null,

    @SerializedName("weather_code")
    val weatherCode: List<Int?>? = null
)

/**
 * API Open-Meteo: геокодинг.
 */
data class OpenMeteoGeocodingResponse(
    val results: List<OpenMeteoGeoResult>?
)

data class OpenMeteoGeoResult(
    @SerializedName("id")
    val id: Int? = null,

    @SerializedName("name")
    val name: String? = null,

    @SerializedName("latitude")
    val latitude: Double? = null,

    @SerializedName("longitude")
    val longitude: Double? = null,

    @SerializedName("country")
    val country: String? = null,

    @SerializedName("admin1")
    val admin1: String? = null
) {
    /**
     * Форматирует «имя, страна» или «имя, адм1, страна».
     */
    fun displayName(): String {
        val parts = mutableListOf<String>()
        name?.let { parts.add(it) }
        admin1?.let { parts.add(it) }
        country?.let { parts.add(it) }
        return parts.joinToString(", ")
    }
}
