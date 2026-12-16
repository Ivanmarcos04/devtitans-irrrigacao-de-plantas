package com.example.irrigacaointeligente.domain

import com.example.irrigacaointeligente.data.local.entity.IrrigationEventEntity
import com.example.irrigacaointeligente.data.local.entity.TelemetryEntity
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

fun alerta(t: TelemetryEntity?, agora: Long, min: Float, max: Float, aberta: Boolean): String? =
    when {
        t == null -> "Aguardando leituras"
        t.timestamp > agora + SEGUNDO_MS -> "Relógio do sensor adiantado"
        agora - t.timestamp > MINUTO_MS -> "Sem leitura há mais de 1 minuto"
        t.soilMoisturePercent !in 0f..100f ||
            t.airHumidity !in 0f..100f ||
            t.airTemperature !in 0f..50f ||
            t.currentFlowMlMin < 0f -> "Leitura fora da faixa do sensor"
        !aberta && t.currentFlowMlMin > 0 -> "Vazão com válvula fechada"
        t.soilMoisturePercent < min -> "Solo abaixo da faixa ideal"
        t.soilMoisturePercent > max -> "Solo acima da faixa ideal"
        else -> null
    }

fun compararConsumo(eventos: List<IrrigationEventEntity>, agora: Long): String {
    val ontem =
        Instant.ofEpochMilli(agora)
            .atZone(ZoneId.systemDefault())
            .minusDays(1)
            .toInstant()
            .toEpochMilli()
    fun total(ate: Long): Float {
        val inicio = inicioDoDia(ate)
        return eventos
            .filter { it.requestedAt in inicio..ate && it.status != "RUNNING" }
            .sumOf { it.deliveredVolumeMl.toDouble() }
            .toFloat()
    }
    val anterior = total(ontem)
    if (anterior <= 0f) return "Sem consumo de referência ontem até este horário"
    val diferenca = anterior - total(agora)
    val titulo = if (diferenca >= 0) "Economia" else "Aumento"
    return "$titulo de ${abs(diferenca).fmt()} mL (${(abs(diferenca) * 100 / anterior).fmt()}%) em relação a ontem até este horário"
}
