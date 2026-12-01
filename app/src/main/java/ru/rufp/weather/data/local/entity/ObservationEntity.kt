package ru.rufp.weather.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Наблюдение для расчёта метрик.
 * Уникальный индекс: locationId + targetHour.
 */
@Entity(
    tableName = "observations",
    indices = [Index(value = ["locationId", "targetHour"], unique = true)]
)
data class ObservationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val locationId: String,
    val targetHour: Long,
    val sourceId: String,
    val predictedProbability: Double?,
    val predictedType: String?,
    val actualPrecipitation: Double,    // mm
    val hadPrecipitation: Boolean,
    val actualType: String?,
    val actualTemperature: Double?,
    val createdAt: Long = System.currentTimeMillis()
)
