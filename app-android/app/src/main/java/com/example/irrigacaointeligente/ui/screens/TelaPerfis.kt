package com.example.irrigacaointeligente.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.irrigacaointeligente.data.local.entity.PlantProfileEntity
import com.example.irrigacaointeligente.domain.ModeloAmbiente
import com.example.irrigacaointeligente.ui.IhmViewModel

@Composable
fun Perfis(vm: IhmViewModel, fechar: () -> Unit) {
    val perfis by vm.allProfiles.collectAsStateWithLifecycle()
    val rega by vm.rega.collectAsStateWithLifecycle()
    var editor by remember { mutableStateOf<PlantProfileEntity?>(null) }
    Dialog(
        onDismissRequest = { if (editor != null) editor = null else fechar() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            Modifier.padding(12.dp).widthIn(max = 620.dp).heightIn(max = 550.dp).fillMaxSize(),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val alvo = editor
                if (alvo != null) {
                    Editor(alvo, { editor = null }) {
                        vm.salvarPerfil(it)
                        editor = null
                    }
                } else {
                    Text("Perfis de plantas", style = MaterialTheme.typography.titleLarge)
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        perfis.forEach { p ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${p.plantType} • ${p.soilType}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        "${p.minSoilMoisture.toInt()}–${p.maxSoilMoisture.toInt()}% • " +
                                            ModeloAmbiente.janelaFormatada(p),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    p.notes?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                TextButton(onClick = { editor = p }, enabled = rega == null) {
                                    Text("Editar")
                                }
                                if (p.isActive)
                                    Text("Ativo", color = MaterialTheme.colorScheme.primary)
                                else
                                    TextButton(
                                        onClick = {
                                            vm.selecionarPerfilAtivo(p.id)
                                            fechar()
                                        },
                                        enabled = rega == null,
                                    ) {
                                        Text("Ativar")
                                    }
                            }
                            HorizontalDivider()
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = fechar) { Text("Fechar") }
                        Button(
                            onClick = {
                                editor =
                                    PlantProfileEntity(
                                        name = "",
                                        plantType = "",
                                        soilType = "",
                                        minSoilMoisture = 40f,
                                        maxSoilMoisture = 60f,
                                        windowStartHour = 6,
                                        windowEndHour = 9,
                                    )
                            }
                        ) {
                            Text("Novo perfil")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Editor(
    p: PlantProfileEntity,
    cancelar: () -> Unit,
    salvar: (PlantProfileEntity) -> Unit,
) {
    var nome by remember { mutableStateOf(p.name) }
    var tipo by remember { mutableStateOf(p.plantType) }
    var solo by remember { mutableStateOf(p.soilType) }
    var min by remember { mutableStateOf(p.minSoilMoisture.toInt().toString()) }
    var max by remember { mutableStateOf(p.maxSoilMoisture.toInt().toString()) }
    var inicio by remember { mutableStateOf(p.windowStartHour.toString()) }
    var fim by remember { mutableStateOf(p.windowEndHour.toString()) }
    var notas by remember { mutableStateOf(p.notes.orEmpty()) }
    val erro =
        when {
            listOf(nome, tipo, solo).any { it.isBlank() } -> "Preencha o nome, a planta e o solo."
            min.toIntOrNull() !in 1..95 ||
                max.toIntOrNull() !in 6..100 ||
                max.toInt() - min.toInt() < 5 ->
                "Use umidade de 1 a 100%, com diferença mínima de 5 pontos."
            inicio.toIntOrNull() !in 0..23 ||
                fim.toIntOrNull() !in 0..23 ||
                inicio.toInt() == fim.toInt() -> "Escolha duas horas diferentes, de 0 a 23."
            else -> null
        }
    Text(
        if (p.id == 0L) "Novo perfil" else "Editar perfil",
        style = MaterialTheme.typography.titleLarge,
    )
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        OutlinedTextField(
            nome,
            { nome = it },
            Modifier.fillMaxWidth(),
            label = { Text("Nome") },
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                tipo,
                { tipo = it },
                Modifier.weight(1f),
                label = { Text("Planta") },
                singleLine = true,
            )
            OutlinedTextField(
                solo,
                { solo = it },
                Modifier.weight(1f),
                label = { Text("Solo") },
                singleLine = true,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Numero(min, "Mínima (%)", Modifier.weight(1f)) { min = it }
            Numero(max, "Máxima (%)", Modifier.weight(1f)) { max = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Numero(inicio, "Início (h)", Modifier.weight(1f)) { inicio = it }
            Numero(fim, "Fim (h)", Modifier.weight(1f)) { fim = it }
        }
        Text(
            "A janela pode atravessar a meia-noite. A hora final fica de fora.",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(
            notas,
            { notas = it },
            Modifier.fillMaxWidth(),
            label = { Text("Observações") },
        )
        erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = cancelar) { Text("Cancelar") }
        Button(
            enabled = erro == null,
            onClick = {
                salvar(
                    p.copy(
                        name = nome.trim(),
                        plantType = tipo.trim(),
                        soilType = solo.trim(),
                        minSoilMoisture = min.toFloat(),
                        maxSoilMoisture = max.toFloat(),
                        windowStartHour = inicio.toInt(),
                        windowEndHour = fim.toInt(),
                        notes = notas.trim().ifEmpty { null },
                    )
                )
            },
        ) {
            Text("Salvar")
        }
    }
}

@Composable
private fun Numero(valor: String, nome: String, modifier: Modifier, mudar: (String) -> Unit) {
    OutlinedTextField(
        valor,
        { mudar(it.filter(Char::isDigit).take(3)) },
        modifier,
        label = { Text(nome) },
        singleLine = true,
    )
}
