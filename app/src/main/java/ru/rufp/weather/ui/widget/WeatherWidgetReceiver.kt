package ru.rufp.weather.ui.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ru.rufp.weather.data.repository.ForecastRepository

/**
 * GlanceAppWidget receiver для виджета 4x1.
 * Переживает перезагрузку устройства (RECEIVE_BOOT_COMPLETED).
 */
class WeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidget()
}

/**
 * EntryPoint для инъекции ForecastRepository в виджет.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetRepositoryEntryPoint {
    fun forecastRepository(): ForecastRepository
}
