package com.example.irrigacaointeligente.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.irrigacaointeligente.data.local.dao.AiPredictionDao
import com.example.irrigacaointeligente.data.local.dao.IrrigationEventDao
import com.example.irrigacaointeligente.data.local.dao.TelemetryDao
import com.example.irrigacaointeligente.data.local.dao.PlantProfileDao

import com.example.irrigacaointeligente.data.local.entity.IrrigationEventEntity
import com.example.irrigacaointeligente.data.local.entity.PlantProfileEntity
import com.example.irrigacaointeligente.data.local.entity.TelemetryEntity
import com.example.irrigacaointeligente.data.local.entity.AiPredictionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val appContext = context.applicationContext
                val instance = Room.databaseBuilder(
                    appContext,
                    AppDatabase::class.java,
                    "smart_irrigation.db"
                )
                    .addCallback(SeedDatabaseCallback(appContext))
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class SeedDatabaseCallback(private val appContext: Context) : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            CoroutineScope(Dispatchers.IO).launch {
                val database = getInstance(appContext)
                database.plantProfileDao().insertAll(
                    listOf(
                        PlantProfileEntity(
                            name = "Hortaliças (Samambaia / Folhosas)",
                            plantType = "Hortaliça",
                            soilType = "Humoso",
                            minSoilMoisture = 60f,
                            maxSoilMoisture = 80f,
                            windowStartHour = 6,
                            windowEndHour = 9,
                            notes = "Manter solo úmido sem encharcar; evitar rega noturna.",
                            isActive = true
                        ),
                        PlantProfileEntity(
                            name = "Ixória (Ornamental)",
                            plantType = "Ornamental",
                            soilType = "Argiloso",
                            minSoilMoisture = 35f,
                            maxSoilMoisture = 55f,
                            windowStartHour = 6,
                            windowEndHour = 9,
                            notes = "Necessidade moderada; manter drenagem equilibrada.",
                            isActive = false
                        ),
                        PlantProfileEntity(
                            name = "Cactos e Suculentas",
                            plantType = "Suculenta",
                            soilType = "Arenoso",
                            minSoilMoisture = 15f,
                            maxSoilMoisture = 35f,
                            windowStartHour = 7,
                            windowEndHour = 10,
                            notes = "Aguardar secagem quase total do solo antes da próxima rega.",
                            isActive = false
                        )
                    )
                )
            }
        }
    }
}