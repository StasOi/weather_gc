package ru.rufp.weather.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Сущность локации в Room.
 */
@Entity(tableName = "locations")
data class LocationEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val isCurrent: Boolean = false
)
