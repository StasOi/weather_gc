package ru.rufp.weather.data.local.dao

import androidx.room.*
import ru.rufp.weather.data.local.entity.ForecastSnapshotEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ForecastSnapshotDao {

    @Query("""
        SELECT * FROM forecast_snapshots
        WHERE locationId = :locationId AND sourceId = :sourceId
        ORDER BY targetHour ASC
    """)
    fun getForLocationAndSource(locationId: String, sourceId: String): Flow<List<ForecastSnapshotEntity>>

    @Query("""
        SELECT * FROM forecast_snapshots
        WHERE locationId = :locationId
        ORDER BY createdAt DESC
        LIMIT :limit
    """)
    suspend fun getLatestForLocation(locationId: String, limit: Int = 100): List<ForecastSnapshotEntity>

    @Query("""
        SELECT * FROM forecast_snapshots
        WHERE locationId = :locationId AND sourceId = :sourceId AND targetHour = :targetHour
        LIMIT 1
    """)
    suspend fun getSnapshot(locationId: String, sourceId: String, targetHour: Long): ForecastSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snapshot: ForecastSnapshotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(snapshots: List<ForecastSnapshotEntity>)

    @Query("DELETE FROM forecast_snapshots WHERE createdAt < :cutoffMs")
    suspend fun deleteOlderThan(cutoffMs: Long)
}
