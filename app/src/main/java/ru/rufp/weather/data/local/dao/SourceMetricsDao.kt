package ru.rufp.weather.data.local.dao

import androidx.room.*
import ru.rufp.weather.data.local.entity.SourceMetricsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceMetricsDao {

    @Query("""
        SELECT * FROM source_metrics
        WHERE locationId = :locationId
        ORDER BY updatedAt DESC
    """)
    fun getForLocation(locationId: String): Flow<List<SourceMetricsEntity>>

    @Query("""
        SELECT * FROM source_metrics
        WHERE sourceId = :sourceId AND locationId = :locationId
        ORDER BY leadBucket ASC
    """)
    suspend fun getForSourceAndLocation(sourceId: String, locationId: String): List<SourceMetricsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(metrics: SourceMetricsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(metrics: List<SourceMetricsEntity>)

    @Query("DELETE FROM source_metrics WHERE locationId = :locationId")
    suspend fun deleteByLocation(locationId: String)
}
