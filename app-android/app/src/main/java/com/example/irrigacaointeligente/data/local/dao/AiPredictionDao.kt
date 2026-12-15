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

    @Query("SELECT * FROM ai_predictions ORDER BY timestamp DESC LIMIT 1")
    fun observeLatestPrediction(): Flow<AiPredictionEntity?>
}