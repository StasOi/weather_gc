package ru.rufp.weather.ui.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideGlance
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import ru.rufp.weather.data.repository.ForecastRepository
import ru.rufp.weather.di.RepositoryModule
import kotlinx.coroutines.flow.first

/**
 * GlanceAppWidget receiver для виджета 4x1.
 * Переживает перезагрузку устройства (RECEIVE_BOOT_COMPLETED).
 */
class WeatherWidgetReceiver : androidx.glance.appwidget.GlanceAppWidgetReceiver() {
    override val glanceAppWidget: WeatherWidget = WeatherWidget()
}

/**
 * EntryPoint для инъекции ForecastRepository в виджет.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetRepositoryEntryPoint {
    fun forecastRepository(): ForecastRepository
}
