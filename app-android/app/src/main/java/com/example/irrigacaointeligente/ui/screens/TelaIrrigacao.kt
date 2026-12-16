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
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.irrigacaointeligente.domain.compararConsumo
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

    var periodo by rememberSaveable { mutableIntStateOf(7) }
    var origem by rememberSaveable { mutableStateOf("Todas") }
    val perfis by vm.allProfiles.collectAsStateWithLifecycle()
    val hoje = dataLocal(agora)
    val filtrados = irrigacoes.filter {
        dataLocal(it.requestedAt) >= hoje.minusDays(periodo - 1L) &&
            (origem == "Todas" || nomeOrigem(it.triggerSource) == origem)
    }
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
            TextoSub(compararConsumo(irrigacoes, agora))
            Cartao(
                "Consumo de água · 7 dias",
                Modifier.fillMaxWidth().weight(1f),
                extra = { Legenda(listOf("Meta (mL)" to Cores.Meta, "Entregue (mL)" to Cores.Azul)) },
            ) {
                GraficoBarras(
                    rotulos = dias.map { nomeDiaCurto(it) },
                    series = listOf(SerieBarras(meta, Cores.Meta, "Meta"), SerieBarras(real, Cores.Azul, "Entregue")),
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
                    series = listOf(Serie(serieVazao, Cores.Turquesa, "Vazão", "mL/min", preenchimento = Cores.Turquesa.copy(alpha = .25f))),
                    xMin = 0f,
                    xMax = duracaoMax,
                    yEsq = 0f..500f,
                    rotuloX = { "${it.toInt()}s" },
                    rotuloYEsq = { "${it.toInt()}" },
                    divisoesX = 6,
                )
            }
        }
        Cartao("Histórico de regas", Modifier.weight(1.25f).fillMaxHeight()) {
            Row {
                Filtro(if (periodo == 1) "Hoje" else "$periodo dias", listOf("Hoje", "3 dias", "7 dias")) {
                    periodo = it.first().digitToIntOrNull() ?: 1
                }
                Filtro(origem, listOf("Todas", "Automática", "Manual", "Meta", "Emergência")) { origem = it }
            }
            if (filtrados.isEmpty()) TextoSub("Nenhuma rega com esses filtros.")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filtrados, key = { it.id }) { evento ->
                    EventoIrrigacao(evento, perfis.find { it.id == evento.profileId }?.name)
                }
            }
        }
    }
}

@Composable
private fun Filtro(valor: String, opcoes: List<String>, selecionar: (String) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { aberto = true }) { Text("$valor ▾") }
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            opcoes.forEach { item ->
                DropdownMenuItem(text = { Text(item) }, onClick = { selecionar(item); aberto = false })
            }
        }
    }
}

private fun nomeOrigem(origem: String) = when (origem) {
    "AI_AUTO" -> "Automática"
    "RECOMMENDED" -> "Meta"
    "EMERGENCY" -> "Emergência"
    else -> "Manual"
}

@Composable
private fun EventoIrrigacao(irr: IrrigationEventEntity, perfil: String?) {
    val estado = when (irr.status) {
        "COMPLETED" -> "Concluída"
        "RUNNING" -> "Em curso"
        "STOPPED" -> "Parada"
        "INTERRUPTED" -> "Interrompida"
        else -> "Falha"
    }
    val segundos = irr.completedAt?.let { ((it - irr.requestedAt) / SEGUNDO_MS).coerceAtLeast(0) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Cores.CartaoInterno).padding(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextoSub("${nomeDiaCurto(dataLocal(irr.requestedAt))} · ${formatarHora(irr.requestedAt)}")
            Etiqueta(nomeOrigem(irr.triggerSource), Cores.Turquesa)
        }
        Text("${irr.deliveredVolumeMl.toInt()} / ${irr.targetVolumeMl.toInt()} mL · $estado",
            fontSize = 14.sp, color = Cores.Texto, fontWeight = FontWeight.SemiBold)
        TextoSub(listOfNotNull(perfil, segundos?.let { "$it s" }).joinToString(" · "))
    }
}
