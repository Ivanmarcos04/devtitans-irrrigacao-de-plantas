package com.example.irrigacaointeligente.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.irrigacaointeligente.data.local.entity.IrrigationEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IrrigationEventDao {
    @Query("UPDATE irrigation_events SET status = 'INTERRUPTED', completedAt = :now WHERE status = 'RUNNING'")
    suspend fun interruptPending(now: Long)

    @Insert
    suspend fun insert(event: IrrigationEventEntity): Long

    @Insert
    suspend fun insertAll(events: List<IrrigationEventEntity>)

    @Query("""
        UPDATE irrigation_events 
        SET deliveredVolumeMl = :deliveredMl, status = :status, completedAt = :completedAt 
        WHERE id = :eventId
    """)
    suspend fun updateResult(eventId: Long, deliveredMl: Float, status: String, completedAt: Long)

    @Query("SELECT COALESCE(SUM(deliveredVolumeMl), 0) FROM irrigation_events WHERE requestedAt >= :sinceTimestamp")
    fun observeTotalWaterUsedSince(sinceTimestamp: Long): Flow<Float>

    @Query("SELECT * FROM irrigation_events ORDER BY requestedAt DESC LIMIT 20")
    fun observeRecentEvents(): Flow<List<IrrigationEventEntity>>

    @Query("SELECT * FROM irrigation_events WHERE requestedAt >= :sinceTimestamp ORDER BY requestedAt DESC")
    fun observeEventsSince(sinceTimestamp: Long): Flow<List<IrrigationEventEntity>>
}