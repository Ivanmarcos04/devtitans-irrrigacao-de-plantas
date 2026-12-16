package com.example.irrigacaointeligente.service

import androidx.room.withTransaction
import com.example.irrigacaointeligente.data.local.AppDatabase
import com.example.irrigacaointeligente.data.local.IrrigationRepository
import com.example.irrigacaointeligente.data.local.entity.*
import com.example.irrigacaointeligente.data.mock.MockDataSeeder
import com.example.irrigacaointeligente.domain.*
import kotlin.random.Random
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex

data class Rega(val meta: Float, val entregue: Float = 0f)

class MotorIrrigacao(
    private val db: AppDatabase,
    private val repo: IrrigationRepository,
    private val intervaloMs: Long = 8_000L,
    private val relogio: () -> Long = System::currentTimeMillis,
) {
    private val automatico = MutableStateFlow(true)
    val modoAutomatico = automatico.asStateFlow()
    private val andamento = MutableStateFlow<Rega?>(null)
    val rega = andamento.asStateFlow()
    private val vazao = MutableStateFlow(0f)
    val fluxoInstantaneo = vazao.asStateFlow()
    private val mutex = Mutex()
    @Volatile private var parada: CompletableDeferred<Unit>? = null
    private var solo = 68f

    suspend fun iniciarLoop() {
        mutex.lock()
        try {
            db.irrigationEventDao().interruptPending(relogio())
            MockDataSeeder.seedIfEmpty(db)
            db.telemetryDao().getLatest()?.let { solo = it.soilMoisturePercent }
        } finally {
            mutex.unlock()
        }
        while (currentCoroutineContext().isActive) {
            cicloTelemetria()
            delay(intervaloMs)
        }
    }

    private suspend fun registrarLeitura() {
        val agora = relogio()
        val temp = ModeloAmbiente.temperatura(horaDoDia(agora)) + Random.nextFloat() * .4f - .2f
        val ur = ModeloAmbiente.umidadeAr(temp)
        repo.saveTelemetry(
            TelemetryEntity(
                timestamp = agora,
                soilMoistureRaw = umidadeParaAdcBruto(solo),
                soilMoisturePercent = solo,
                airTemperature = temp,
                airHumidity = ur,
                vpd = calcularVpd(temp, ur),
                currentFlowMlMin = vazao.value,
            )
        )
    }

    internal suspend fun cicloTelemetria() {
        if (!mutex.tryLock()) return
        try {
            val perfil = db.plantProfileDao().getActiveProfile() ?: return
            val hora = horaDoDia(relogio())
            solo =
                (solo - ModeloAmbiente.perdaPorHora(hora, perfil) * intervaloMs / HORA_MS.toFloat())
                    .coerceIn(0f, 100f)
            registrarLeitura()
            if (automatico.value && solo <= perfil.minSoilMoisture && perfil.permiteRega(hora)) {
                executar(perfil, "AI_AUTO")
            }
        } finally {
            mutex.unlock()
        }
    }

    // Nunca enfileirar toques para executar depois de uma parada.
    suspend fun acionarIrrigacao(profileId: Long, recomendacao: Boolean = false) {
        if (!mutex.tryLock()) return
        try {
            val perfil = db.plantProfileDao().getActiveProfile() ?: return
            if (perfil.id != profileId) return
            executar(perfil, if (recomendacao) "RECOMMENDED" else "MANUAL")
        } finally {
            mutex.unlock()
        }
    }

    suspend fun atualizarMetaIa(profileId: Long, volume: Float) {
        require(volume in 20f..2000f)
        val perfil = db.plantProfileDao().getActiveProfile() ?: return
        if (perfil.id != profileId) return
        repo.saveAiPrediction(
            AiPredictionEntity(
                timestamp = relogio(),
                profileId = perfil.id,
                predictedLossMl = volume * 1.05f,
                recommendedVolumeMl = volume,
                recommendedWindow = ModeloAmbiente.janelaFormatada(perfil),
            )
        )
    }

    fun alternarModoAutomatico() {
        automatico.value = !automatico.value
    }

    fun parar() {
        automatico.value = false
        parada?.complete(Unit)
    }

    private suspend fun executar(perfil: PlantProfileEntity, origem: String) {
        val inicio = relogio()
        val pred = db.aiPredictionDao().current(perfil.id, inicioDoDia(inicio), inicio)
        if (origem == "RECOMMENDED" && pred?.wasExecuted == true) return
        if (origem == "AI_AUTO" && (!automatico.value || !perfil.permiteRega(horaDoDia(relogio()))))
            return
        val meta = pred?.recommendedVolumeMl ?: metaPadraoMl(perfil)
        if (meta !in 20f..2000f) return
        val sinal = CompletableDeferred<Unit>()
        parada = sinal
        andamento.value = Rega(meta)
        var id: Long? = null
        var entregue = 0f
        var status = "INTERRUPTED"
        try {
            id =
                withContext(NonCancellable) {
                    repo.registerIrrigationCommand(
                        IrrigationEventEntity(
                            profileId = perfil.id,
                            requestedAt = inicio,
                            triggerSource = origem,
                            targetVolumeMl = meta,
                            status = "RUNNING",
                        )
                    )
                }
            // Demonstração acelerada. O banco registra somente instantes já decorridos.
            val volume = meta * (.94f + Random.nextFloat() * .06f)
            val inicial = solo
            vazao.value = ModeloAmbiente.VAZAO_NOMINAL_ML_MIN
            for (i in 1..12) {
                if (withTimeoutOrNull(250L) { sinal.await() } != null) {
                    status = "STOPPED"
                    return
                }
                entregue = volume * i / 12
                solo = (inicial + entregue * ModeloAmbiente.GANHO_UMIDADE_POR_ML).coerceAtMost(100f)
                andamento.value = Rega(meta, entregue)
                if (i < 12) registrarLeitura()
            }
            status = "COMPLETED"
        } finally {
            vazao.value = 0f
            parada = null
            andamento.value = null
            withContext(NonCancellable) {
                val evento = id ?: return@withContext
                db.withTransaction {
                    db.irrigationEventDao().updateResult(evento, entregue, status, relogio())
                    if (status == "COMPLETED" && origem != "MANUAL") {
                        if (pred != null) repo.markPredictionExecuted(pred.id)
                        else
                            repo.saveAiPrediction(
                                AiPredictionEntity(
                                    timestamp = inicio,
                                    profileId = perfil.id,
                                    predictedLossMl = meta,
                                    recommendedVolumeMl = meta,
                                    recommendedWindow = ModeloAmbiente.janelaFormatada(perfil),
                                    wasExecuted = true,
                                )
                            )
                    }
                    registrarLeitura()
                }
            }
        }
    }
}
