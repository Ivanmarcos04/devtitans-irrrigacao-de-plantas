package com.example.irrigacaointeligente.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ai_predictions",
    indices = [Index(value = ["profileId"])],
    foreignKeys = [
        ForeignKey(
            entity = PlantProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AiPredictionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val profileId: Long,
    val predictedLossMl: Float,     // Perda hídrica (evapotranspiração) prevista
    val recommendedVolumeMl: Float, // Meta recomendada em mL
    val recommendedWindow: String,  // Ex: "06:30 - 07:00"
    val wasExecuted: Boolean = false
)