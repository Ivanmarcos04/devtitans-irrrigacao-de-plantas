package com.example.irrigacaointeligente.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.irrigacaointeligente.data.local.entity.TelemetryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TelemetryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reading: TelemetryEntity)

    @Query("SELECT * FROM telemetry_logs ORDER BY timestamp DESC LIMIT 1")
    fun observeLatest(): Flow<TelemetryEntity?>

    @Query("SELECT * FROM telemetry_logs WHERE timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    fun observeSince(sinceTimestamp: Long): Flow<List<TelemetryEntity>>

    @Query("DELETE FROM telemetry_logs WHERE timestamp < :olderThanTimestamp")
    suspend fun deleteOlderThan(olderThanTimestamp: Long)
}