package com.example.irrigacaointeligente.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.irrigacaointeligente.data.local.entity.AiPredictionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AiPredictionDao {
    @Insert
    suspend fun insert(prediction: AiPredictionEntity)

    @Insert
    suspend fun insertAll(predictions: List<AiPredictionEntity>)

    @Query("SELECT * FROM ai_predictions WHERE timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    fun observeSince(sinceTimestamp: Long): Flow<List<AiPredictionEntity>>

    @Query("SELECT * FROM ai_predictions WHERE profileId = :profileId AND timestamp BETWEEN :start AND :now ORDER BY timestamp DESC, id DESC LIMIT 1")
    suspend fun current(profileId: Long, start: Long, now: Long): AiPredictionEntity?

    @Query("UPDATE ai_predictions SET wasExecuted = 1 WHERE id = :predictionId")
    suspend fun markExecuted(predictionId: Long)
}