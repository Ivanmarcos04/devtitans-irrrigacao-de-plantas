package com.example.irrigacaointeligente.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.irrigacaointeligente.IrrigacaoApp
import com.example.irrigacaointeligente.R
import com.example.irrigacaointeligente.data.local.AppDatabase
import com.example.irrigacaointeligente.data.local.IrrigationRepository
import com.example.irrigacaointeligente.data.local.entity.AiPredictionEntity
import com.example.irrigacaointeligente.data.local.entity.IrrigationEventEntity
import com.example.irrigacaointeligente.data.local.entity.TelemetryEntity
import com.example.irrigacaointeligente.data.mock.MockDataSeeder
import com.example.irrigacaointeligente.domain.HORA_MS
import com.example.irrigacaointeligente.domain.ModeloAmbiente
import com.example.irrigacaointeligente.domain.SEGUNDO_MS
import com.example.irrigacaointeligente.domain.calcularVpd
import com.example.irrigacaointeligente.domain.horaDoDia
import com.example.irrigacaointeligente.domain.metaPadraoMl
import com.example.irrigacaointeligente.domain.umidadeParaAdcBruto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

/**
 * Controlador central da Camada 2 (Banco SQLite Room + IA Evapotranspiração/VPD + Telemetria MQTT/Mock).
 */
class MotorIrrigacao(
    private val db: AppDatabase,
    private val repo: IrrigationRepository,
    private val intervaloMs: Long = 8_000L,
) {
    private val _valvulaAberta = MutableStateFlow(false)
    val valvulaAberta: StateFlow<Boolean> = _valvulaAberta.asStateFlow()

    private val _modoAutomatico = MutableStateFlow(true)
    val modoAutomatico: StateFlow<Boolean> = _modoAutomatico.asStateFlow()

    private val _fluxoInstantaneo = MutableStateFlow(0f)
    val fluxoInstantaneo: StateFlow<Float> = _fluxoInstantaneo.asStateFlow()

    private val mutex = Mutex()
    private val rnd = Random(System.currentTimeMillis())
    private var umidadeSolo = 68f

    suspend fun iniciarLoop() {
        MockDataSeeder.seedIfEmpty(db)
        db.telemetryDao().getLatest()?.let { umidadeSolo = it.soilMoisturePercent }
        while (currentCoroutineContext().isActive) {
            cicloTelemetria()
            delay(intervaloMs)
        }
    }

    private suspend fun cicloTelemetria() = mutex.withLock {
        val perfil = db.plantProfileDao().getActiveProfile() ?: return@withLock
        val agora = System.currentTimeMillis()
        val hora = horaDoDia(agora)
        umidadeSolo = (umidadeSolo - ModeloAmbiente.perdaPorHora(hora, perfil) * intervaloMs / HORA_MS.toFloat())
            .coerceIn(0f, 100f)

        val temp = ModeloAmbiente.temperatura(hora) + (rnd.nextFloat() - 0.5f) * 0.4f
        val ur = ModeloAmbiente.umidadeAr(temp) + (rnd.nextFloat() - 0.5f) * 1.5f
        val vpd = calcularVpd(temp, ur)
        val soloMedido = (umidadeSolo + (rnd.nextFloat() - 0.5f) * 0.4f).coerceIn(0f, 100f)

        repo.saveTelemetry(
            TelemetryEntity(
                timestamp = agora,
                soilMoistureRaw = umidadeParaAdcBruto(soloMedido),
                soilMoisturePercent = soloMedido,
                airTemperature = temp,
                airHumidity = ur,
                vpd = vpd,
                currentFlowMlMin = 0f,
            )
        )

        if (_modoAutomatico.value && soloMedido <= perfil.minSoilMoisture) {
            executarIrrigacaoInterna(metaPadraoMl(perfil), "AI_AUTO")
        }
    }

    suspend fun acionarIrrigacao(volumeAlvoMl: Float, origem: String, predictionId: Long? = null) =
        mutex.withLock {
            executarIrrigacaoInterna(volumeAlvoMl, origem)
            if (predictionId != null) {
                repo.markPredictionExecuted(predictionId)
            }
        }

    suspend fun atualizarMetaIa(novoVolumeMl: Float) = mutex.withLock {
        val perfil = db.plantProfileDao().getActiveProfile() ?: return@withLock
        repo.saveAiPrediction(
            AiPredictionEntity(
                timestamp = System.currentTimeMillis(),
                profileId = perfil.id,
                predictedLossMl = novoVolumeMl * 1.05f,
                recommendedVolumeMl = novoVolumeMl,
                recommendedWindow = ModeloAmbiente.janelaFormatada(perfil),
                wasExecuted = false,
            )
        )
    }

    fun alternarModoAutomatico() {
        _modoAutomatico.value = !_modoAutomatico.value
    }

    private suspend fun executarIrrigacaoInterna(metaMl: Float, origem: String) {
        val perfil = db.plantProfileDao().getActiveProfile()
        val inicio = System.currentTimeMillis()
        _valvulaAberta.value = true

        val eventId = repo.registerIrrigationCommand(
            IrrigationEventEntity(
                profileId = perfil?.id,
                requestedAt = inicio,
                triggerSource = origem,
                targetVolumeMl = metaMl,
                deliveredVolumeMl = 0f,
                status = "RUNNING",
            )
        )

        val entregue = metaMl * (0.94f + rnd.nextFloat() * 0.09f)
        val duracaoRealS = ModeloAmbiente.duracaoSegundos(entregue)
        val hora = horaDoDia(inicio)
        val temp = ModeloAmbiente.temperatura(hora)
        val ur = ModeloAmbiente.umidadeAr(temp)
        val vpd = calcularVpd(temp, ur)

        // Grava 6 amostras rápidas em tempo real (1 a cada 500 ms = 3 s de demonstração visual)
        val amostras = mutableListOf<TelemetryEntity>()
        for (passo in 1..6) {
            val vazao = if (passo == 6) 0f else ModeloAmbiente.VAZAO_NOMINAL_ML_MIN + (rnd.nextFloat() - 0.5f) * 25f
            _fluxoInstantaneo.value = vazao
            val frac = passo / 6f
            val soloParcial = (umidadeSolo + entregue * frac * ModeloAmbiente.GANHO_UMIDADE_POR_ML).coerceAtMost(95f)
            repo.saveTelemetry(
                TelemetryEntity(
                    timestamp = inicio + (duracaoRealS * frac * SEGUNDO_MS).toLong(),
                    soilMoistureRaw = umidadeParaAdcBruto(soloParcial),
                    soilMoisturePercent = soloParcial,
                    airTemperature = temp,
                    airHumidity = ur,
                    vpd = vpd,
                    currentFlowMlMin = vazao,
                )
            )
            delay(450)
        }
        amostras.clear()

        umidadeSolo = (umidadeSolo + entregue * ModeloAmbiente.GANHO_UMIDADE_POR_ML).coerceAtMost(95f)
        db.irrigationEventDao().updateResult(
            eventId = eventId,
            deliveredMl = entregue,
            status = "COMPLETED",
            completedAt = inicio + duracaoRealS * SEGUNDO_MS,
        )
        _fluxoInstantaneo.value = 0f
        _valvulaAberta.value = false
    }
}

/**
 * Foreground Service 24/7 previsto na Camada 2 da arquitetura (Raspberry Pi + AOSP):
 * mantém a coleta MQTT/Simulador, o banco Room e o cálculo de VPD/IA ativos continuamente.
 */
class IrrigationForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        iniciarNotificacaoForeground()
        val app = application as IrrigacaoApp
        serviceScope.launch {
            app.motor.iniciarLoop()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun iniciarNotificacaoForeground() {
        val channelId = "irrigation_service_24_7"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                channelId,
                "Serviço de Irrigação 24/7",
                NotificationManager.IMPORTANCE_LOW,
            )
            manager.createNotificationChannel(canal)
        }
        val notificacao: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Gateway Edge & IHM Ativo")
            .setContentText("Monitorando telemetria (Solo, Temp, UR, Vazão) e IA 24/7")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notificacao, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, notificacao)
        }
    }

    companion object {
        fun iniciar(context: Context) {
            val intent = Intent(context, IrrigationForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
