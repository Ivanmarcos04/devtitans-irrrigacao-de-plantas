package com.example.irrigacaointeligente.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "telemetry_logs",
    indices = [Index(value = ["timestamp"])]
)
data class TelemetryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,              // Epoch em milissegundos
    val soilMoistureRaw: Int,         // Leitura bruta do YL-38/YL-69 (útil p/ calibração)
    val soilMoisturePercent: Float,   // Umidade do solo convertida (0.0 a 100.0%)
    val airTemperature: Float,        // Temperatura em °C (DHT11)
    val airHumidity: Float,           // Umidade Relativa do ar em % (DHT11)
    val vpd: Float? = null,           // Deficit de Pressão de Vapor (calculado p/ IA)
    val currentFlowMlMin: Float = 0f  // Vazão instantânea em mL/min (YF-S401)
)