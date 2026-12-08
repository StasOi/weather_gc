package ru.rufp.weather.data.network.provider

import ru.rufp.weather.data.network.WeatherProvider
import ru.rufp.weather.data.network.api.MetNorwayForecastResponse
import ru.rufp.weather.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.text.SimpleDateFormat
import java.util.*

/**
 * MET Norway provider: compact format. Без ключа.
 * Если probability_of_precipitation отсутствует — оценивается по интенсивности.
 */
class MetNorwayProvider(
    private val retrofit: Retrofit
) : WeatherProvider {

    override val id = "met_norway"
    override val name = "MET Norway"
    override val requiresKey = false

    private val metApi: MetNorwayApiService
        get() = retrofit.create(MetNorwayApiService::class.java)

    override suspend fun fetchForecast(
        latitude: Double,
        longitude: Double,
        apiKey: String?
    ): Result<List<HourPoint>> = withContext(Dispatchers.IO) {
        try {
            val response = metApi.getForecast(
                latitude = latitude,
                longitude = longitude
            )

            val timeseries = response.properties?.timeseries ?: return@withContext Result.success(emptyList())
            val points = mutableListOf<HourPoint>()

            timeseries.forEach { ts ->
                val time = parseIsoTime(ts.time ?: return@forEach)
                val data = ts.data

                val instant = data?.instant
                val temp = instant?.temperature
                val wind = instant?.windSpeed
                val humidity = instant?.humidity
                val pressure = instant?.pressure

                // Ищем probability из next_1_hours или next_6_hours
                val prob = data?.next1Hours?.fastestAlternative?.variables
                    ?.firstOrNull { it.name == "probability_of_precipitation" }
                    ?.values?.probabilityOfPrecipitation
                    ?: data?.next6Hours?.fastestAlternative?.variables
                        ?.firstOrNull { it.name == "probability_of_precipitation" }
                        ?.values?.probabilityOfPrecipitation

                // Intensity из precipitation_amount
                val intensity = data?.next1Hours?.fastestAlternative?.variables
                    ?.firstOrNull { it.name == "precipitation_amount" }
                    ?.values?.precipitationAmount

                // Оценка вероятности если отсутствует
                val finalProb = prob ?: estimateProbability(intensity)

                val type = if (finalProb > 0.3) {
                    if (temp != null && temp < 0) PrecipType.SNOW else PrecipType.RAIN
                } else {
                    PrecipType.NONE
                }

                points.add(
                    HourPoint(
                        time = time,
                        precipProbability = finalProb,
                        precipIntensity = intensity,
                        precipType = type,
                        temperature = temp,
                        windSpeed = wind,
                        humidity = humidity,
                        pressure = pressure
                    )
                )
            }
            Result.success(points)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun estimateProbability(intensity: Double?): Double {
        if (intensity == null) return 0.05
        return if (intensity > 0.05) 0.7 else 0.05
    }

    companion object {
        private fun parseIsoTime(s: String): Long {
            return try {
                val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                sdf.parse(s)?.time?.div(1000) ?: 0L
            } catch (e: Exception) {
                0L
            }
        }
    }
}

interface MetNorwayApiService {
    @GET("weatherapi/data/v2/compact/{latitude},{longitude}")
    suspend fun getForecast(
        @Path("latitude") latitude: Double,
        @Path("longitude") longitude: Double
    ): MetNorwayForecastResponse
}
