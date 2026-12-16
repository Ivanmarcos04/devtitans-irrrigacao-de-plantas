package com.example.irrigacaointeligente.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.irrigacaointeligente.domain.HORA_MS
import com.example.irrigacaointeligente.domain.MINUTO_MS
import com.example.irrigacaointeligente.domain.dataLocal
import com.example.irrigacaointeligente.domain.fmt
import com.example.irrigacaointeligente.domain.formatarHora
import com.example.irrigacaointeligente.domain.nomeDiaCurto
import com.example.irrigacaointeligente.ui.IhmViewModel
import com.example.irrigacaointeligente.ui.components.Cartao
import com.example.irrigacaointeligente.ui.components.Faixa
import com.example.irrigacaointeligente.ui.components.GraficoLinha
import com.example.irrigacaointeligente.ui.components.Legenda
import com.example.irrigacaointeligente.ui.components.LinhaChaveValor
import com.example.irrigacaointeligente.ui.components.Serie
import com.example.irrigacaointeligente.ui.components.TextoSub
import com.example.irrigacaointeligente.ui.theme.Cores

/** Tela 2 – Clima: Temperatura e Umidade do Ar (airTemperature, airHumidity) + VPD (vpd). */
@Composable
fun TelaClima(vm: IhmViewModel) {
    val agora by vm.agora.collectAsStateWithLifecycle()
    val l24 by vm.telemetria24h.collectAsStateWithLifecycle()
    val l7d by vm.telemetria7d.collectAsStateWithLifecycle()
    var seteDias by rememberSaveable { mutableStateOf(false) }

    val ref = agora / MINUTO_MS * MINUTO_MS
    val dados = if (seteDias) l7d else l24
    val xMin = if (seteDias) -168f else -24f
    val rotuloX: (Float) -> String = { x ->
        val ts = ref + (x * HORA_MS).toLong()
        if (seteDias) nomeDiaCurto(dataLocal(ts)) else formatarHora(ts)
    }

    val (temp, ur, vpd) = remember(dados, ref) {
        Triple(
            dados.map { Offset((it.instante - ref) / HORA_MS.toFloat(), it.airTemperature) },
            dados.map { Offset((it.instante - ref) / HORA_MS.toFloat(), it.airHumidity) },
            dados.map { Offset((it.instante - ref) / HORA_MS.toFloat(), it.vpd) },
        )
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Cartao(
                "Temperatura e umidade do ar",
                Modifier.weight(3f).fillMaxHeight(),
                extra = {
                    Legenda(listOf("Temp (°C)" to Cores.Ambar, "UR (%)" to Cores.Turquesa))
                    SeletorPeriodo(seteDias) { seteDias = it }
                },
            ) {
                GraficoLinha(
                    series = listOf(Serie(temp, Cores.Ambar, "Temperatura", "°C"), Serie(ur, Cores.Turquesa, "Umidade do ar", "%", eixoDireito = true)),
                    xMin = xMin,
                    xMax = 0f,
                    yEsq = 15f..35f,
                    yDir = 30f..100f,
                    rotuloX = rotuloX,
                    detalheX = {
                        val t = ref + (it * HORA_MS).toLong()
                        "${nomeDiaCurto(dataLocal(t))} · ${formatarHora(t)}"
                    },
                    rotuloYEsq = { "${it.toInt()}°" },
                    rotuloYDir = { "${it.toInt()}%" },
                    divisoesX = if (seteDias) 7 else 8,
                )
            }
            Cartao(if (seteDias) "Resumo · 7 dias" else "Resumo · 24 h", Modifier.weight(1f).fillMaxHeight()) {
                LinhaChaveValor("Temp. mín", "${(dados.minOfOrNull { it.airTemperature } ?: 0f).fmt()} °C")
                LinhaChaveValor("Temp. máx", "${(dados.maxOfOrNull { it.airTemperature } ?: 0f).fmt()} °C")
                LinhaChaveValor("UR mín", "${(dados.minOfOrNull { it.airHumidity } ?: 0f).toInt()} %")
                LinhaChaveValor("UR máx", "${(dados.maxOfOrNull { it.airHumidity } ?: 0f).toInt()} %")
                val vpdMedio = if (dados.isEmpty()) 0f else dados.map { it.vpd }.average().toFloat()
                LinhaChaveValor("VPD médio", "${vpdMedio.fmt(2)} kPa")
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Cartao(
                "VPD (déficit de pressão de vapor)",
                Modifier.weight(3f).fillMaxHeight(),
                extra = { Legenda(listOf("VPD (kPa)" to Cores.Roxo, "ideal 0,4–1,2" to Cores.Verde, "alto > 1,2" to Cores.Ambar)) },
            ) {
                GraficoLinha(
                    series = listOf(Serie(vpd, Cores.Roxo, "VPD", "kPa", preenchimento = Cores.Roxo.copy(alpha = .2f))),
                    xMin = xMin,
                    xMax = 0f,
                    yEsq = 0f..2f,
                    rotuloX = rotuloX,
                    detalheX = {
                        val t = ref + (it * HORA_MS).toLong()
                        "${nomeDiaCurto(dataLocal(t))} · ${formatarHora(t)}"
                    },
                    rotuloYEsq = { it.fmt() },
                    faixas = listOf(
                        Faixa(0f, 0.4f, Color(0x1455BB88)),
                        Faixa(0.4f, 1.2f, Cores.Verde.copy(alpha = .08f)),
                        Faixa(1.2f, 2f, Cores.Ambar.copy(alpha = .08f)),
                    ),
                    divisoesX = if (seteDias) 7 else 8,
                )
            }
            Cartao("Demanda hídrica", Modifier.weight(1f).fillMaxHeight()) {
                TextoSub("O VPD combina a temperatura e a umidade do ar.")
                Spacer(Modifier.height(10.dp))
                TextoSub("Quanto maior o VPD, maior a tendência de perda de água pela planta.")
            }
        }
    }
}

@Composable
private fun SeletorPeriodo(seteDias: Boolean, aoMudar: (Boolean) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF0B1118)).padding(2.dp)) {
        listOf("24 h" to false, "7 dias" to true).forEach { (rotulo, valor) ->
            val ativo = seteDias == valor
            Text(
                rotulo,
                fontSize = 11.sp,
                color = if (ativo) Cores.Texto else Cores.Mutado,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (ativo) Cores.Linha else Color.Transparent)
                    .clickable { aoMudar(valor) }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}
