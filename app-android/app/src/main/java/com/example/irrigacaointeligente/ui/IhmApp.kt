package com.example.irrigacaointeligente.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.irrigacaointeligente.domain.formatarHora
import com.example.irrigacaointeligente.ui.screens.*
import com.example.irrigacaointeligente.ui.theme.Cores

private enum class Tela(val rotulo: String, val desenho: String) {
    GERAL("Geral", "M3 3H10V13H3Z M14 3H21V9H14Z M3 17H10V21H3Z M14 13H21V21H14Z"),
    CLIMA("Clima", "M6 19A4 4 0 0 1 5 11A7 7 0 0 1 19 12A3.5 3.5 0 0 1 18 19Z"),
    IRRIGACAO(
        "Irrigação",
        "M12 2C10 5 5 10 5 14A7 7 0 0 0 19 14C19 10 14 5 12 2Z M9 14Q9 17 12 17",
    ),
    PREVISOES("Previsões", "M3 3V21H22 M6 16L11 10L15 13L21 5 M15 5H21V11"),
}

@Composable
fun IhmApp(vm: IhmViewModel = viewModel(factory = IhmViewModel.Factory)) {
    var tela by rememberSaveable { mutableStateOf(Tela.GERAL) }
    val rega by vm.rega.collectAsStateWithLifecycle()
    val perfil by vm.activeProfile.collectAsStateWithLifecycle()
    val agora by vm.agora.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Cores.Fundo).safeDrawingPadding()) {
        BoxWithConstraints(Modifier.fillMaxWidth().background(Cores.Cartao)) {
            val estreito = maxWidth < 620.dp
            Row(
                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tela.entries.forEach { item ->
                    val ativo = tela == item
                    val cor = if (ativo) Cores.Turquesa else Cores.Mutado
                    val path =
                        remember(item) { PathParser().parsePathString(item.desenho).toPath() }
                    Row(
                        Modifier.then(if (estreito) Modifier.weight(1f) else Modifier)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (ativo) cor.copy(alpha = .12f) else Cores.Cartao)
                            .clickable(role = Role.Tab) { tela = item }
                            .padding(horizontal = if (estreito) 2.dp else 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (!estreito) {
                            Canvas(Modifier.size(20.dp)) {
                                scale(size.width / 24f, pivot = Offset.Zero) {
                                    drawPath(path, cor, style = Stroke(1.9f))
                                }
                            }
                            Spacer(Modifier.width(7.dp))
                        }
                        Text(
                            item.rotulo,
                            color = cor,
                            fontSize = if (estreito) 12.sp else 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
                if (!estreito) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Simulação   •   " + formatarHora(agora),
                        color = Cores.Turquesa,
                        fontSize = 13.sp,
                    )
                }
            }
        }
        rega?.let { atual ->
            Row(
                Modifier.fillMaxWidth().background(Cores.Cartao).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Irrigando   ${atual.entregue.toInt()} / ${atual.meta.toInt()} mL",
                        color = Cores.Texto,
                    )
                    val progresso by
                        animateFloatAsState(atual.entregue / atual.meta, label = "Volume")
                    LinearProgressIndicator(
                        progress = { progresso },
                        modifier = Modifier.fillMaxWidth(),
                        color = Cores.Turquesa,
                        trackColor = Cores.Linha,
                    )
                }
                Button(
                    onClick = vm::parar,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = Cores.Vermelho,
                            contentColor = Cores.Fundo,
                        ),
                ) {
                    Text("Parar e pausar")
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val largura = maxWidth
            val altura = maxHeight
            Crossfade(tela, label = "Navegação") { atual ->
                val minimo =
                    when (atual) {
                        Tela.GERAL -> 540.dp
                        Tela.CLIMA -> 540.dp
                        Tela.IRRIGACAO -> 540.dp
                        Tela.PREVISOES -> 540.dp
                    }
                Box(
                    Modifier.fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                ) {
                    Column(
                        Modifier.size(maxOf(760.dp, largura), maxOf(minimo, altura)).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (atual != Tela.GERAL) {
                            Text(
                                "${perfil?.name ?: "Carregando perfil"}   •   Simulação",
                                color = Cores.Mutado,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        when (atual) {
                            Tela.GERAL -> TelaInicio(vm)
                            Tela.CLIMA -> TelaClima(vm)
                            Tela.IRRIGACAO -> TelaIrrigacao(vm)
                            Tela.PREVISOES -> TelaPrevisoes(vm)
                        }
                    }
                }
            }
        }
    }
}
