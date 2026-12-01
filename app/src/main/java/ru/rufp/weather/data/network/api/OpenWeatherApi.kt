package ru.rufp.weather.data.network.api

import com.google.gson.annotations.SerializedName

/**
 * API OpenWeatherMap: 5-day / 3-hour forecast.
 * GET /data/2.5/forecast?lat=...&lon=...&appid=...
 */
data class OpenWeatherForecastResponse(
    @SerializedName("list")
    val list: List<OWMForecastItem>?
)

data class OWMForecastItem(
    @SerializedName("dt")
    val time: Int? = null,

    @SerializedName("pop")
    val probabilityOfPrecipitation: Double? = null,

    @SerializedName("rain")
    val rain: OWMRain? = null,

    @SerializedName("snow")
    val snow: OWMSnow? = null,

    @SerializedName("weather")
    val weather: List<OWMWeather>? = null,

    @SerializedName("main")
    val main: OWMMain? = null,

    @SerializedName("wind")
    val wind: OWMWind? = null
)

data class OWMRain(
    @SerializedName("3h")
    val precipitation3h: Double? = null
)

data class OWMSnow(
    @SerializedName("3h")
    val snow3h: Double? = null
)

data class OWMWeather(
    @SerializedName("id")
    val code: Int? = null,

    @SerializedName("main")
    val main: String? = null
)

data class OWMMain(
    @SerializedName("temp")
    val temperature: Double? = null,

    @SerializedName("feels_like")
    val feelsLike: Double? = null,

    @SerializedName("humidity")
    val humidity: Int? = null
)

data class OWMWind(
    @SerializedName("speed")
    val speed: Double? = null
)
