package ru.rufp.weather.data.local.dao

import androidx.room.*
import ru.rufp.weather.data.local.entity.ObservationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ObservationDao {

    @Query("""
        SELECT * FROM observations
        WHERE locationId = :locationId
        ORDER BY targetHour ASC
    """)
    fun getForLocation(locationId: String): Flow<List<ObservationEntity>>

    @Query("""
        SELECT * FROM observations
        WHERE locationId = :locationId
    """)
    suspend fun getAllForLocation(locationId: String): List<ObservationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(observation: ObservationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(observations: List<ObservationEntity>)

    @Query("DELETE FROM observations WHERE locationId = :locationId")
    suspend fun deleteByLocation(locationId: String)
}
