package com.example.irrigacaointeligente.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.irrigacaointeligente.data.local.dao.AiPredictionDao
import com.example.irrigacaointeligente.data.local.dao.IrrigationEventDao
import com.example.irrigacaointeligente.data.local.dao.TelemetryDao
import com.example.irrigacaointeligente.data.local.dao.PlantProfileDao

import com.example.irrigacaointeligente.data.local.entity.IrrigationEventEntity
import com.example.irrigacaointeligente.data.local.entity.PlantProfileEntity
import com.example.irrigacaointeligente.data.local.entity.TelemetryEntity
import com.example.irrigacaointeligente.data.local.entity.AiPredictionEntity

@Database(
    entities = [
        PlantProfileEntity::class,
        TelemetryEntity::class,
        IrrigationEventEntity::class,
        AiPredictionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun plantProfileDao(): PlantProfileDao
    abstract fun telemetryDao(): TelemetryDao
    abstract fun irrigationEventDao(): IrrigationEventDao
    abstract fun aiPredictionDao(): AiPredictionDao

    // IrrigacaoApp mantém uma única instância lazy por processo.
    companion object {
        fun criar(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext, AppDatabase::class.java, "smart_irrigation.db"
        ).build()
    }
}
