package com.example.irrigacaointeligente

import com.example.irrigacaointeligente.data.local.entity.*
import com.example.irrigacaointeligente.domain.*
import java.time.Instant
import java.time.LocalDate
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class IndicadoresTest {
    private val perfil =
        PlantProfileEntity(
            name = "Teste",
            plantType = "Hortaliça",
            soilType = "Humoso",
            minSoilMoisture = 60f,
            maxSoilMoisture = 80f,
            windowStartHour = 6,
            windowEndHour = 9,
        )

    @Test
    fun relogioERegaSeguemManausMesmoComAparelhoEmOutroFuso() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
            val meiaNoite = Instant.parse("2026-12-16T04:00:00Z").toEpochMilli()
            assertEquals("23:59", formatarHora(meiaNoite - 1))
            assertEquals(LocalDate.of(2026, 12, 15), dataLocal(meiaNoite - 1))
            assertEquals("00:00", formatarHora(meiaNoite))
            assertEquals(meiaNoite, inicioDoDia(meiaNoite + HORA_MS))
            assertFalse(perfil.permiteRega(horaDoDia(meiaNoite + 6 * HORA_MS - 1)))
            assertTrue(perfil.permiteRega(horaDoDia(meiaNoite + 6 * HORA_MS)))
            assertFalse(perfil.permiteRega(horaDoDia(meiaNoite + 9 * HORA_MS)))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun janelas() {
        assertTrue(perfil.permiteRega(6.0))
        assertFalse(perfil.permiteRega(9.0))
        assertFalse(perfil.permiteRega(2.0))
        val noite = perfil.copy(windowStartHour = 22, windowEndHour = 2)
        assertTrue(noite.permiteRega(23.5))
        assertTrue(noite.permiteRega(1.5))
        assertFalse(noite.permiteRega(2.0))
        assertFalse(noite.permiteRega(12.0))
    }

    @Test
    fun alertas() {
        val t =
            TelemetryEntity(
                timestamp = 0L,
                soilMoistureRaw = 1870,
                soilMoisturePercent = 70f,
                airTemperature = 25f,
                airHumidity = 60f,
            )
        assertNull(alerta(t, 0, 60f, 80f, false))
        assertNotNull(alerta(t, 61_000, 60f, 80f, false))
        assertNotNull(alerta(t.copy(airHumidity = 102f), 0, 60f, 80f, false))
        assertNotNull(alerta(t.copy(currentFlowMlMin = 330f), 0, 60f, 80f, false))
        assertNotNull(alerta(t.copy(soilMoisturePercent = 59f), 0, 60f, 80f, false))
    }

    @Test
    fun economiaNoMesmoHorario() {
        val hoje = inicioDoDia(java.time.LocalDate.of(2026, 2, 10))
        fun rega(t: Long, ml: Float) =
            IrrigationEventEntity(
                profileId = 1,
                requestedAt = t,
                deliveredVolumeMl = ml,
                targetVolumeMl = ml,
                triggerSource = "MANUAL",
                status = "COMPLETED",
            )
        val ontem = inicioDoDia(hoje, -1)
        val eventos = listOf(rega(ontem, 200f), rega(ontem + 15 * HORA_MS, 100f), rega(hoje, 150f))
        assertTrue(compararConsumo(eventos, hoje + 10 * HORA_MS).contains("25,0%"))
        assertTrue(compararConsumo(emptyList(), hoje).startsWith("Sem consumo"))
    }
}
