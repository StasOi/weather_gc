package ru.rufp.weather.data.network.provider

import ru.rufp.weather.data.network.WeatherProvider
import ru.rufp.weather.data.network.api.OpenMeteoForecastResponse
import ru.rufp.weather.data.network.api.OpenMeteoGeocodingResponse
import ru.rufp.weather.data.network.api.OpenMeteoGeoResult
import ru.rufp.weather.domain.model.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs

/**
 * Open-Meteo provider: прогноз + факт + геокодинг. Без ключа.
 */
class OpenMeteoProvider(
    private val retrofit: Retrofit,
    private val gson: Gson
) : WeatherProvider {

    override val id = "open_meteo"
    override val name = "Open-Meteo"
    override val requiresKey = false

    private val forecastApi: OpenMeteoForecastApi
        get() = retrofit.create(OpenMeteoForecastApi::class.java)

    private val geocodingApi: OpenMeteoGeocodingApi
        get() = retrofit.create(OpenMeteoGeocodingApi::class.java)

    override suspend fun fetchForecast(
        latitude: Double,
        longitude: Double,
        apiKey: String?
    ): Result<List<HourPoint>> = withContext(Dispatchers.IO) {
        try {
            // Прогноз на 1 день
            val forecastResponse = forecastApi.getForecast(
                latitude = latitude,
                longitude = longitude,
                hourly = "temperature_2m,precipitation,weather_code",
                forecastDays = 1
            )

            val hourly = forecastResponse.hourly ?: return@withContext Result.success(emptyList())
            val points = mutableListOf<HourPoint>()

            hourly.times?.forEachIndexed { index, timeStr ->
                val epoch = parseIsoTime(timeStr)
                val temp = hourly.temperature?.getOrNull(index)
                val precip = hourly.precipitation?.getOrNull(index)
                val wmoCode = hourly.weatherCode?.getOrNull(index)

                val type = wmoCodeToPrecipType(wmoCode)
                points.add(
                    HourPoint(
                        time = epoch,
                        precipProbability = if (precip != null && precip >= 0.1) 0.8 else 0.0,
                        precipIntensity = precip,
                        precipType = type,
                        temperature = temp
                    )
                )
            }
            Result.success(points)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Получает факт (past_days=1) для наблюдения.
     */
    suspend fun fetchFact(
        latitude: Double,
        longitude: Double,
        targetHour: Long
    ): Result<FactData> = withContext(Dispatchers.IO) {
        try {
            val targetDate = Date((targetHour - 3600) * 1000)
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val dateStr = dateFormat.format(targetDate)

            val response = forecastApi.getForecast(
                latitude = latitude,
                longitude = longitude,
                hourly = "temperature_2m,precipitation,weather_code",
                pastDays = 1,
                forecastDays = 0
            )

            val hourly = response.hourly ?: return@withContext Result.success(FactData())
            val targetHourStr = SimpleDateFormat("yyyy-MM-dd'T'HH:00", Locale.US).format(targetDate)

            val idx = hourly.times?.indexOf(targetHourStr) ?: -1
            if (idx < 0) return@withContext Result.success(FactData())

            val mm = hourly.precipitation?.getOrNull(idx) ?: 0.0
            val hadPrecipitation = mm >= 0.1
            val wmoCode = hourly.weatherCode?.getOrNull(idx)
            val temp = hourly.temperature?.getOrNull(idx)

            Result.success(
                FactData(
                    hadPrecipitation = hadPrecipitation,
                    actualType = wmoCodeToPrecipType(wmoCode),
                    actualTemperature = temp
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Геокодинг города.
     */
    suspend fun geocode(city: String): Result<List<OpenMeteoGeoResult>> = withContext(Dispatchers.IO) {
        try {
            val response = geocodingApi.geocode(query = city, maxResults = 5)
            Result.success(response.results ?: emptyList())
        } catch (e: Exception) {
            Result.failure(e)
        }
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

        private fun wmoCodeToPrecipType(code: Int?): PrecipType? {
            if (code == null) return null
            return when (code) {
                0 -> PrecipType.NONE
                51, 53, 55 -> PrecipType.DRIZZLE
                61, 63, 65 -> PrecipType.RAIN
                55, 65 -> PrecipType.HEAVY_RAIN
                71, 73, 75 -> PrecipType.SNOW
                77 -> PrecipType.WET_SNOW
                80, 81, 82 -> PrecipType.RAIN
                85, 86 -> PrecipType.SNOW
                95 -> PrecipType.THUNDERSTORM
                96, 99 -> PrecipType.HAIL
                else -> PrecipType.NONE
            }
        }
    }
}

data class FactData(
    val hadPrecipitation: Boolean = false,
    val actualType: PrecipType? = null,
    val actualTemperature: Double? = null
)

interface OpenMeteoForecastApi {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String,
        @Query("forecast_days") forecastDays: Int = 1,
        @Query("past_days") pastDays: Int = 0
    ): OpenMeteoForecastResponse
}

interface OpenMeteoGeocodingApi {
    @GET("v1/search")
    suspend fun geocode(
        @Query("name") query: String,
        @Query("maxResults") maxResults: Int = 5
    ): OpenMeteoGeocodingResponse
}
