package com.example.irrigacaointeligente

import android.app.Application
import com.example.irrigacaointeligente.data.local.AppDatabase
import com.example.irrigacaointeligente.data.local.IrrigationRepository
import com.example.irrigacaointeligente.service.IrrigationForegroundService
import com.example.irrigacaointeligente.service.MotorIrrigacao

class IrrigacaoApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: IrrigationRepository by lazy { IrrigationRepository(database) }
    val motor: MotorIrrigacao by lazy { MotorIrrigacao(database, repository) }

    override fun onCreate() {
        super.onCreate()
        IrrigationForegroundService.iniciar(this)
    }
}
