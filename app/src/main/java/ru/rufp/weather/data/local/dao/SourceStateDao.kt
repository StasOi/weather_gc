package ru.rufp.weather.data.local.dao

import androidx.room.*
import ru.rufp.weather.data.local.entity.SourceStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceStateDao {

    @Query("SELECT * FROM source_state ORDER BY sourceId")
    fun getAll(): Flow<List<SourceStateEntity>>

    @Query("SELECT * FROM source_state WHERE sourceId = :sourceId LIMIT 1")
    suspend fun getByName(sourceId: String): SourceStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(state: SourceStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(states: List<SourceStateEntity>)

    @Query("UPDATE source_state SET enabled = :enabled, lastStatus = :status, lastSuccessAt = :lastSuccessAt WHERE sourceId = :sourceId")
    suspend fun updateStatus(sourceId: String, enabled: Boolean, status: String, lastSuccessAt: Long?)

    @Query("DELETE FROM source_state WHERE sourceId = :sourceId")
    suspend fun deleteByName(sourceId: String)
}
