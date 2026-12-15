package com.example.irrigacaointeligente.data.local

import com.example.irrigacaointeligente.data.local.entity.IrrigationEventEntity
import com.example.irrigacaointeligente.data.local.entity.PlantProfileEntity
import com.example.irrigacaointeligente.data.local.entity.TelemetryEntity
import com.example.irrigacaointeligente.data.local.entity.AiPredictionEntity
import kotlinx.coroutines.flow.Flow

class IrrigationRepository(private val db: AppDatabase) {

    // Leituras reativas para Dashboard e Perfis (IHM Touchscreen)
    val latestTelemetry: Flow<TelemetryEntity?> = db.telemetryDao().observeLatest()
    val activeProfile: Flow<PlantProfileEntity?> = db.plantProfileDao().observeActiveProfile()
    val allProfiles: Flow<List<PlantProfileEntity>> = db.plantProfileDao().observeAll()
    val recentIrrigations: Flow<List<IrrigationEventEntity>> = db.irrigationEventDao().observeRecentEvents()
    val latestAiPrediction: Flow<AiPredictionEntity?> = db.aiPredictionDao().observeLatestPrediction()

    fun getTelemetryHistory(sinceTimestamp: Long): Flow<List<TelemetryEntity>> =
        db.telemetryDao().observeSince(sinceTimestamp)

    fun getTelemetryBetween(startTimestamp: Long, endTimestamp: Long): Flow<List<TelemetryEntity>> =
        db.telemetryDao().observeBetween(startTimestamp, endTimestamp)

    fun getIrrigationsSince(sinceTimestamp: Long): Flow<List<IrrigationEventEntity>> =
        db.irrigationEventDao().observeEventsSince(sinceTimestamp)

    fun getPredictionsSince(sinceTimestamp: Long): Flow<List<AiPredictionEntity>> =
        db.aiPredictionDao().observeSince(sinceTimestamp)

    fun getWaterConsumptionSince(sinceTimestamp: Long): Flow<Float> =
        db.irrigationEventDao().observeTotalWaterUsedSince(sinceTimestamp)

    // Escritas para o simulador (hoje) e para o MQTT / IA (na integração)
    suspend fun saveTelemetry(reading: TelemetryEntity) {
        db.telemetryDao().insert(reading)
    }

    suspend fun saveProfile(profile: PlantProfileEntity) {
        db.plantProfileDao().saveProfile(profile)
    }

    suspend fun selectActiveProfile(profileId: Long) {
        db.plantProfileDao().setActiveProfile(profileId)
    }

    suspend fun registerIrrigationCommand(event: IrrigationEventEntity): Long {
        return db.irrigationEventDao().insert(event)
    }

    suspend fun completeIrrigation(eventId: Long, deliveredMl: Float, success: Boolean) {
        val status = if (success) "COMPLETED" else "FAILED"
        db.irrigationEventDao().updateResult(
            eventId = eventId,
            deliveredMl = deliveredMl,
            status = status,
            completedAt = System.currentTimeMillis()
        )
    }

    suspend fun saveAiPrediction(prediction: AiPredictionEntity) {
        db.aiPredictionDao().insert(prediction)
    }

    suspend fun markPredictionExecuted(predictionId: Long) {
        db.aiPredictionDao().markExecuted(predictionId)
    }

    suspend fun cleanOldTelemetry(daysToKeep: Int = 30) {
        val cutoff = System.currentTimeMillis() - (daysToKeep * 24L * 60L * 60L * 1000L)
        db.telemetryDao().deleteOlderThan(cutoff)
    }
}