package ru.rufp.weather.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Метрики точности источника для локации и lead bucket.
 */
@Entity(
    tableName = "source_metrics",
    indices = [Index(value = ["sourceId", "locationId", "leadBucket"], unique = true)]
)
data class SourceMetricsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: String,
    val locationId: String,
    val leadBucket: String,
    val brier: Double?,
    val maeTemperature: Double?,
    val hitRate: Double?,
    val falseAlarmRate: Double?,
    val csi: Double?,
    val sampleCount: Int,
    val updatedAt: Long
)
