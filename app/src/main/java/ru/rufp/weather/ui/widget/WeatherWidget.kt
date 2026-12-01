package ru.rufp.weather.ui.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.state.GlanceStateDefinition
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import ru.rufp.weather.R
import ru.rufp.weather.data.repository.ForecastRepository
import ru.rufp.weather.domain.model.CachedForecast

class WeatherWidget : GlanceAppWidget() {

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
        stateDefinition: GlanceStateDefinition<*>
    ) {
        provideContent {
            val repository = getRepository(context)
            val cached = repository.getCachedForecast().firstOrNull()

            if (cached == null) {
                WidgetContent(
                    location = context.getString(R.string.widget_no_data),
                    temperature = "",
                    extra = "",
                    dataFrom = ""
                )
            } else {
                val now = System.currentTimeMillis() / 1000
                val currentHour = cached.hours.firstOrNull { it.time >= now }
                    ?: cached.hours.firstOrNull()
                    ?: cached.hours.lastOrNull()

                val nextHours = cached.hours
                    .filter { it.time >= (currentHour?.time ?: 0L) }
                    .take(6)

                val locationName = cached.locationName

                val temp = currentHour?.let {
                    val t = it.temperature?.toInt()
                    val sign = if (t!! >= 0) "+" else ""
                    "$sign${t}° ${it.type.glyph}"
                } ?: "—°"

                val extra = nextHours.drop(1).take(5).joinToString(" ") { hour ->
                    val h = (hour.time / 3600) % 24
                    val m = (hour.time % 3600) / 60
                    String.format("%02d:%02d %d%%", h, m, (hour.probability * 100).toInt())
                }

                val dataFrom = "Данные от ${formatTime(cached.issuedAt)}"

                WidgetContent(
                    location = locationName,
                    temperature = temp,
                    extra = extra,
                    dataFrom = dataFrom
                )
            }
        }
    }

    private fun getRepository(context: Context): ForecastRepository {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetRepositoryEntryPoint::class.java
        )
        return entryPoint.forecastRepository()
    }

    private fun formatTime(epochSeconds: Long): String {
        val h = (epochSeconds / 3600) % 24
        val m = (epochSeconds % 3600) / 60
        return String.format("%02d:%02d", h, m)
    }
}

data class WidgetContent(
    val location: String,
    val temperature: String,
    val extra: String,
    val dataFrom: String
)
