package ru.rufp.weather.data.network.provider

import ru.rufp.weather.data.network.WeatherProvider
import ru.rufp.weather.data.network.api.WeatherApiForecastResponse
import ru.rufp.weather.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * WeatherAPI.com provider.
 * Опциональный, требует ключ weatherapi.key.
 */
class WeatherApiProvider(
    private val retrofit: Retrofit
) : WeatherProvider {

    override val id = "weatherapi"
    override val name = "WeatherAPI.com"
    override val requiresKey = true

    private val weatherApi: WeatherApiService
        get() = retrofit.create(WeatherApiService::class.java)

    override suspend fun fetchForecast(
        latitude: Double,
        longitude: Double,
        apiKey: String?
    ): Result<List<HourPoint>> = withContext(Dispatchers.IO) {
        try {
            val key = apiKey ?: return@withContext Result.failure(IllegalArgumentException("WeatherAPI key required"))
            val response = weatherApi.getForecast(
                q = "$latitude,$longitude",
                key = key,
                days = 2,
                aqi = "no"
            )

            val days = response.forecast?.days ?: return@withContext Result.success(emptyList())
            val points = mutableListOf<HourPoint>()

            days.forEach { day ->
                day.hours?.forEach { hour ->
                    val timeEpoch = hour.timeEpoch?.toLong() ?: 0L
                    val precipMm = hour.precipMm ?: 0.0
                    val chanceOfRain = hour.chanceOfRain ?: 0
                    val type = weatherApiConditionToPrecipType(hour.condition?.code)

                    points.add(
                        HourPoint(
                            time = timeEpoch,
                            precipProbability = if (chanceOfRain > 0) chanceOfRain / 100.0 else null,
                            precipIntensity = if (precipMm > 0) precipMm else null,
                            precipType = if (precipMm > 0) type else PrecipType.NONE,
                            temperature = hour.temperature,
                            apparentTemperature = hour.feelsLike,
                            windSpeed = hour.windSpeed,
                            humidity = hour.humidity?.toDouble(),
                            pressure = hour.pressure
                        )
                    )
                }
            }
            Result.success(points)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun weatherApiConditionToPrecipType(code: Int?): PrecipType? {
        if (code == null) return null
        return when {
            code in 1000..1003 -> PrecipType.NONE
            code in 1006..1009 -> PrecipType.DRIZZLE
            code in 1063..1066 -> PrecipType.RAIN
            code in 1069..1072 -> PrecipType.HEAVY_RAIN
            code == 1087 -> PrecipType.THUNDERSTORM
            code in 1114..1117 -> PrecipType.SNOW
            code in 1135..1147 -> PrecipType.FREEZING_RAIN
            code in 1150..1153 -> PrecipType.WET_SNOW
            else -> PrecipType.NONE
        }
    }
}

interface WeatherApiService {
    @GET("v1/forecast.json")
    suspend fun getForecast(
        @Query("q") q: String,
        @Query("key") key: String,
        @Query("days") days: Int = 2,
        @Query("aqi") aqi: String = "no"
    ): WeatherApiForecastResponse
}
