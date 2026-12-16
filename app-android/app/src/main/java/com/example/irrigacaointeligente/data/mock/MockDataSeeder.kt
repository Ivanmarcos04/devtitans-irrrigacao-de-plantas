package com.example.irrigacaointeligente.data.mock

import androidx.room.withTransaction
import com.example.irrigacaointeligente.domain.permiteRega
import com.example.irrigacaointeligente.data.local.AppDatabase
import com.example.irrigacaointeligente.data.local.entity.AiPredictionEntity
import com.example.irrigacaointeligente.data.local.entity.IrrigationEventEntity
import com.example.irrigacaointeligente.data.local.entity.PlantProfileEntity
import com.example.irrigacaointeligente.data.local.entity.TelemetryEntity
import com.example.irrigacaointeligente.domain.DIA_MS
import com.example.irrigacaointeligente.domain.HORA_MS
import com.example.irrigacaointeligente.domain.MINUTO_MS
import com.example.irrigacaointeligente.domain.ModeloAmbiente
import com.example.irrigacaointeligente.domain.SEGUNDO_MS
import com.example.irrigacaointeligente.domain.calcularVpd
import com.example.irrigacaointeligente.domain.dataLocal
import com.example.irrigacaointeligente.domain.horaDoDia
import com.example.irrigacaointeligente.domain.inicioDoDia
import com.example.irrigacaointeligente.domain.metaPadraoMl
import com.example.irrigacaointeligente.domain.umidadeParaAdcBruto
import kotlin.math.max
import kotlin.random.Random

/**
 * Popula o banco Room da equipe com 7 dias de histórico mock (Issue #7)
 * usando estritamente as 4 entidades: PlantProfileEntity, TelemetryEntity, IrrigationEventEntity e AiPredictionEntity.
 */
object MockDataSeeder {

    suspend fun seedIfEmpty(db: AppDatabase) {
        db.withTransaction {
            if (db.telemetryDao().count() == 0) popular(db)
        }
    }

    private suspend fun popular(db: AppDatabase) {
        if (db.plantProfileDao().count() == 0) {
            db.plantProfileDao().insertAll(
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
                        isActive = true,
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
                        isActive = false,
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
                        isActive = false,
                    ),
                )
            )
        }

        val perfil = db.plantProfileDao().getActiveProfile() ?: return
        val rnd = Random(42)
        val agora = System.currentTimeMillis()
        val passo = 15 * MINUTO_MS
        var ts = (agora - 7 * DIA_MS) / passo * passo
        var solo = (perfil.minSoilMoisture + perfil.maxSoilMoisture) / 2f
        val metaMl = metaPadraoMl(perfil)

        val leituras = mutableListOf<TelemetryEntity>()
        val eventos = mutableListOf<IrrigationEventEntity>()

        while (ts <= agora) {
            val hora = horaDoDia(ts)
            solo -= ModeloAmbiente.perdaPorHora(hora, perfil) / 4f + rnd.nextFloat() * 0.05f
            val temp = ModeloAmbiente.temperatura(hora) + (rnd.nextFloat() - 0.5f) * 0.6f
            val ur = ModeloAmbiente.umidadeAr(temp) + (rnd.nextFloat() - 0.5f) * 2f
            val vpd = calcularVpd(temp, ur)

            solo = solo.coerceAtLeast(0f)
            if (solo <= perfil.minSoilMoisture && perfil.permiteRega(hora) && ts + MINUTO_MS <= agora) {
                val entregue = metaMl * (0.93f + rnd.nextFloat() * 0.12f)
                val duracaoS = ModeloAmbiente.duracaoSegundos(entregue)
                val fim = ts + duracaoS * SEGUNDO_MS
                eventos += IrrigationEventEntity(
                    profileId = perfil.id,
                    requestedAt = ts,
                    completedAt = fim,
                    triggerSource = "AI_AUTO",
                    targetVolumeMl = metaMl,
                    deliveredVolumeMl = entregue,
                    status = "COMPLETED",
                )
                solo = (solo + entregue * ModeloAmbiente.GANHO_UMIDADE_POR_ML).coerceAtMost(95f)
            }

            val soloMedido = (solo + (rnd.nextFloat() - 0.5f) * 0.5f).coerceIn(0f, 100f)
            leituras += TelemetryEntity(
                timestamp = ts,
                soilMoistureRaw = umidadeParaAdcBruto(soloMedido),
                soilMoisturePercent = soloMedido,
                airTemperature = temp,
                airHumidity = ur,
                vpd = vpd,
                currentFlowMlMin = 0f,
            )
            ts += passo
        }

        // Irrigação manual ontem às 17:15
        val inicioManual = inicioDoDia(agora, -1) + 17 * HORA_MS + 15 * MINUTO_MS
        if (inicioManual < agora) {
            val duracaoManual = ModeloAmbiente.duracaoSegundos(150f)
            eventos += IrrigationEventEntity(
                profileId = perfil.id,
                requestedAt = inicioManual,
                completedAt = inicioManual + duracaoManual * SEGUNDO_MS,
                triggerSource = "MANUAL",
                targetVolumeMl = 150f,
                deliveredVolumeMl = 148f,
                status = "COMPLETED",
            )
        }

        // Gera amostras de vazão (currentFlowMlMin) em TelemetryEntity durante a última irrigação
        val ultimoEvento = eventos.maxByOrNull { it.requestedAt }
        if (ultimoEvento != null && ultimoEvento.completedAt != null) {
            val duracaoS = ((ultimoEvento.completedAt - ultimoEvento.requestedAt) / SEGUNDO_MS).toInt().coerceIn(5, 90)
            val tempRef = ModeloAmbiente.temperatura(horaDoDia(ultimoEvento.requestedAt))
            val urRef = ModeloAmbiente.umidadeAr(tempRef)
            val vpdRef = calcularVpd(tempRef, urRef)
            for (s in 0..(duracaoS + 3)) {
                val vazao = when {
                    s == 0 -> 0f
                    s < 3 -> ModeloAmbiente.VAZAO_NOMINAL_ML_MIN * s / 3f
                    s > duracaoS -> max(0f, ModeloAmbiente.VAZAO_NOMINAL_ML_MIN * (duracaoS + 3 - s) / 3f)
                    else -> ModeloAmbiente.VAZAO_NOMINAL_ML_MIN + (rnd.nextFloat() - 0.5f) * 28f
                }
                leituras += TelemetryEntity(
                    timestamp = ultimoEvento.requestedAt + s * SEGUNDO_MS,
                    soilMoistureRaw = umidadeParaAdcBruto(perfil.minSoilMoisture + 5f),
                    soilMoisturePercent = perfil.minSoilMoisture + 5f,
                    airTemperature = tempRef,
                    airHumidity = urRef,
                    vpd = vpdRef,
                    currentFlowMlMin = vazao,
                )
            }
        }

        db.telemetryDao().insertAll(leituras.sortedBy { it.timestamp })
        db.irrigationEventDao().insertAll(eventos.sortedBy { it.requestedAt })

        // Previsões diárias da IA (AiPredictionEntity): 5 dias passados, hoje e 2 dias futuros
        val hoje = dataLocal(agora)
        val janela = ModeloAmbiente.janelaFormatada(perfil)
        val previsoes = (-5L..2L).map { d ->
            val dia = hoje.plusDays(d)
            val tsDia = if (d == 0L) agora else inicioDoDia(dia)
            val aplicadoDia = eventos.filter { dataLocal(it.requestedAt) == dia }
                .sumOf { it.deliveredVolumeMl.toDouble() }.toFloat()
            val perdaPrevista = if (d < 0 && aplicadoDia > 0f) {
                aplicadoDia * (0.95f + rnd.nextFloat() * 0.15f)
            } else {
                metaMl * (1.7f + rnd.nextFloat() * 0.6f)
            }
            val recomendado = if (d == 0L) metaMl else perdaPrevista * 0.98f
            AiPredictionEntity(
                timestamp = tsDia,
                profileId = perfil.id,
                predictedLossMl = perdaPrevista,
                recommendedVolumeMl = recomendado,
                recommendedWindow = janela,
                wasExecuted = d < 0,
            )
        }
        db.aiPredictionDao().insertAll(previsoes)
    }
}
