package com.example.irrigacaointeligente.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "irrigation_events",
    indices = [Index(value = ["profileId"])],
    foreignKeys = [
        ForeignKey(
            entity = PlantProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class IrrigationEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long?,
    val requestedAt: Long,
    val completedAt: Long? = null,
    val triggerSource: String,         // "AI_AUTO", "MANUAL", "EMERGENCY"
    val targetVolumeMl: Float,         // Meta enviada ao ESP32 (mL)
    val deliveredVolumeMl: Float = 0f, // Volume real medido pelos pulsos do YF-S401
    val status: String                 // "PENDING", "RUNNING", "COMPLETED", "FAILED"
)