package ru.rufp.weather.data.repository

import com.google.gson.Gson
import ru.rufp.weather.data.local.PreferencesKeys
import ru.rufp.weather.data.local.WeatherDatabase
import ru.rufp.weather.data.local.entity.ForecastSnapshotEntity
import ru.rufp.weather.data.local.entity.LocationEntity
import ru.rufp.weather.data.local.entity.ObservationEntity
import ru.rufp.weather.data.local.entity.SourceMetricsEntity
import ru.rufp.weather.data.local.entity.SourceStateEntity
import ru.rufp.weather.data.network.ProviderRegistry
import ru.rufp.weather.data.network.api.OpenMeteoGeoResult
import ru.rufp.weather.data.network.provider.OpenMeteoProvider
import ru.rufp.weather.domain.model.*
import ru.rufp.weather.domain.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Repository для прогнозa: синхронизация с источниками, агрегация, кэширование.
 */
class ForecastRepository(
    private val database: WeatherDatabase,
    private val cacheStore: PreferencesKeys.CacheStore,
    private val providerRegistry: ProviderRegistry,
    private val coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
) {

    private val locationDao = database.locationDao()
    private val snapshotDao = database.forecastSnapshotDao()
    private val observationDao = database.observationDao()
    private val sourceStateDao = database.sourceStateDao()
    private val sourceMetricsDao = database.sourceMetricsDao()

    private val gson = Gson()

    /**
     * Получить все локации.
     */
    fun getLocations() = locationDao.getAll()

    /**
     * Получить текущую локацию.
     */
    fun getCurrentLocation() = locationDao.getCurrent()

    /**
     * Установить текущую локацию.
     */
    suspend fun setCurrentLocation(id: String) {
        locationDao.setCurrent(id)
        cacheStore.setCurrentLocationId(id)
    }

    /**
     * Добавить локацию.
     */
    suspend fun addLocation(name: String, lat: Double, lon: Double) {
        val id = "$lat,$lon"
        locationDao.insert(LocationEntity(id, name, lat, lon, true))
        locationDao.setCurrent(id)
        cacheStore.setCurrentLocationId(id)
    }

    /**
     * Удалить локацию.
     */
    suspend fun deleteLocation(id: String) {
        locationDao.deleteById(id)
    }

    /**
     * Геокодинг города через Open-Meteo.
     */
    suspend fun geocode(city: String): Result<List<OpenMeteoGeoResult>> {
        val omProvider = providerRegistry.getById("open_meteo") as? OpenMeteoProvider
            ?: return Result.failure(IllegalStateException("Open-Meteo provider unavailable"))
        return omProvider.geocode(city)
    }

    /**
     * Главная функция синхронизации.
     * @return true если хотя бы один источник ответил успешно
     */
    suspend fun sync(): Boolean {
        val currentLocation = locationDao.getCurrent().firstOrNull()
            ?: return false

        // Убедимся, что source_state есть для всех провайдеров
        ensureSourceStates()

        // Получаем включённые источники
        val enabledStates = sourceStateDao.getAll().first().filter { it.enabled }
        val enabledIds = enabledStates.map { it.sourceId }
        val providers = providerRegistry.getEnabledByIds(enabledIds)

        if (providers.isEmpty()) return false

        // Опрашиваем источники параллельно с таймаутом 9с
        val results = coroutineScope.async {
            providers.map { provider ->
                val state = enabledStates.find { it.sourceId == provider.id }
                val apiKey = when (provider.id) {
                    "openweathermap" -> ru.rufp.weather.BuildConfig.OWM_KEY.takeIf { it.isNotEmpty() }
                    "weatherapi" -> ru.rufp.weather.BuildConfig.WEATHERAPI_KEY.takeIf { it.isNotEmpty() }
                    else -> null
                }

                val result = withTimeoutOrNull(9_000L) {
                    provider.fetchForecast(currentLocation.latitude, currentLocation.longitude, apiKey)
                }

                provider.id to result
            }
        }

        val resultMap = results.await().toMap()

        // Обновляем статусы источников
        var anySuccess = false
        for ((sourceId, result) in resultMap) {
            val state = enabledStates.find { it.sourceId == sourceId }
                ?: continue

            if (result != null && result.isSuccess) {
                val points = result.getOrNull() ?: emptyList()
                if (points.isNotEmpty()) {
                    saveSnapshots(sourceId, currentLocation.id, points)
                    sourceStateDao.updateStatus(sourceId, true, "OK", System.currentTimeMillis())
                    anySuccess = true
                } else {
                    sourceStateDao.updateStatus(sourceId, true, "ERROR", null)
                }
            } else {
                sourceStateDao.updateStatus(sourceId, true, "ERROR", state.lastSuccessAt)
            }
        }

        if (!anySuccess) return false

        // Пересчитываем метрики и агрегируем
        recomputeMetrics(currentLocation.id)
        val aggregation = reaggregate(currentLocation)

        // Сохраняем в кэш
        val cachedForecast = CachedForecast(
            locationId = currentLocation.id,
            locationName = currentLocation.name,
            issuedAt = System.currentTimeMillis(),
            precipInterval = aggregation.forecast.precipInterval,
            sourcesDisagree = aggregation.forecast.sourcesDisagree,
            hours = aggregation.forecast.hours
        )
        val json = gson.toJson(cachedForecast)
        cacheStore.setLastForecast(json)

        return true
    }

    /**
     * Обеспечивает наличие записи source_state для всех провайдеров.
     */
    private suspend fun ensureSourceStates() {
        val existingIds = sourceStateDao.getAll().first().map { it.sourceId }.toSet()
        val allProviders = providerRegistry.getAll()
        val missing = allProviders.filter { it.id !in existingIds }
        if (missing.isNotEmpty()) {
            val states = missing.map {
                SourceStateEntity(it.id, enabled = !it.requiresKey)
            }
            sourceStateDao.insertAll(states)
        }
    }

    /**
     * Сохраняет снапшоты для одного источника.
     */
    private suspend fun saveSnapshots(
        sourceId: String,
        locationId: String,
        points: List<HourPoint>
    ) {
        val entities = points.mapIndexed { index, point ->
            ForecastSnapshotEntity(
                sourceId = sourceId,
                locationId = locationId,
                targetHour = point.time,
                probability = point.precipProbability,
                intensity = point.precipIntensity,
                type = point.precipType?.name,
                temperature = point.temperature,
                apparentTemperature = point.apparentTemperature,
                windSpeed = point.windSpeed,
                humidity = point.humidity,
                pressure = point.pressure,
                rawJson = if (index == 0) point.toString() else null
            )
        }
        snapshotDao.insertAll(entities)
    }

    /**
     * Пересчёт метрик точности.
     */
    private suspend fun recomputeMetrics(locationId: String) {
        val locations = locationDao.getAll().first()
        for (location in locations) {
            // Получаем факт через Open-Meteo
            val omProvider = providerRegistry.getById("open_meteo") as? OpenMeteoProvider
                ?: continue

            // Получаем снапшоты
            val allSnapshots = snapshotDao.getLatestForLocation(locationId, 1000)
            val snapshotsBySource = allSnapshots.groupBy { it.sourceId }

            for ((sourceId, snapshots) in snapshotsBySource) {
                if (sourceId == "open_meteo") continue // Пропускаем сам Open-Meteo

                // Для каждого снапшота получаем факт
                val observations = mutableListOf<ObservationEntity>()
                for (snapshot in snapshots) {
                    val factResult = omProvider.fetchFact(
                        location.latitude, location.longitude, snapshot.targetHour
                    )
                    if (factResult.isSuccess) {
                        val fact = factResult.getOrNull()
                        if (fact != null) {
                            observations.add(
                                ObservationEntity(
                                    locationId = locationId,
                                    targetHour = snapshot.targetHour,
                                    sourceId = sourceId,
                                    predictedProbability = snapshot.probability,
                                    predictedType = snapshot.type,
                                    actualPrecipitation = fact.actualTemperature ?: 0.0,
                                    hadPrecipitation = fact.hadPrecipitation,
                                    actualType = fact.actualType?.name,
                                    actualTemperature = fact.actualTemperature
                                )
                            )
                        }
                    }
                }

                if (observations.isNotEmpty()) {
                    observationDao.insertAll(observations)
                    computeAndSaveMetrics(sourceId, locationId, observations)
                }
            }
        }
    }

    /**
     * Вычисляет и сохраняет метрики для одного источника.
     */
    private suspend fun computeAndSaveMetrics(
        sourceId: String,
        locationId: String,
        observations: List<ObservationEntity>
    ) {
        val now = System.currentTimeMillis()
        val sampleCount = observations.size

        // Brier score
        var brierSum = 0.0
        var brierCount = 0
        var hits = 0
        var misses = 0
        var falseAlarms = 0
        var typeMatches = 0

        for (obs in observations) {
            val predictedProb = obs.predictedProbability ?: continue
            val f = if (obs.hadPrecipitation) 1.0 else 0.0
            brierSum += (f - predictedProb) * (f - predictedProb)
            brierCount++

            if (predictedProb >= 0.5 && obs.hadPrecipitation) {
                hits++
            } else if (predictedProb >= 0.5 && !obs.hadPrecipitation) {
                falseAlarms++
            } else if (!obs.hadPrecipitation) {
                misses++
            }

            if (obs.predictedType != null && obs.actualType != null) {
                if (obs.predictedType == obs.actualType) typeMatches++
            }
        }

        val brier = if (brierCount > 0) brierSum / brierCount else null
        val hitRate = if (hits + misses > 0) hits.toDouble() / (hits + misses) else null
        val falseAlarmRate = if (hits + falseAlarms > 0) falseAlarms.toDouble() / (hits + falseAlarms) else null
        val csi = if (hits + falseAlarms + misses > 0) hits.toDouble() / (hits + falseAlarms + misses) else null
        val typeAccuracy = if (observations.size > 0) typeMatches.toDouble() / observations.size else null

        sourceMetricsDao.insert(
            SourceMetricsEntity(
                sourceId = sourceId,
                locationId = locationId,
                leadBucket = "24",
                brier = brier,
                maeTemperature = null,
                hitRate = hitRate,
                falseAlarmRate = falseAlarmRate,
                csi = csi,
                sampleCount = sampleCount,
                updatedAt = now
            )
        )
    }

    /**
     * Агрегирует данные из снапшотов.
     */
    private suspend fun reaggregate(location: LocationEntity): AggregationResult {
        val sourceHours = mutableMapOf<String, List<HourPoint>>()

        // Берём последние выпуски по каждому источнику (за 12 часов)
        val twelveHoursAgo = System.currentTimeMillis() / 1000 - 12 * 3600
        val allStates = sourceStateDao.getAll().first()
        val snapshots = snapshotDao.getLatestForLocation(location.id, 200)

        for (state in allStates) {
            if (snapshots.any { it.createdAt / 1000 > twelveHoursAgo }) {
                val points = snapshots.filter { it.sourceId == state.sourceId }
                    .sortedBy { it.targetHour }
                    .map { snapshotToHourPoint(it) }
                if (points.isNotEmpty()) {
                    sourceHours[state.sourceId] = points
                }
            }
        }

        // Вычисляем веса
        val metricsList = sourceMetricsDao.getForLocation(location.id).first()
        val (weights, isWarmUp) = WeightCalculator.computeWeights(metricsList.map {
            SourceMetrics(
                sourceId = it.sourceId,
                locationId = it.locationId,
                leadBucket = it.leadBucket,
                brier = it.brier,
                maeTemperature = it.maeTemperature,
                hitRate = it.hitRate,
                falseAlarmRate = it.falseAlarmRate,
                csi = it.csi,
                sampleCount = it.sampleCount,
                updatedAt = it.updatedAt
            )
        })

        // Агрегируем
        val hours = PrecipitationAggregator.aggregate(sourceHours, weights)

        // Определяем интервал
        val interval = PrecipIntervalDetector.detectInterval(hours)

        // Проверяем расхождение
        val disagree = PrecipitationAggregator.sourcesDisagree(hours)

        val forecast = AggregatedForecast(
            locationId = location.id,
            locationName = location.name,
            issuedAt = System.currentTimeMillis(),
            hours = hours,
            precipInterval = interval,
            sourcesDisagree = disagree
        )

        return AggregationResult(forecast, weights, isWarmUp)
    }

    private fun snapshotToHourPoint(snapshot: ForecastSnapshotEntity): HourPoint {
        return HourPoint(
            time = snapshot.targetHour,
            precipProbability = snapshot.probability,
            precipIntensity = snapshot.intensity,
            precipType = snapshot.type?.let { PrecipType.valueOf(it) },
            temperature = snapshot.temperature,
            apparentTemperature = snapshot.apparentTemperature,
            windSpeed = snapshot.windSpeed,
            humidity = snapshot.humidity,
            pressure = snapshot.pressure
        )
    }

    /**
     * Получить кэшированный прогноз.
     */
    fun getCachedForecast(): Flow<CachedForecast?> {
        return cacheStore.lastForecast
            .map { json ->
                if (json.isNullOrEmpty()) return@map null
                try {
                    gson.fromJson(json, CachedForecast::class.java)
                } catch (e: Exception) {
                    null
                }
            }
    }

    /**
     * Очистка старых снапшотов (старше 35 дней).
     */
    suspend fun cleanupOldSnapshots() {
        val cutoff = System.currentTimeMillis() - 35 * 24 * 3600_000L
        snapshotDao.deleteOlderThan(cutoff)
    }

    /**
     * Получить метрики источников.
     */
    fun getSourceMetrics(locationId: String) = sourceMetricsDao.getForLocation(locationId)

    /**
     * Получить состояние источников.
     */
    fun getSourceStates() = sourceStateDao.getAll()

    /**
     * Переключить источник.
     */
    suspend fun toggleSource(sourceId: String, enabled: Boolean) {
        val state = sourceStateDao.getByName(sourceId)
        state?.let {
            sourceStateDao.insert(it.copy(enabled = enabled))
        }
    }

    /**
     * Пересчёт метрик для всех локаций.
     */
    suspend fun recomputeMetricsForAll() {
        val locations = locationDao.getAll().first()
        for (location in locations) {
            recomputeMetrics(location.id)
        }
    }

    /**
     * Получить текущую локацию из кэша.
     */
    suspend fun getCurrentLocationId(): String? {
        return cacheStore.currentLocationId().first()
    }
}

/**
 * Кэш агрегированного прогноза для DataStore.
 */
data class CachedForecast(
    val locationId: String = "",
    val locationName: String = "",
    val issuedAt: Long = 0,
    val precipInterval: PrecipInterval? = null,
    val sourcesDisagree: Boolean = false,
    val hours: List<AggregatedHour> = emptyList()
)
