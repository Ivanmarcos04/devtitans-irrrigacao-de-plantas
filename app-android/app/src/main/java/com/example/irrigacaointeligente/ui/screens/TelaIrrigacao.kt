package com.example.irrigacaointeligente.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.irrigacaointeligente.data.local.entity.IrrigationEventEntity
import com.example.irrigacaointeligente.domain.SEGUNDO_MS
import com.example.irrigacaointeligente.domain.dataLocal
import com.example.irrigacaointeligente.domain.formatarHora
import com.example.irrigacaointeligente.domain.nomeDiaCurto
import com.example.irrigacaointeligente.ui.IhmViewModel
import com.example.irrigacaointeligente.ui.components.Cartao
import com.example.irrigacaointeligente.ui.components.Etiqueta
import com.example.irrigacaointeligente.ui.components.GraficoBarras
import com.example.irrigacaointeligente.ui.components.GraficoLinha
import com.example.irrigacaointeligente.ui.components.Legenda
import com.example.irrigacaointeligente.ui.components.Serie
import com.example.irrigacaointeligente.ui.components.SerieBarras
import com.example.irrigacaointeligente.ui.components.TextoSub
import com.example.irrigacaointeligente.ui.theme.Cores
import kotlin.math.ceil
import kotlin.math.max

internal fun arredondarEscala(v: Float, passo: Float = 100f) = max(passo, ceil(v / passo) * passo)

/**
 * Tela 3 – Irrigação: usa IrrigationEventEntity (targetVolumeMl, deliveredVolumeMl, triggerSource, status)
 * e currentFlowMlMin (mL/min) de TelemetryEntity para a curva de vazão do YF-S401.
 */
@Composable
fun TelaIrrigacao(vm: IhmViewModel) {
    val agora by vm.agora.collectAsStateWithLifecycle()
    val irrigacoes by vm.irrigacoes7d.collectAsStateWithLifecycle()
    val amostras by vm.amostrasVazaoUltima.collectAsStateWithLifecycle()

    val hoje = dataLocal(agora)
    val dias = (-6L..0L).map { hoje.plusDays(it) }
    val porDia = remember(irrigacoes, hoje) { irrigacoes.groupBy { dataLocal(it.requestedAt) } }
    val meta = dias.map { d -> porDia[d]?.sumOf { it.targetVolumeMl.toDouble() }?.toFloat() ?: 0f }
    val real = dias.map { d -> porDia[d]?.sumOf { it.deliveredVolumeMl.toDouble() }?.toFloat() ?: 0f }

    val ultimoEvento = irrigacoes.firstOrNull()
    val inicioRef = ultimoEvento?.requestedAt ?: amostras.firstOrNull()?.timestamp ?: agora
    val serieVazao = remember(amostras, inicioRef) {
        val filtradas = amostras.filter { it.currentFlowMlMin > 0f || it.timestamp >= inicioRef }
        if (filtradas.size >= 2) {
            filtradas.map { Offset(((it.timestamp - inicioRef) / SEGUNDO_MS.toFloat()).coerceAtLeast(0f), it.currentFlowMlMin) }
        } else {
            emptyList()
        }
    }
    val duracaoMax = max(10f, serieVazao.maxOfOrNull { it.x } ?: 30f)

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(2f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Cartao(
                "Consumo de água · 7 dias",
                Modifier.fillMaxWidth().weight(1f),
                extra = { Legenda(listOf("Meta (mL)" to Cores.Meta, "Entregue (mL)" to Cores.Azul)) },
            ) {
                GraficoBarras(
                    rotulos = dias.map { nomeDiaCurto(it) },
                    series = listOf(SerieBarras(meta, Cores.Meta), SerieBarras(real, Cores.Azul)),
                    yMax = arredondarEscala((meta + real).maxOrNull() ?: 0f),
                )
            }
            Cartao(
                "Vazão · última irrigação (YF-S401)",
                Modifier.fillMaxWidth().weight(1f),
                extra = {
                    Legenda(listOf("mL/min" to Cores.Turquesa))
                    TextoSub("Volume entregue: ${ultimoEvento?.deliveredVolumeMl?.toInt() ?: 0} mL")
                },
            ) {
                GraficoLinha(
                    series = listOf(Serie(serieVazao, Cores.Turquesa, preenchimento = Cores.Turquesa.copy(alpha = .25f))),
                    xMin = 0f,
                    xMax = duracaoMax,
                    yEsq = 0f..500f,
                    rotuloX = { "${it.toInt()}s" },
                    rotuloYEsq = { "${it.toInt()}" },
                    divisoesX = 6,
                )
            }
        }
        Cartao("Eventos de irrigação", Modifier.weight(1f).fillMaxHeight()) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(irrigacoes, key = { it.id }) { EventoIrrigacao(it) }
            }
        }
    }
}

@Composable
private fun EventoIrrigacao(irr: IrrigationEventEntity) {
    val duracaoS = irr.completedAt?.let { ((it - irr.requestedAt) / SEGUNDO_MS).coerceAtLeast(1) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Cores.CartaoInterno)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(54.dp)) {
            Text(formatarHora(irr.requestedAt), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Cores.Texto)
            Text(nomeDiaCurto(dataLocal(irr.requestedAt)), fontSize = 10.sp, color = Cores.Mutado)
        }
        Column(Modifier.weight(1f)) {
            Text("${irr.deliveredVolumeMl.toInt()} mL (${irr.status})", fontSize = 12.sp, color = Cores.Texto)
            TextoSub("meta ${irr.targetVolumeMl.toInt()} mL${duracaoS?.let { " · ${it}s" } ?: ""}")
        }
        when (irr.triggerSource) {
            "AI_AUTO" -> Etiqueta("IA / AUTO", Cores.Roxo)
            "EMERGENCY" -> Etiqueta("EMERG.", Cores.Vermelho)
            else -> Etiqueta("MANUAL", Cores.Ambar)
        }
    }
}
