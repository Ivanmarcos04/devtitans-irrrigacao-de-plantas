package com.example.irrigacaointeligente.domain

import com.example.irrigacaointeligente.data.local.entity.PlantProfileEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

val LocalePtBr: Locale = Locale("pt", "BR")
private val zona: ZoneId get() = ZoneId.systemDefault()
private val fmtHora = DateTimeFormatter.ofPattern("HH:mm")

const val SEGUNDO_MS = 1_000L
const val MINUTO_MS = 60_000L
const val HORA_MS = 60 * MINUTO_MS
const val DIA_MS = 24 * HORA_MS

fun horaDoDia(ts: Long): Double {
    val z = Instant.ofEpochMilli(ts).atZone(zona)
    return z.hour + z.minute / 60.0 + z.second / 3600.0
}

fun dataLocal(ts: Long): LocalDate = Instant.ofEpochMilli(ts).atZone(zona).toLocalDate()

fun inicioDoDia(data: LocalDate): Long = data.atStartOfDay(zona).toInstant().toEpochMilli()

fun inicioDoDia(ts: Long, deslocamentoDias: Long = 0): Long =
    inicioDoDia(dataLocal(ts).plusDays(deslocamentoDias))

fun formatarHora(ts: Long): String = Instant.ofEpochMilli(ts).atZone(zona).format(fmtHora)

fun nomeDiaCurto(data: LocalDate): String {
    val dia = when (data.dayOfWeek!!) {
        DayOfWeek.MONDAY -> "Seg"
        DayOfWeek.TUESDAY -> "Ter"
        DayOfWeek.WEDNESDAY -> "Qua"
        DayOfWeek.THURSDAY -> "Qui"
        DayOfWeek.FRIDAY -> "Sex"
        DayOfWeek.SATURDAY -> "Sáb"
        DayOfWeek.SUNDAY -> "Dom"
    }
    return "$dia %02d".format(data.dayOfMonth)
}

fun Float.fmt(casas: Int = 1): String = String.format(LocalePtBr, "%.${casas}f", this)

/** Déficit de pressão de vapor (kPa) derivado de temperatura (°C) e umidade relativa do ar (%). */
fun calcularVpd(temperatura: Float, umidadeAr: Float): Float {
    val es = 0.6108 * exp(17.27 * temperatura / (temperatura + 237.3))
    return (es * (1 - umidadeAr / 100.0)).toFloat().coerceAtLeast(0f)
}

fun classificarVpd(vpd: Float): String = when {
    vpd < 0.4f -> "Baixo"
    vpd > 1.2f -> "Alto – transpiração intensa"
    else -> "Ideal"
}

/** Converte % de umidade do solo para valor ADC bruto do YL-38 (calibração igual ao DHT11_YL38_VAZAO.ino: seco=3200, molhado=1300). */
fun umidadeParaAdcBruto(percentual: Float): Int {
    val p = percentual.coerceIn(0f, 100f)
    return (3200f - (p / 100f) * (3200f - 1300f)).roundToInt()
}

fun emojiPerfil(perfil: PlantProfileEntity?): String {
    val tipo = (perfil?.plantType ?: "") + " " + (perfil?.name ?: "")
    return when {
        tipo.contains("Suculenta", ignoreCase = true) || tipo.contains("Cacto", ignoreCase = true) -> "🌵"
        tipo.contains("Ornamental", ignoreCase = true) || tipo.contains("Ixória", ignoreCase = true) -> "🌺"
        else -> "🌿"
    }
}

/** Meta padrão (mL) derivada da faixa de umidade do perfil (para elevar da mínima até a máxima). */
fun metaPadraoMl(perfil: PlantProfileEntity?): Float {
    if (perfil == null) return 180f
    val faixa = (perfil.maxSoilMoisture - perfil.minSoilMoisture).coerceAtLeast(10f)
    return (faixa / ModeloAmbiente.GANHO_UMIDADE_POR_ML).roundToInt().toFloat()
}

/**
 * Modelo físico simplificado para gerar o mockup de teste (Issue #7) e projeções da IA (.tflite + VPD)
 * enquanto o hardware real ESP32 + MQTT ainda não está integrado.
 */
object ModeloAmbiente {
    const val GANHO_UMIDADE_POR_ML = 0.11f
    /** Vazão nominal do sensor YF-S401 em mL/min (~350 mL/min). */
    const val VAZAO_NOMINAL_ML_MIN = 350f

    private fun sol(hora: Double) = max(0.0, sin(PI * (hora - 6) / 12)).toFloat()

    fun temperatura(hora: Double): Float = (24.0 + 5.5 * sin(PI * (hora - 9) / 12)).toFloat()

    fun umidadeAr(temperatura: Float): Float = (82f - 3.2f * (temperatura - 21f)).coerceIn(38f, 96f)

    /** Fator relativo de perda hídrica conforme o perfil da planta. */
    private fun fatorPlanta(perfil: PlantProfileEntity): Float = when {
        perfil.minSoilMoisture < 25f -> 0.4f
        perfil.minSoilMoisture < 45f -> 0.75f
        else -> 1.0f
    }

    fun perdaPorHora(hora: Double, perfil: PlantProfileEntity): Float =
        (0.8f + 2.1f * sol(hora)) * fatorPlanta(perfil)

    fun duracaoSegundos(volumeMl: Float): Int =
        ((volumeMl / VAZAO_NOMINAL_ML_MIN) * 60f).roundToInt().coerceAtLeast(4)

    fun janelaFormatada(perfil: PlantProfileEntity): String =
        "%02d:00 - %02d:00".format(perfil.windowStartHour, perfil.windowEndHour)

    /** Projeção de umidade do solo para as próximas horas com base no perfil ativo. */
    fun preverUmidade(
        inicio: Long,
        umidadeAtual: Float,
        perfil: PlantProfileEntity,
        horas: Int = 12,
        passoMin: Int = 30,
    ): List<Pair<Long, Float>> {
        val passoMs = passoMin * MINUTO_MS
        var u = umidadeAtual
        val meta = metaPadraoMl(perfil)
        val pontos = mutableListOf(inicio to u)
        for (i in 1..(horas * 60 / passoMin)) {
            val t = inicio + i * passoMs
            u -= perdaPorHora(horaDoDia(t), perfil) * passoMin / 60f
            if (u <= perfil.minSoilMoisture) {
                u = (u + meta * GANHO_UMIDADE_POR_ML).coerceAtMost(perfil.maxSoilMoisture)
            }
            pontos += t to u
        }
        return pontos
    }
}
