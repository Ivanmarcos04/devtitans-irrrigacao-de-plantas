package com.example.irrigacaointeligente.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.irrigacaointeligente.data.local.entity.PlantProfileEntity
import com.example.irrigacaointeligente.domain.ModeloAmbiente
import com.example.irrigacaointeligente.ui.IhmViewModel
import com.example.irrigacaointeligente.ui.components.Plantinha
import com.example.irrigacaointeligente.ui.components.Vaso
import com.example.irrigacaointeligente.ui.theme.Cores

@Composable
fun Perfis(vm: IhmViewModel, fechar: () -> Unit) {
    val perfis by vm.allProfiles.collectAsStateWithLifecycle()
    val rega by vm.rega.collectAsStateWithLifecycle()
    var editor by remember { mutableStateOf<PlantProfileEntity?>(null) }
    val rolagem = rememberLazyGridState()
    Dialog(
        onDismissRequest = { if (editor != null) editor = null else fechar() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            Modifier.padding(12.dp).widthIn(max = 960.dp).heightIn(max = 558.dp).fillMaxSize(),
            color = Color(0xFF101D27),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Cores.Linha),
        ) {
            BoxWithConstraints(Modifier.padding(16.dp)) {
                val baixo = maxHeight < 425.dp
                val estreito = maxWidth < 665.dp
                val alvo = editor
                if (alvo != null) {
                    Editor(alvo, baixo, estreito, { editor = null }) {
                        vm.salvarPerfil(it)
                        editor = null
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (estreito) "Perfis" else "Perfis de plantas",
                                    color = Cores.Texto,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (estreito) 18.sp else 22.sp,
                                )
                                if (!baixo && !estreito)
                                    Text(
                                        "Escolha o perfil que vai orientar a rega automática.",
                                        color = Cores.Mutado,
                                        fontSize = 13.sp,
                                    )
                            }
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
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                            ) {
                                Text("+", fontSize = 20.sp)
                                Spacer(Modifier.width(6.dp))
                                Text("Novo perfil")
                            }
                            TextButton(onClick = fechar) { Text("Fechar", color = Cores.Mutado) }
                        }
                        val colunas =
                            when {
                                baixo -> 1
                                !estreito -> 3
                                this@BoxWithConstraints.maxWidth >= 438.dp -> 2
                                else -> 1
                            }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(colunas),
                            state = rolagem,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(perfis, key = { it.id }) { p ->
                                CartaoPlanta(p, compacto = baixo && !estreito) {
                                    Acoes(p, rega == null, { editor = p }) {
                                        vm.selecionarPerfilAtivo(p.id)
                                        fechar()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Acoes(
    p: PlantProfileEntity,
    habilitado: Boolean,
    editar: () -> Unit,
    ativar: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = editar,
            enabled = habilitado,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Cores.Mutado.copy(.4f)),
            contentPadding = PaddingValues(horizontal = 6.dp),
        ) {
            Text("Editar", color = Cores.Texto)
        }
        if (!p.isActive) {
            Button(
                onClick = ativar,
                enabled = habilitado,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 6.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = Cores.Turquesa.copy(.13f),
                        contentColor = Cores.Turquesa,
                    ),
            ) {
                Text("Ativar")
            }
        }
    }
}

@Composable
private fun CartaoPlanta(
    p: PlantProfileEntity,
    compacto: Boolean = false,
    acoes: (@Composable () -> Unit)? = null,
) {
    val planta = remember(p.name, p.plantType) { Plantinha.para(p.name, p.plantType) }
    val destaque = planta.destaque
    val forma = RoundedCornerShape(18.dp)
    val fundo =
        Modifier.fillMaxWidth()
            .clip(forma)
            .background(
                Brush.verticalGradient(listOf(destaque.copy(.15f), Color(0xFF1A2B37), Cores.Cartao))
            )
            .border(
                if (p.isActive) 2.dp else 1.dp,
                if (p.isActive) Cores.Turquesa else destaque.copy(.24f),
                forma,
            )
            .padding(14.dp)
    if (compacto) {
        Row(
            fundo,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Vaso(planta, Modifier.size(68.dp))
            Column(Modifier.weight(1f)) {
                if (p.isActive) SeloAtivo()
                Identidade(p, destaque)
            }
            Column(Modifier.width(170.dp)) { Parametros(p, destaque) }
            Box(Modifier.width(154.dp)) { acoes?.invoke() }
        }
    } else {
        Column(fundo, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(108.dp)) {
                    drawCircle(destaque.copy(.09f), size.width * .47f)
                    drawCircle(destaque.copy(.13f), size.width * .47f, style = Stroke(1.dp.toPx()))
                }
                Vaso(planta, Modifier.size(108.dp))
                if (p.isActive && acoes != null)
                    Box(Modifier.align(Alignment.TopEnd)) { SeloAtivo() }
            }
            Identidade(p, destaque)
            HorizontalDivider(color = Color.White.copy(.10f))
            Parametros(p, destaque)
            if (acoes != null) {
                Text(
                    p.notes?.takeIf { it.isNotBlank() } ?: "Sem observações",
                    color = Cores.Mutado,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    minLines = 3,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                acoes()
            }
        }
    }
}

@Composable
private fun SeloAtivo() {
    Row(
        Modifier.background(Cores.Turquesa, RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Simbolo("M4 12L9 17L20 6", Cores.Fundo)
        Text(
            "Ativo",
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Cores.Fundo,
        )
    }
}

@Composable
private fun Identidade(p: PlantProfileEntity, cor: Color) {
    Column {
        Text(
            p.name.ifBlank { "Sua planta" },
            color = Cores.Texto,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            lineHeight = 21.sp,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "${p.plantType.ifBlank { "Planta" }}  •  Solo ${p.soilType.ifBlank { "—" }.lowercase()}",
            color = cor,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Parametros(p: PlantProfileEntity, cor: Color) {
    val min = p.minSoilMoisture
    val max = p.maxSoilMoisture
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Simbolo("M12 2C10 5 5 10 5 14A7 7 0 0 0 19 14C19 10 14 5 12 2Z", Cores.Azul)
            Text("Umidade", Modifier.weight(1f), fontSize = 12.sp, color = Cores.Mutado)
            Text(
                "${min.toInt()}–${max.toInt()}%",
                fontWeight = FontWeight.SemiBold,
                color = Cores.Texto,
                fontSize = 13.sp,
            )
        }
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val y = size.height / 2
            val largura = size.width - size.height
            fun ponto(percentual: Float) = Offset(y + largura * percentual / 100f, y)
            drawLine(Cores.Fundo, ponto(0f), ponto(100f), size.height, StrokeCap.Round)
            drawLine(cor, ponto(min), ponto(max), size.height, StrokeCap.Round)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Simbolo("M12 2A10 10 0 1 1 11.99 2 M12 6V12L16 14", Cores.Ambar)
            Text("Rega", Modifier.weight(1f), fontSize = 12.sp, color = Cores.Mutado)
            Text(
                ModeloAmbiente.janelaFormatada(p),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = Cores.Texto,
            )
        }
    }
}

@Composable
private fun Simbolo(desenho: String, cor: Color) {
    val path = remember(desenho) { PathParser().parsePathString(desenho).toPath() }
    Canvas(Modifier.size(16.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, cor, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
    Spacer(Modifier.width(5.dp))
}

@Composable
private fun Editor(
    p: PlantProfileEntity,
    baixo: Boolean,
    estreito: Boolean,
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
    val previa =
        p.copy(
            name = nome,
            plantType = tipo,
            soilType = solo,
            minSoilMoisture = min.toFloatOrNull()?.coerceIn(0f, 100f) ?: 0f,
            maxSoilMoisture = max.toFloatOrNull()?.coerceIn(0f, 100f) ?: 0f,
            windowStartHour = inicio.toIntOrNull()?.coerceIn(0, 23) ?: 0,
            windowEndHour = fim.toIntOrNull()?.coerceIn(0, 23) ?: 0,
        )
    val planta = remember(nome, tipo) { Plantinha.para(nome, tipo) }
    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        if (!baixo && !estreito) {
            Column(
                Modifier.fillMaxHeight().fillMaxWidth(.34f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Prévia do perfil", fontSize = 15.sp, color = Cores.Mutado)
                CartaoPlanta(previa)
                Observacoes(notas) { notas = it }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (baixo || estreito) {
                    Vaso(planta, Modifier.size(44.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (p.id == 0L) "Novo perfil" else "Editar perfil",
                    color = Cores.Texto,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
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
                Text(
                    "Umidade ideal do solo",
                    color = planta.destaque,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Numero(min, "Mínima (%)", Modifier.weight(1f)) { min = it }
                    Numero(max, "Máxima (%)", Modifier.weight(1f)) { max = it }
                }
                Text("Janela de rega", color = planta.destaque, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Numero(inicio, "Início (h)", Modifier.weight(1f)) { inicio = it }
                    Numero(fim, "Fim (h)", Modifier.weight(1f)) { fim = it }
                }
                Text(
                    "A janela pode passar da meia-noite. Exemplo de rega noturna das 22h às 2h.",
                    color = Cores.Mutado,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (baixo || estreito) Observacoes(notas) { notas = it }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (erro != null)
                    Text(
                        erro,
                        modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                        color = Cores.Ambar,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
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
    }
}

@Composable
private fun Observacoes(notas: String, mudar: (String) -> Unit) {
    OutlinedTextField(
        notas,
        mudar,
        Modifier.fillMaxWidth(),
        minLines = 2,
        maxLines = 4,
        label = { Text("Observações") },
    )
}

@Composable
private fun Numero(valor: String, nome: String, modifier: Modifier, mudar: (String) -> Unit) {
    OutlinedTextField(
        valor,
        { mudar(it.filter(Char::isDigit).take(3)) },
        modifier,
        label = { Text(nome) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
    )
}
