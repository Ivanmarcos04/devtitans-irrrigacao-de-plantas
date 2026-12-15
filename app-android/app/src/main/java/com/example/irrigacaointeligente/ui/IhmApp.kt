package com.example.irrigacaointeligente.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.irrigacaointeligente.domain.emojiPerfil
import com.example.irrigacaointeligente.domain.formatarHora
import com.example.irrigacaointeligente.ui.screens.TelaClima
import com.example.irrigacaointeligente.ui.screens.TelaInicio
import com.example.irrigacaointeligente.ui.screens.TelaIrrigacao
import com.example.irrigacaointeligente.ui.screens.TelaPerfis
import com.example.irrigacaointeligente.ui.screens.TelaPrevisoes
import com.example.irrigacaointeligente.ui.theme.Cores

enum class Tela(val icone: String, val rotulo: String) {
    INICIO("🏠", "Início"),
    CLIMA("🌡️", "Clima"),
    IRRIGACAO("💧", "Irrigação"),
    PREVISOES("🧠", "Previsões"),
    PERFIS("🪴", "Perfis"),
}

@Composable
fun IhmApp(vm: IhmViewModel = viewModel(factory = IhmViewModel.Factory)) {
    var tela by rememberSaveable { mutableStateOf(Tela.INICIO) }

    Column(Modifier.fillMaxSize().background(Cores.Fundo)) {
        Cabecalho(vm)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Cores.Linha))
        Row(Modifier.fillMaxSize()) {
            MenuLateral(tela) { tela = it }
            Box(Modifier.fillMaxHeight().width(1.dp).background(Cores.Linha))
            Box(Modifier.weight(1f).fillMaxHeight().padding(10.dp)) {
                when (tela) {
                    Tela.INICIO -> TelaInicio(vm)
                    Tela.CLIMA -> TelaClima(vm)
                    Tela.IRRIGACAO -> TelaIrrigacao(vm)
                    Tela.PREVISOES -> TelaPrevisoes(vm)
                    Tela.PERFIS -> TelaPerfis(vm)
                }
            }
        }
    }
}

@Composable
private fun Cabecalho(vm: IhmViewModel) {
    val agora by vm.agora.collectAsStateWithLifecycle()
    val perfil by vm.activeProfile.collectAsStateWithLifecycle()
    val ultima by vm.latestTelemetry.collectAsStateWithLifecycle()
    val valvula by vm.valvulaAberta.collectAsStateWithLifecycle()

    val segundos = ultima?.let { ((agora - it.timestamp) / 1000).coerceAtLeast(0) }
    val conectado = segundos != null && segundos < 60

    Row(
        Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "${emojiPerfil(perfil)} ${perfil?.name ?: "Carregando perfil..."}",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Cores.Texto,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "Solo ${perfil?.soilType?.lowercase() ?: "--"}",
            fontSize = 12.sp,
            color = Cores.Mutado,
        )
        Spacer(Modifier.weight(1f))
        Selo(
            if (conectado) "Serviço 24/7 · MQTT (simulado)" else "Aguardando ESP32",
            if (conectado) Cores.Verde else Cores.Ambar,
        )
        Selo("📡 ESP32 · há ${segundos ?: "--"} s", null)
        Selo(if (valvula) "🚰 Válvula aberta" else "🚰 Válvula fechada", if (valvula) Cores.Azul else null)
        Text(formatarHora(agora), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Cores.Texto)
    }
}

@Composable
private fun Selo(texto: String, corPonto: Color?) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Cores.Cartao).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (corPonto != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(corPonto))
            Spacer(Modifier.width(6.dp))
        }
        Text(texto, fontSize = 11.sp, color = Cores.Mutado)
    }
}

@Composable
private fun MenuLateral(atual: Tela, aoSelecionar: (Tela) -> Unit) {
    Column(
        Modifier.width(84.dp).fillMaxHeight().padding(horizontal = 6.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tela.entries.forEach { t ->
            val ativo = t == atual
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (ativo) Cores.Cartao else Color.Transparent)
                    .clickable { aoSelecionar(t) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(t.icone, fontSize = 24.sp)
                Text(t.rotulo, fontSize = 11.sp, color = if (ativo) Cores.Texto else Cores.Mutado)
            }
        }
    }
}
