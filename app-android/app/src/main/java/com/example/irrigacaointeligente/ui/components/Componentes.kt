package com.example.irrigacaointeligente.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.irrigacaointeligente.ui.theme.Cores

@Composable
fun Cartao(
    titulo: String,
    modifier: Modifier = Modifier,
    extra: @Composable RowScope.() -> Unit = {},
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Cores.Cartao)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                titulo,
                color = Cores.Mutado,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            extra()
        }
        conteudo()
    }
}

@Composable
fun ValorGrande(valor: String, unidade: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(valor, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Cores.Texto, lineHeight = 30.sp)
        if (unidade.isNotEmpty()) {
            Text(unidade, fontSize = 13.sp, color = Cores.Mutado, modifier = Modifier.padding(start = 3.dp, bottom = 3.dp))
        }
    }
}

@Composable
fun TextoSub(texto: String, modifier: Modifier = Modifier) {
    Text(texto, fontSize = 12.sp, color = Cores.Mutado, modifier = modifier)
}

@Composable
fun Legenda(itens: List<Pair<String, Color>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        itens.forEach { (nome, cor) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 10.dp, height = 3.dp).clip(RoundedCornerShape(2.dp)).background(cor))
                Spacer(Modifier.width(4.dp))
                Text(nome, fontSize = 11.sp, color = Cores.Mutado)
            }
        }
    }
}

@Composable
fun LinhaChaveValor(chave: String, valor: String) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
            Text(chave, fontSize = 12.sp, color = Cores.Mutado, modifier = Modifier.weight(1f))
            Text(valor, fontSize = 12.sp, color = Cores.Texto, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.2f))
        }
        HorizontalDivider(color = Cores.Linha)
    }
}

@Composable
fun Etiqueta(texto: String, cor: Color) {
    Text(
        texto,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = cor,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(cor.copy(alpha = 0.15f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
fun BotaoIhm(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, primario: Boolean = true, ativo: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = ativo,
        modifier = modifier.fillMaxWidth().height(46.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primario) Cores.Azul else Cores.Linha,
            contentColor = if (primario) Cores.TextoSobreAzul else Cores.Texto,
        ),
    ) { Text(texto, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun BarraFaixa(valor: Float, faixaMin: Float, faixaMax: Float, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val y = size.height / 2
        val alt = 7.dp.toPx()
        drawRoundRect(
            Color(0xFF0B1118),
            topLeft = Offset(0f, y - alt / 2),
            size = Size(size.width, alt),
            cornerRadius = CornerRadius(alt / 2),
        )
        val ini = (faixaMin / 100f).coerceIn(0f, 1f)
        val larg = ((faixaMax - faixaMin) / 100f).coerceIn(0.02f, 1f - ini)
        drawRoundRect(
            Cores.Verde.copy(alpha = 0.35f),
            topLeft = Offset(size.width * ini, y - alt / 2),
            size = Size(size.width * larg, alt),
            cornerRadius = CornerRadius(alt / 2),
        )
        val x = size.width * valor.coerceIn(0f, 100f) / 100f
        drawRoundRect(
            Cores.Azul,
            topLeft = Offset(x - 2.dp.toPx(), 0f),
            size = Size(4.dp.toPx(), size.height),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
    }
}
