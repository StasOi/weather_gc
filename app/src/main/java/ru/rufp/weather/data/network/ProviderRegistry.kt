package ru.rufp.weather.data.network

/**
 * Реестр провайдеров погоды.
 * Регистрация адаптеров в одном месте — правки ядра не требуются.
 */
class ProviderRegistry {

    private val providers = mutableListOf<WeatherProvider>()

    fun register(provider: WeatherProvider) {
        providers.add(provider)
    }

    fun getAll(): List<WeatherProvider> = providers.toList()

    fun getById(id: String): WeatherProvider? = providers.find { it.id == id }

    fun getEnabledByIds(ids: List<String>): List<WeatherProvider> =
        providers.filter { it.id in ids }
}
