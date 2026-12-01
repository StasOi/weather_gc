package ru.rufp.weather.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Ключи DataStore Preferences.
 */
object PreferencesKeys {

    val LAST_FORECAST_KEY = preferencesKey<String>("last_forecast")
    val CURRENT_LOCATION_ID_KEY = preferencesKey<String>("current_location_id")
    val UPDATE_INFO_KEY = preferencesKey<String>("update_info")

    /**
     * Сохранённый JSON агрегированного прогноза.
     */
    data class CacheStore(private val dataStore: DataStore<androidx.datastore.preferences.core.Preferences>) {

        val lastForecast: Flow<String?> = dataStore.data.map { prefs ->
            prefs[LAST_FORECAST_KEY]
        }

        suspend fun setLastForecast(json: String) {
            dataStore.edit { prefs ->
                prefs[LAST_FORECAST_KEY] = json
            }
        }

        fun currentLocationId(): Flow<String?> = dataStore.data.map { prefs ->
            prefs[CURRENT_LOCATION_ID_KEY]
        }

        suspend fun setCurrentLocationId(id: String) {
            dataStore.edit { prefs ->
                prefs[CURRENT_LOCATION_ID_KEY] = id
            }
        }

        val updateInfo: Flow<String?> = dataStore.data.map { prefs ->
            prefs[UPDATE_INFO_KEY]
        }

        suspend fun setUpdateInfo(json: String) {
            dataStore.edit { prefs ->
                prefs[UPDATE_INFO_KEY] = json
            }
        }

        suspend fun clearUpdateInfo() {
            dataStore.edit { prefs ->
                prefs.remove(UPDATE_INFO_KEY)
            }
        }
    }
}
