package com.example.irrigacaointeligente.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.irrigacaointeligente.IrrigacaoApp
import com.example.irrigacaointeligente.data.local.IrrigationRepository
import com.example.irrigacaointeligente.data.local.entity.AiPredictionEntity
import com.example.irrigacaointeligente.data.local.entity.IrrigationEventEntity
import com.example.irrigacaointeligente.data.local.entity.PlantProfileEntity
import com.example.irrigacaointeligente.data.local.entity.TelemetryEntity
import com.example.irrigacaointeligente.domain.DIA_MS
import com.example.irrigacaointeligente.domain.HORA_MS
import com.example.irrigacaointeligente.domain.MINUTO_MS
import com.example.irrigacaointeligente.domain.SEGUNDO_MS
import com.example.irrigacaointeligente.domain.calcularVpd
import com.example.irrigacaointeligente.domain.inicioDoDia
import com.example.irrigacaointeligente.service.MotorIrrigacao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Ponto agregado de telemetria (apenas os 4 sensores + VPD). */
data class PontoTelemetria(
    val instante: Long,
    val soilMoisturePercent: Float,
    val airTemperature: Float,
    val airHumidity: Float,
    val vpd: Float,
    val currentFlowMlMin: Float,
)

private fun List<TelemetryEntity>.agregarPorJanela(janelaMs: Long): List<PontoTelemetria> =
    groupBy { it.timestamp / janelaMs * janelaMs }
        .entries
        .sortedBy { it.key }
        .map { (instante, itens) ->
            val solo = itens.map { it.soilMoisturePercent }.average().toFloat()
            val temp = itens.map { it.airTemperature }.average().toFloat()
            val ur = itens.map { it.airHumidity }.average().toFloat()
            val vpd = itens.map { it.vpd ?: calcularVpd(it.airTemperature, it.airHumidity) }.average().toFloat()
            val vazao = itens.maxOf { it.currentFlowMlMin }
            PontoTelemetria(instante, solo, temp, ur, vpd, vazao)
        }

@OptIn(ExperimentalCoroutinesApi::class)
class IhmViewModel(
    private val repo: IrrigationRepository,
    private val motor: MotorIrrigacao,
) : ViewModel() {

    private fun <T> Flow<T>.estado(inicial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), inicial)

    val agora: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000)
        }
    }.estado(System.currentTimeMillis())

    private val minuto = agora.map { it / MINUTO_MS * MINUTO_MS }.distinctUntilChanged()

    val activeProfile: StateFlow<PlantProfileEntity?> = repo.activeProfile.estado(null)
    val allProfiles: StateFlow<List<PlantProfileEntity>> = repo.allProfiles.estado(emptyList())
    val latestTelemetry: StateFlow<TelemetryEntity?> = repo.latestTelemetry.estado(null)


    /** Últimas 24 h agregadas a cada 5 min. */
    val telemetria24h: StateFlow<List<PontoTelemetria>> = minuto.flatMapLatest { ref ->
        repo.getTelemetryHistory(ref - DIA_MS).map { it.agregarPorJanela(5 * MINUTO_MS) }
    }.estado(emptyList())

    /** Últimos 7 dias agregados por hora. */
    val telemetria7d: StateFlow<List<PontoTelemetria>> = minuto.flatMapLatest { ref ->
        repo.getTelemetryHistory(ref - 7 * DIA_MS).map { it.agregarPorJanela(HORA_MS) }
    }.estado(emptyList())

    /** Eventos de irrigação dos últimos 7 dias (IrrigationEventEntity). */
    val irrigacoes7d: StateFlow<List<IrrigationEventEntity>> = minuto.flatMapLatest { ref ->
        repo.getIrrigationsSince(inicioDoDia(ref, -6))
    }.estado(emptyList())

    /** Curva de vazão (currentFlowMlMin de TelemetryEntity) durante o último evento de irrigação. */
    val amostrasVazaoUltima: StateFlow<List<TelemetryEntity>> = irrigacoes7d.flatMapLatest { lista ->
        val ult = lista.firstOrNull()
        if (ult == null) {
            flowOf(emptyList())
        } else {
            val fim = (ult.completedAt ?: (ult.requestedAt + 60 * SEGUNDO_MS)) + 5 * SEGUNDO_MS
            repo.getTelemetryBetween(ult.requestedAt - 2 * SEGUNDO_MS, fim)
        }
    }.estado(emptyList())

    /** Histórico de previsões da IA (AiPredictionEntity). */
    val previsoes7d: StateFlow<List<AiPredictionEntity>> = minuto.flatMapLatest { ref ->
        repo.getPredictionsSince(inicioDoDia(ref, -6))
    }.estado(emptyList())

    /** Consumo de água hoje (mL) via query original do IrrigationRepository. */
    val aguaHojeMl: StateFlow<Float> = minuto.flatMapLatest { ref ->
        repo.getWaterConsumptionSince(inicioDoDia(ref))
    }.estado(0f)

    val latestPrediction = combine(previsoes7d, activeProfile, agora) { lista, perfil, agora ->
        lista.filter { it.profileId == perfil?.id && it.timestamp in inicioDoDia(agora)..agora }
            .maxWithOrNull(compareBy<AiPredictionEntity> { it.timestamp }.thenBy { it.id })
    }.estado(null)

    val rega = motor.rega
    fun parar() = motor.parar()
    val modoAutomatico: StateFlow<Boolean> = motor.modoAutomatico
    val fluxoInstantaneo: StateFlow<Float> = motor.fluxoInstantaneo

    fun irrigarManual() = iniciar(false)

    fun executarRecomendacaoIa() = iniciar(true)

    private fun iniciar(recomendacao: Boolean) {
        val id = activeProfile.value?.id ?: return
        viewModelScope.launch { motor.acionarIrrigacao(id, recomendacao) }
    }

    fun ajustarMetaIa(novoVolumeMl: Float) {
        val id = activeProfile.value?.id ?: return
        viewModelScope.launch { motor.atualizarMetaIa(id, novoVolumeMl) }
    }

    fun alternarModoAutomatico() = motor.alternarModoAutomatico()

    fun selecionarPerfilAtivo(profileId: Long) {
        if (rega.value != null) return
        viewModelScope.launch { repo.selectActiveProfile(profileId) }
    }

    fun salvarPerfil(perfil: PlantProfileEntity) {
        viewModelScope.launch { repo.saveProfile(perfil) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as IrrigacaoApp
                IhmViewModel(app.repository, app.motor)
            }
        }
    }
}
