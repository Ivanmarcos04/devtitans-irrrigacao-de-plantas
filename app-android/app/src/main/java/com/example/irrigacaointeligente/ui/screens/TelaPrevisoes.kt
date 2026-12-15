package com.example.irrigacaointeligente.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.irrigacaointeligente.domain.HORA_MS
import com.example.irrigacaointeligente.domain.MINUTO_MS
import com.example.irrigacaointeligente.domain.ModeloAmbiente
import com.example.irrigacaointeligente.domain.calcularVpd
import com.example.irrigacaointeligente.domain.dataLocal
import com.example.irrigacaointeligente.domain.fmt
import com.example.irrigacaointeligente.domain.formatarHora
import com.example.irrigacaointeligente.domain.metaPadraoMl
import com.example.irrigacaointeligente.domain.nomeDiaCurto
import com.example.irrigacaointeligente.ui.IhmViewModel
import com.example.irrigacaointeligente.ui.components.BotaoIhm
import com.example.irrigacaointeligente.ui.components.Cartao
import com.example.irrigacaointeligente.ui.components.Faixa
import com.example.irrigacaointeligente.ui.components.GraficoBarras
import com.example.irrigacaointeligente.ui.components.GraficoLinha
import com.example.irrigacaointeligente.ui.components.Legenda
import com.example.irrigacaointeligente.ui.components.LinhaChaveValor
import com.example.irrigacaointeligente.ui.components.Serie
import com.example.irrigacaointeligente.ui.components.SerieBarras
import com.example.irrigacaointeligente.ui.components.TextoSub
import com.example.irrigacaointeligente.ui.components.ValorGrande
import com.example.irrigacaointeligente.ui.theme.Cores

/**
 * Tela 4 – Previsões da IA: exibe estritamente os campos de AiPredictionEntity
 * (predictedLossMl, recommendedVolumeMl, recommendedWindow, wasExecuted) + VPD e projeção de umidade.
 */
@Composable
fun TelaPrevisoes(vm: IhmViewModel) {
    val agora by vm.agora.collectAsStateWithLifecycle()
    val previsoes by vm.previsoes7d.collectAsStateWithLifecycle()
    val latestPred by vm.latestPrediction.collectAsStateWithLifecycle()
    val irrigacoes by vm.irrigacoes7d.collectAsStateWithLifecycle()
    val leituras by vm.telemetria24h.collectAsStateWithLifecycle()
    val ultima by vm.latestTelemetry.collectAsStateWithLifecycle()
    val perfil by vm.activeProfile.collectAsStateWithLifecycle()

    var editandoMeta by remember { mutableStateOf(false) }

    val ref = agora / MINUTO_MS * MINUTO_MS
    val hoje = dataLocal(agora)
    val dias = (-5L..2L).map { hoje.plusDays(it) }

    val prevPorDia = remember(previsoes) {
        previsoes.groupBy { dataLocal(it.timestamp) }.mapValues { (_, v) -> v.maxByOrNull { it.timestamp } }
    }
    val aplicadoPorDia = remember(irrigacoes) {
        irrigacoes.groupBy { dataLocal(it.requestedAt) }
            .mapValues { (_, v) -> v.sumOf { it.deliveredVolumeMl.toDouble() }.toFloat() }
    }

    val perdaPrevista = dias.map { prevPorDia[it]?.predictedLossMl }
    val aplicado = dias.map { d -> if (d.isAfter(hoje)) null else (aplicadoPorDia[d] ?: 0f) }

    val medida = remember(leituras, ref) {
        leituras.filter { it.instante >= ref - 12 * HORA_MS }
            .map { Offset((it.instante - ref) / HORA_MS.toFloat(), it.soilMoisturePercent) }
    }
    val prevista = remember(ultima?.soilMoisturePercent, perfil, ref) {
        val p = perfil
        val u = ultima?.soilMoisturePercent
        if (p == null || u == null) emptyList()
        else ModeloAmbiente.preverUmidade(ref, u, p, horas = 12)
            .map { (t, v) -> Offset((t - ref) / HORA_MS.toFloat(), v) }
    }

    val metaExibida = latestPred?.recommendedVolumeMl ?: metaPadraoMl(perfil)
    val vpdAtual = ultima?.let { it.vpd ?: calcularVpd(it.airTemperature, it.airHumidity) }

    if (editandoMeta) {
        DialogAjustarMeta(
            atualMl = metaExibida.toInt(),
            aoConfirmar = { novo ->
                vm.ajustarMetaIa(novo.toFloat())
                editandoMeta = false
            },
            aoCancelar = { editandoMeta = false },
        )
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(2f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Cartao(
                "Perda hídrica prevista (IA) × água aplicada",
                Modifier.fillMaxWidth().weight(1f),
                extra = {
                    Legenda(
                        listOf(
                            "Perda prevista (mL)" to Cores.Roxo,
                            "Aplicado (mL)" to Cores.Azul,
                            "previsão" to Cores.Roxo.copy(alpha = .35f),
                        )
                    )
                },
            ) {
                GraficoBarras(
                    rotulos = dias.mapIndexed { i, d ->
                        when (i) {
                            6 -> "Amanhã"
                            7 -> "Depois"
                            else -> nomeDiaCurto(d)
                        }
                    },
                    series = listOf(SerieBarras(perdaPrevista, Cores.Roxo), SerieBarras(aplicado, Cores.Azul)),
                    yMax = arredondarEscala(((perdaPrevista + aplicado).filterNotNull().maxOrNull() ?: 0f)),
                    previsaoDesde = 6,
                )
            }
            Cartao(
                "Umidade do solo prevista · próximas 12 h",
                Modifier.fillMaxWidth().weight(1f),
                extra = { Legenda(listOf("Medida" to Cores.Azul, "Prevista" to Cores.Roxo)) },
            ) {
                GraficoLinha(
                    series = listOf(Serie(medida, Cores.Azul), Serie(prevista, Cores.Roxo, tracejada = true)),
                    xMin = -12f,
                    xMax = 12f,
                    yEsq = 0f..100f,
                    rotuloX = { formatarHora(ref + (it * HORA_MS).toLong()) },
                    rotuloYEsq = { "${it.toInt()}%" },
                    faixas = perfil?.let {
                        listOf(Faixa(it.minSoilMoisture, it.maxSoilMoisture, Cores.Verde.copy(alpha = .10f)))
                    } ?: emptyList(),
                    previsaoDesdeX = 0f,
                    divisoesX = 6,
                )
            }
        }
        Cartao("Recomendação da IA (.tflite + VPD)", Modifier.weight(1f).fillMaxHeight()) {
            ValorGrande(metaExibida.toInt().toString(), "mL")
            TextoSub("Janela recomendada: ${latestPred?.recommendedWindow ?: "--"}")
            Spacer(Modifier.weight(1f))
            LinhaChaveValor("Perda prevista", "${latestPred?.predictedLossMl?.toInt() ?: "--"} mL")
            LinhaChaveValor("VPD atual", "${vpdAtual?.fmt(2) ?: "--"} kPa")
            LinhaChaveValor("Perfil", perfil?.name ?: "--")
            LinhaChaveValor(
                "Status da previsão",
                if (latestPred?.wasExecuted == true) "Executada" else "Pendente",
            )
            Spacer(Modifier.weight(1f))
            BotaoIhm("✔ Executar meta recomendada", vm::executarRecomendacaoIa)
            Spacer(Modifier.height(8.dp))
            BotaoIhm("✎ Ajustar meta (mL)", { editandoMeta = true }, primario = false)
        }
    }
}

@Composable
private fun DialogAjustarMeta(atualMl: Int, aoConfirmar: (Int) -> Unit, aoCancelar: () -> Unit) {
    var texto by remember { mutableStateOf(atualMl.toString()) }
    AlertDialog(
        onDismissRequest = aoCancelar,
        title = { Text("Ajustar Meta de Irrigação (mL)") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it.filter { c -> c.isDigit() } },
                label = { Text("Volume alvo (mL)") },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val valor = texto.toIntOrNull()?.coerceIn(20, 2000) ?: atualMl
                aoConfirmar(valor)
            }) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = aoCancelar) { Text("Cancelar") }
        },
    )
}
