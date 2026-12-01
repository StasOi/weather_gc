package ru.rufp.weather.data.network

import ru.rufp.weather.domain.model.HourPoint

/**
 * Интерфейс для всех погодных провайдеров.
 * Каждый провайдер реализует этот интерфейс и регистрируется в ProviderRegistry.
 */
interface WeatherProvider {

    /**
     * Уникальный идентификатор провайдера.
     */
    val id: String

    /**
     * Отображаемое имя.
     */
    val name: String

    /**
     * Требуется ли API-ключ.
     */
    val requiresKey: Boolean

    /**
     * Получает почасовой прогноз для координат.
     * @return список HourPoint или пустой список при ошибке
     */
    suspend fun fetchForecast(
        latitude: Double,
        longitude: Double,
        apiKey: String?
    ): Result<List<HourPoint>>
}
