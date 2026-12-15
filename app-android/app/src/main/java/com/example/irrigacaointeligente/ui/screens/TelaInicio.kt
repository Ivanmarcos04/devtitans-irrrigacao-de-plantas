package com.example.irrigacaointeligente.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.irrigacaointeligente.domain.HORA_MS
import com.example.irrigacaointeligente.domain.MINUTO_MS
import com.example.irrigacaointeligente.domain.ModeloAmbiente
import com.example.irrigacaointeligente.domain.calcularVpd
import com.example.irrigacaointeligente.domain.fmt
import com.example.irrigacaointeligente.domain.formatarHora
import com.example.irrigacaointeligente.domain.metaPadraoMl
import com.example.irrigacaointeligente.ui.IhmViewModel
import com.example.irrigacaointeligente.ui.components.BarraFaixa
import com.example.irrigacaointeligente.ui.components.BotaoIhm
import com.example.irrigacaointeligente.ui.components.Cartao
import com.example.irrigacaointeligente.ui.components.Faixa
import com.example.irrigacaointeligente.ui.components.GraficoLinha
import com.example.irrigacaointeligente.ui.components.Legenda
import com.example.irrigacaointeligente.ui.components.LinhaChaveValor
import com.example.irrigacaointeligente.ui.components.Serie
import com.example.irrigacaointeligente.ui.components.TextoSub
import com.example.irrigacaointeligente.ui.components.ValorGrande
import com.example.irrigacaointeligente.ui.theme.Cores

/**
 * Tela 1 – Início (Dashboard): exibe nos 4 KPIs do topo exatamente os 4 sensores do ESP32
 * (Umidade do Solo, Temperatura, Umidade do Ar e Vazão), o gráfico de Umidade do Solo 24 h e a Previsão/Controle da IA.
 */
@Composable
fun TelaInicio(vm: IhmViewModel) {
    val agora by vm.agora.collectAsStateWithLifecycle()
    val ultima by vm.latestTelemetry.collectAsStateWithLifecycle()
    val perfil by vm.activeProfile.collectAsStateWithLifecycle()
    val leituras by vm.telemetria24h.collectAsStateWithLifecycle()
    val irrigacoes by vm.irrigacoes7d.collectAsStateWithLifecycle()
    val pred by vm.latestPrediction.collectAsStateWithLifecycle()
    val aguaHoje by vm.aguaHojeMl.collectAsStateWithLifecycle()
    val automatico by vm.modoAutomatico.collectAsStateWithLifecycle()
    val fluxoVivo by vm.fluxoInstantaneo.collectAsStateWithLifecycle()

    val ref = agora / MINUTO_MS * MINUTO_MS
    val pMin = perfil?.minSoilMoisture ?: 60f
    val pMax = perfil?.maxSoilMoisture ?: 80f

    val serieSolo = remember(leituras, ref) {
        leituras.map { Offset((it.instante - ref) / HORA_MS.toFloat(), it.soilMoisturePercent) }
    }
    val marcadores = remember(irrigacoes, ref) {
        irrigacoes.map { (it.requestedAt - ref) / HORA_MS.toFloat() }
    }

    val vpd = ultima?.let { it.vpd ?: calcularVpd(it.airTemperature, it.airHumidity) }
    val vazaoAtual = if (fluxoVivo > 0f) fluxoVivo else (ultima?.currentFlowMlMin ?: 0f)

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Os 4 sensores puros da Camada 1 (ESP32): Solo, Temperatura, Umidade do Ar (UR) e Vazão
        Row(Modifier.fillMaxWidth().height(118.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val mod = Modifier.weight(1f).fillMaxHeight()
            Cartao("Umidade do solo", mod) {
                ValorGrande(ultima?.soilMoisturePercent?.fmt() ?: "--", "%")
                BarraFaixa(ultima?.soilMoisturePercent ?: 0f, pMin, pMax)
                TextoSub("Ideal ${pMin.toInt()}–${pMax.toInt()}% · ADC ${ultima?.soilMoistureRaw ?: "--"}")
            }
            Cartao("Temperatura", mod) {
                ValorGrande(ultima?.airTemperature?.fmt() ?: "--", "°C")
                TextoSub("Sensor DHT11")
            }
            Cartao("Umidade do ar (UR)", mod) {
                ValorGrande(ultima?.airHumidity?.toInt()?.toString() ?: "--", "%")
                TextoSub("VPD ${vpd?.fmt(2) ?: "--"} kPa")
            }
            Cartao("Vazão", mod) {
                ValorGrande(vazaoAtual.toInt().toString(), "mL/min")
                TextoSub("Hoje: ${aguaHoje.toInt()} mL (YF-S401)")
            }
        }

        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Cartao(
                "Umidade do solo · últimas 24 h",
                Modifier.weight(3f).fillMaxHeight(),
                extra = {
                    Legenda(
                        listOf(
                            "Umidade (%)" to Cores.Azul,
                            "Faixa ideal" to Cores.Verde,
                            "Irrigação" to Cores.Azul.copy(alpha = .5f),
                        )
                    )
                },
            ) {
                GraficoLinha(
                    series = listOf(Serie(serieSolo, Cores.Azul, preenchimento = Cores.Azul.copy(alpha = .25f))),
                    xMin = -24f,
                    xMax = 0f,
                    yEsq = 0f..100f,
                    rotuloX = { formatarHora(ref + (it * HORA_MS).toLong()) },
                    rotuloYEsq = { "${it.toInt()}%" },
                    faixas = listOf(Faixa(pMin, pMax, Cores.Verde.copy(alpha = .10f))),
                    marcadoresX = marcadores,
                    divisoesX = 8,
                )
            }

            Cartao("Previsão IA & Controle", Modifier.weight(1f).fillMaxHeight()) {
                val metaRecomendada = pred?.recommendedVolumeMl ?: metaPadraoMl(perfil)
                val janela = pred?.recommendedWindow ?: perfil?.let { ModeloAmbiente.janelaFormatada(it) } ?: "--"
                ValorGrande(metaRecomendada.toInt().toString(), "mL")
                TextoSub("Janela IA: $janela")
                Spacer(Modifier.weight(1f))
                LinhaChaveValor("Perda prevista", "${pred?.predictedLossMl?.toInt() ?: "--"} mL")
                LinhaChaveValor("Modo", if (automatico) "Automático (IA)" else "Pausado")
                val ult = irrigacoes.firstOrNull()
                LinhaChaveValor(
                    "Última rega",
                    ult?.let { "${formatarHora(it.requestedAt)} · ${it.deliveredVolumeMl.toInt()} mL" } ?: "--",
                )
                Spacer(Modifier.weight(1f))
                BotaoIhm("💧 Irrigar agora", vm::irrigarManual)
                Spacer(Modifier.height(8.dp))
                BotaoIhm(
                    if (automatico) "⏸ Pausar automático" else "▶ Retomar automático",
                    vm::alternarModoAutomatico,
                    primario = false,
                )
            }
        }
    }
}
