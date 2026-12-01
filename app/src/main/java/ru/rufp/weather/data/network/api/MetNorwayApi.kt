package ru.rufp.weather.data.network.api

import com.google.gson.annotations.SerializedName

/**
 * API MET Norway: compact forecast format.
 * GET /weatherapi/data/v2/compact/{location}
 */
data class MetNorwayForecastResponse(
    @SerializedName("properties")
    val properties: MetNorwayProperties?
)

data class MetNorwayProperties(
    @SerializedName("timeseries")
    val timeseries: List<MetNorwayTimeSeries>?
)

data class MetNorwayTimeSeries(
    @SerializedName("time")
    val time: String? = null,

    @SerializedName("data")
    val data: MetNorwayData? = null
)

data class MetNorwayData(
    @SerializedName("instant")
    val instant: MetNorwayInstant? = null,

    @SerializedName("next_1_hours")
    val next1Hours: MetNorwaySummary? = null,

    @SerializedName("next_6_hours")
    val next6Hours: MetNorwaySummary? = null
)

data class MetNorwayInstant(
    @SerializedName("air_temperature")
    val temperature: Double? = null,

    @SerializedName("wind_speed")
    val windSpeed: Double? = null,

    @SerializedName("relative_humidity")
    val humidity: Double? = null,

    @SerializedName("air_pressure_at_sea_level")
    val pressure: Double? = null
)

data class MetNorwaySummary(
    @SerializedName("fastest_alternative")
    val fastestAlternative: MetNorwayFastestAlt? = null
)

data class MetNorwayFastestAlt(
    @SerializedName("variables")
    val variables: List<MetNorwayVariable>? = null
)

data class MetNorwayVariable(
    @SerializedName("name")
    val name: String? = null,

    @SerializedName("units")
    val units: String? = null,

    @SerializedName("values")
    val values: MetNorwayValues? = null
)

data class MetNorwayValues(
    @SerializedName("probability_of_precipitation")
    val probabilityOfPrecipitation: Double? = null,

    @SerializedName("precipitation_amount")
    val precipitationAmount: Double? = null
)
