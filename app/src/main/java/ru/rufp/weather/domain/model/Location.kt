package ru.rufp.weather.domain.model

/**
 * Сохранённая локация пользователя.
 */
data class Location(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val isCurrent: Boolean = false
)
