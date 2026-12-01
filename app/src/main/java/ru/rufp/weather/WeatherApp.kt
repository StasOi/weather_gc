package ru.rufp.weather

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.WorkManager
import dagger.hilt.android.HiltAndroidApp
import ru.rufp.weather.data.worker.ForecastSyncWorker
import ru.rufp.weather.data.worker.UpdateCheckWorker
import ru.rufp.weather.data.worker.WeightsRecalcWorker

@HiltAndroidApp
class WeatherApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        scheduleWorkers()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "weather_sync",
                "Синхронизация",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Фоновая синхронизация прогноза"
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun scheduleWorkers() {
        // Синхронизация каждые 30 минут
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            ForecastSyncWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            ForecastSyncWorker.periodicRequest()
        )

        // Пересчёт метрик раз в 24 часа
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            WeightsRecalcWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            androidx.work.PeriodicWorkRequestBuilder<WeightsRecalcWorker>(24, java.util.concurrent.TimeUnit.HOURS)
                .setConstraints(androidx.work.Constraints.Builder()
                    .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                    .build())
                .build()
        )

        // Проверка обновлений раз в 24 часа
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            UpdateCheckWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            androidx.work.PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, java.util.concurrent.TimeUnit.HOURS)
                .setConstraints(androidx.work.Constraints.Builder()
                    .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                    .build())
                .build()
        )
    }
}
