package ru.rufp.weather.data.network.provider

import ru.rufp.weather.data.network.WeatherProvider
import ru.rufp.weather.data.network.api.*
import ru.rufp.weather.domain.model.*
import ru.rufp.weather.domain.util.HourlyInterpolator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * OpenWeatherMap provider: 5 days / 3 hours.
 * Опциональный, требует ключ openweathermap.key.
 * 3-часовые точки линейно интерполируются на целые часы.
 */
class OpenWeatherProvider(
    private val retrofit: Retrofit
) : WeatherProvider {

    override val id = "openweathermap"
    override val name = "OpenWeatherMap"
    override val requiresKey = true

    private val owmApi: OwmForecastApi
        get() = retrofit.create(OwmForecastApi::class.java)

    override suspend fun fetchForecast(
        latitude: Double,
        longitude: Double,
        apiKey: String?
    ): Result<List<HourPoint>> = withContext(Dispatchers.IO) {
        try {
            val key = apiKey ?: return@withContext Result.failure(IllegalArgumentException("OWM key required"))
            val response = owmApi.getForecast(
                lat = latitude,
                lon = longitude,
                appid = key,
                units = "metric",
                cnt = 40 // 5 days × 8 intervals, but we need ~24 hours
            )

            val items = response.list ?: return@withContext Result.success(emptyList())

            // Сначала интерполируем на целые часы
            val interpolator = HourlyInterpolator()
            val startHour = items.firstOrNull()?.time?.times(1000)?.div(3600_000)?.times(3600) ?: 0L
            val endHour = startHour + 24 * 3600

            val interpolated = interpolator.interpolate(
                items.map { item ->
                    val precip3h = item.rain?.precipitation3h ?: item.snow?.snow3h ?: 0.0
                    val prob = item.probabilityOfPrecipitation ?: 0.0
                    val type = owmCodeToPrecipType(item.weather?.firstOrNull()?.code)

                    HourPoint(
                        time = item.time?.toLong() ?: 0L,
                        precipProbability = if (prob > 0) prob / 100.0 else null,
                        precipIntensity = if (precip3h > 0) precip3h / 3.0 else null,
                        precipType = type,
                        temperature = item.main?.temperature,
                        apparentTemperature = item.main?.feelsLike,
                        windSpeed = item.wind?.speed,
                        humidity = item.main?.humidity?.toDouble()
                    )
                },
                startHour,
                endHour
            )

            Result.success(interpolated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun owmCodeToPrecipType(code: Int?): PrecipType? {
        if (code == null) return null
        return when {
            code in 200..232 -> PrecipType.THUNDERSTORM
            code in 300..322 -> PrecipType.DRIZZLE
            code in 500..531 -> PrecipType.RAIN
            code in 600..622 -> PrecipType.SNOW
            code in 700..782 -> PrecipType.FREEZING_RAIN
            else -> PrecipType.NONE
        }
    }
}

interface OwmForecastApi {
    @GET("data/2.5/forecast")
    suspend fun getForecast(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("appid") appid: String,
        @Query("units") units: String = "metric",
        @Query("cnt") cnt: Int = 40
    ): OpenWeatherForecastResponse
}
