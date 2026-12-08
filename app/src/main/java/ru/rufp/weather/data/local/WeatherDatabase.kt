package ru.rufp.weather.data.local

import androidx.room.*
import ru.rufp.weather.data.local.dao.*
import ru.rufp.weather.data.local.entity.*

@Database(
    entities = [
        LocationEntity::class,
        ForecastSnapshotEntity::class,
        ObservationEntity::class,
        SourceStateEntity::class,
        SourceMetricsEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class WeatherDatabase : RoomDatabase() {

    abstract fun locationDao(): LocationDao
    abstract fun forecastSnapshotDao(): ForecastSnapshotDao
    abstract fun observationDao(): ObservationDao
    abstract fun sourceStateDao(): SourceStateDao
    abstract fun sourceMetricsDao(): SourceMetricsDao

    companion object {
        const val DATABASE_NAME = "weather_db"

        // Миграция 1→2: чистим строки удалённых источников (Яндекс, Гисметео, Radar)
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Удаляем source_state для удалённых источников
                listOf("yandex", "gismeteo", "radar").forEach { sourceId ->
                    try {
                        db.execSQL("DELETE FROM source_state WHERE sourceId = '$sourceId'")
                    } catch (e: Exception) {
                        // Таблица может не существовать в старых версиях
                    }
                }
            }
        }

        val ALL_MIGRATIONS: Array<androidx.room.migration.Migration> = arrayOf(MIGRATION_1_2)
    }
}
