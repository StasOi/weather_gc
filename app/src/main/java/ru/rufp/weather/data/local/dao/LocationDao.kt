package ru.rufp.weather.data.local.dao

import androidx.room.*
import ru.rufp.weather.data.local.entity.LocationEntity
import ru.rufp.weather.data.local.entity.SourceStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationDao {

    @Query("SELECT * FROM locations ORDER BY isCurrent DESC, name ASC")
    fun getAll(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations WHERE isCurrent = 1 LIMIT 1")
    fun getCurrent(): Flow<LocationEntity?>

    @Query("SELECT * FROM locations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(location: LocationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(locations: List<LocationEntity>)

    @Query("UPDATE locations SET isCurrent = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun setCurrent(id: String)

    @Query("DELETE FROM locations WHERE id = :id")
    suspend fun deleteById(id: String)
}
