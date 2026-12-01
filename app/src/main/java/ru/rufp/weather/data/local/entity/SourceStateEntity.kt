package ru.rufp.weather.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Состояние источника: включён, последний статус, время последнего успеха.
 */
@Entity(tableName = "source_state")
data class SourceStateEntity(
    @PrimaryKey val sourceId: String,
    val enabled: Boolean = true,
    val lastStatus: String = "OK",
    val lastSuccessAt: Long? = null
)
