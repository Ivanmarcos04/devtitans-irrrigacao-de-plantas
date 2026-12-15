package com.example.irrigacaointeligente.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "plant_profiles")
data class PlantProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,               // Ex: "Manjericão", "Cacto"
    val plantType: String,          // Ex: "Hortaliça", "Suculenta"
    val soilType: String,           // Ex: "Humoso", "Arenoso", "Argiloso"
    val minSoilMoisture: Float,     // % mínima para acionar rega
    val maxSoilMoisture: Float,     // % ideal após a rega
    val windowStartHour: Int,       // Hora inicial permitida (ex: 6 para 06:00)
    val windowEndHour: Int,         // Hora final permitida (ex: 9 para 09:00)
    val notes: String? = null,      // Dicas agronômicas específicas
    val isActive: Boolean = false   // Indica o perfil em uso no momento
)