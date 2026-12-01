package ru.rufp.weather.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Снапшот прогноза от одного источника для локации и часа.
 * Индекс: sourceId + locationId + targetHour.
 */
@Entity(
    tableName = "forecast_snapshots",
    indices = [Index(value = ["sourceId", "locationId", "targetHour"], unique = true)]
)
data class ForecastSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: String,
    val locationId: String,
    val targetHour: Long,        // epoch seconds
    val probability: Double?,
    val intensity: Double?,
    val type: String?,           // PrecipType name
    val temperature: Double?,
    val apparentTemperature: Double?,
    val windSpeed: Double?,
    val humidity: Double?,
    val pressure: Double?,
    val rawJson: String?,        // сырой JSON — только для первого выпуска
    val createdAt: Long = System.currentTimeMillis()
)
