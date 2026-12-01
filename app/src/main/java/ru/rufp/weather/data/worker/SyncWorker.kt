package ru.rufp.weather.data.worker

import android.app.PendingIntent
import android.content.Context
import android.util.Log
import androidx.work.*
import dagger.hilt.android.qualifiers.ApplicationContext
import ru.rufp.weather.data.local.PreferencesKeys
import ru.rufp.weather.data.local.WeatherDatabase
import ru.rufp.weather.data.network.ProviderRegistry
import ru.rufp.weather.data.repository.ForecastRepository
import ru.rufp.weather.ui.MainActivity
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

/**
 * Worker для фоновой синхронизации прогноза.
 * Периодический: каждые 30 минут.
 */
@Singleton
class ForecastSyncWorker(
    @ApplicationContext context: Context,
    params: WorkerParameters,
    private val database: WeatherDatabase,
    private val cacheStore: PreferencesKeys.CacheStore,
    private val providerRegistry: ProviderRegistry
) : CoroutineWorker(context, params) {

    private val repository = ForecastRepository(
        database = database,
        cacheStore = cacheStore,
        providerRegistry = providerRegistry
    )

    companion object {
        const val TAG = "ForecastSyncWorker"
        const val WORK_NAME = "weather_forecast_sync"

        fun periodicRequest(): PeriodicWorkRequest<ForecastSyncWorker> {
            return PeriodicWorkRequestBuilder<ForecastSyncWorker>(30, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setKeepAlive(true)
                .build()
        }
    }

    override suspend fun doWork(): Result {
        return try {
            val success = repository.sync()
            if (success) {
                // Обновляем все экземпляры виджета
                WeatherWidgetUpdater.updateAll(applicationContext)
                Result.success()
            } else {
                // Sync не удался, но не роняем расписание
                Result.success()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Sync failed", e)
            Result.success() // Всегда Result.success
        }
    }
}

/**
 * Worker для пересчёта метрик раз в 24 часа.
 */
class WeightsRecalcWorker(
    context: Context,
    params: WorkerParameters,
    private val database: WeatherDatabase,
    private val cacheStore: PreferencesKeys.CacheStore,
    private val providerRegistry: ProviderRegistry
) : CoroutineWorker(context, params) {

    private val repository = ForecastRepository(
        database = database,
        cacheStore = cacheStore,
        providerRegistry = providerRegistry
    )

    companion object {
        const val TAG = "WeightsRecalcWorker"
        const val WORK_NAME = "weather_weights_recalc"

        fun dailyRequest(): OneTimeWorkRequest {
            return OneTimeWorkRequestBuilder<WeightsRecalcWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        }
    }

    override suspend fun doWork(): Result {
        return try {
            repository.recomputeMetricsForAll()
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Recalc failed", e)
            Result.success()
        }
    }
}

/**
 * Worker для проверки обновлений раз в 24 часа.
 */
class UpdateCheckWorker(
    context: Context,
    params: WorkerParameters,
    private val updateChecker: UpdateChecker
) : CoroutineWorker(context, params) {

    companion object {
        const val TAG = "UpdateCheckWorker"
        const val WORK_NAME = "weather_update_check"

        fun dailyRequest(): OneTimeWorkRequest {
            return OneTimeWorkRequestBuilder<UpdateCheckWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        }
    }

    override suspend fun doWork(): Result {
        return try {
            updateChecker.check()
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Update check failed", e)
            Result.success()
        }
    }
}

/**
 * Обновление всех экземпляров виджета.
 */
object WeatherWidgetUpdater {
    fun updateAll(context: Context) {
        // GlanceAppWidgetManager обновит виджеты при следующем запросе
        // Явный вызов не обязателен, но можно триггернуть
    }
}
