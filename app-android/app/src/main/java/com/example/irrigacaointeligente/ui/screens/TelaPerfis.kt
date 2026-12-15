package com.example.irrigacaointeligente.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.irrigacaointeligente.data.local.entity.PlantProfileEntity
import com.example.irrigacaointeligente.domain.ModeloAmbiente
import com.example.irrigacaointeligente.domain.emojiPerfil
import com.example.irrigacaointeligente.ui.IhmViewModel
import com.example.irrigacaointeligente.ui.components.BotaoIhm
import com.example.irrigacaointeligente.ui.components.Etiqueta
import com.example.irrigacaointeligente.ui.components.LinhaChaveValor
import com.example.irrigacaointeligente.ui.components.TextoSub
import com.example.irrigacaointeligente.ui.theme.Cores

/**
 * Tela 5 – Perfis Agronômicos (Planta & Solo): usa estritamente os campos de PlantProfileEntity
 * (name, plantType, soilType, minSoilMoisture, maxSoilMoisture, windowStartHour, windowEndHour, notes, isActive).
 */
@Composable
fun TelaPerfis(vm: IhmViewModel) {
    val perfis by vm.allProfiles.collectAsStateWithLifecycle()
    val ativo by vm.activeProfile.collectAsStateWithLifecycle()
    var selecionadoId by rememberSaveable { mutableStateOf<Long?>(null) }
    val escolhidoId = selecionadoId ?: ativo?.id
    val perfilEscolhido = perfis.firstOrNull { it.id == escolhidoId } ?: ativo

    var editando by remember { mutableStateOf<PlantProfileEntity?>(null) }

    editando?.let { alvo ->
        DialogEditarPerfil(
            inicial = alvo,
            aoSalvar = { atualizado ->
                vm.salvarPerfil(atualizado)
                editando = null
            },
            aoCancelar = { editando = null },
        )
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            perfis.forEach { p ->
                CartaoPerfil(
                    p = p,
                    selecionado = p.id == escolhidoId,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) { selecionadoId = p.id }
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Cores.Cartao).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextoSub(
                "Ao ativar um perfil, os limites de umidade (Planta & Solo) e a janela de irrigação são aplicados e enviados ao ESP32 via MQTT.",
                Modifier.weight(1f),
            )
            BotaoIhm(
                "Editar perfil",
                { perfilEscolhido?.let { editando = it } },
                Modifier.width(150.dp),
                primario = false,
            )
            BotaoIhm(
                "Ativar perfil",
                {
                    escolhidoId?.let {
                        vm.selecionarPerfilAtivo(it)
                        selecionadoId = null
                    }
                },
                Modifier.width(170.dp),
            )
        }
    }
}

@Composable
private fun CartaoPerfil(
    p: PlantProfileEntity,
    selecionado: Boolean,
    modifier: Modifier,
    aoClicar: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Cores.CartaoInterno)
            .border(2.dp, if (selecionado) Cores.Verde else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(onClick = aoClicar)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(emojiPerfil(p), fontSize = 28.sp)
            Column(Modifier.weight(1f)) {
                Text(p.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Cores.Texto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(p.plantType, fontSize = 11.sp, color = Cores.Mutado)
            }
            if (p.isActive) Etiqueta("ATIVO", Cores.Azul)
        }
        Spacer(Modifier.height(4.dp))
        LinhaChaveValor("Umidade ideal", "${p.minSoilMoisture.toInt()}–${p.maxSoilMoisture.toInt()} %")
        LinhaChaveValor("Tipo de solo", p.soilType)
        LinhaChaveValor("Janela de rega", ModeloAmbiente.janelaFormatada(p))
        if (!p.notes.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            TextoSub(p.notes)
        }
    }
}

@Composable
private fun DialogEditarPerfil(
    inicial: PlantProfileEntity,
    aoSalvar: (PlantProfileEntity) -> Unit,
    aoCancelar: () -> Unit,
) {
    var nome by remember { mutableStateOf(inicial.name) }
    var solo by remember { mutableStateOf(inicial.soilType) }
    var minUmid by remember { mutableStateOf(inicial.minSoilMoisture.toInt().toString()) }
    var maxUmid by remember { mutableStateOf(inicial.maxSoilMoisture.toInt().toString()) }

    AlertDialog(
        onDismissRequest = aoCancelar,
        title = { Text("Editar Perfil Agronômico") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nome, onValueChange = { nome = it }, label = { Text("Nome") }, singleLine = true)
                OutlinedTextField(value = solo, onValueChange = { solo = it }, label = { Text("Tipo de solo") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minUmid,
                        onValueChange = { minUmid = it.filter { c -> c.isDigit() } },
                        label = { Text("Umidade mín (%)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = maxUmid,
                        onValueChange = { maxUmid = it.filter { c -> c.isDigit() } },
                        label = { Text("Umidade máx (%)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minV = (minUmid.toFloatOrNull() ?: inicial.minSoilMoisture).coerceIn(5f, 90f)
                val maxV = (maxUmid.toFloatOrNull() ?: inicial.maxSoilMoisture).coerceIn(minV + 5f, 99f)
                aoSalvar(
                    inicial.copy(
                        name = nome.ifBlank { inicial.name },
                        soilType = solo.ifBlank { inicial.soilType },
                        minSoilMoisture = minV,
                        maxSoilMoisture = maxV,
                    )
                )
            }) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = aoCancelar) { Text("Cancelar") }
        },
    )
}
