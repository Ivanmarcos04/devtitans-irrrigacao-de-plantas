package com.example.irrigacaointeligente.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.irrigacaointeligente.domain.fmt
import kotlin.math.abs
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.irrigacaointeligente.ui.theme.Cores
import kotlin.math.max
import kotlin.math.min

data class Serie(
    val pontos: List<Offset>,
    val cor: Color,
    val nome: String,
    val unidade: String,
    val eixoDireito: Boolean = false,
    val tracejada: Boolean = false,
    val preenchimento: Color? = null,
)

data class Faixa(val de: Float, val ate: Float, val cor: Color)

data class SerieBarras(val valores: List<Float?>, val cor: Color, val nome: String)

private fun Modifier.consultar(cursor: MutableState<Float?>) =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull() ?: continue
                when (event.type) {
                    PointerEventType.Exit -> cursor.value = null
                    PointerEventType.Enter, PointerEventType.Move, PointerEventType.Press ->
                        cursor.value = change.position.x
                }
            }
        }
    }

private fun DrawScope.detalhe(medidor: TextMeasurer, x: Float, linhas: List<String>) {
    val texto = medidor.measure(linhas.joinToString("\n"),
        TextStyle(color = Cores.Texto, fontSize = 12.sp, lineHeight = 17.sp))
    val margem = 9.dp.toPx()
    val largura = texto.size.width + margem * 2
    val altura = texto.size.height + margem * 2
    val esquerda = (if (x + margem + largura < size.width) x + margem else x - margem - largura)
        .coerceAtLeast(0f)
    drawLine(Cores.Texto.copy(alpha = .65f), Offset(x, 0f), Offset(x, size.height - 18.dp.toPx()), 1.dp.toPx())
    val canto = Offset(esquerda, margem)
    drawRoundRect(Cores.Fundo.copy(alpha = .97f), canto, Size(largura, altura), CornerRadius(margem))
    drawRoundRect(Cores.Mutado, canto, Size(largura, altura), CornerRadius(margem), style = Stroke(1.dp.toPx()))
    drawText(texto, topLeft = canto + Offset(margem, margem))
}

private val estiloEixo = TextStyle(color = Cores.Mutado, fontSize = 10.sp)

private fun DrawScope.texto(
    medidor: TextMeasurer,
    texto: String,
    ancora: Offset,
    alinhX: Float,
    alinhY: Float,
) {
    val r = medidor.measure(texto, estiloEixo)
    drawText(r, topLeft = Offset(ancora.x - r.size.width * alinhX, ancora.y - r.size.height * alinhY))
}

@Composable
fun GraficoLinha(
    series: List<Serie>,
    xMin: Float,
    xMax: Float,
    yEsq: ClosedFloatingPointRange<Float>,
    rotuloX: (Float) -> String,
    rotuloYEsq: (Float) -> String,
    modifier: Modifier = Modifier,
    yDir: ClosedFloatingPointRange<Float>? = null,
    rotuloYDir: (Float) -> String = { "" },
    faixas: List<Faixa> = emptyList(),
    marcadoresX: List<Float> = emptyList(),
    previsaoDesdeX: Float? = null,
    divisoesX: Int = 6,
    detalheX: (Float) -> String = rotuloX,
) {
    val medidor = rememberTextMeasurer()
    val cursor = remember { mutableStateOf<Float?>(null) }
    Canvas(modifier.fillMaxSize().consultar(cursor).semantics {
        contentDescription = "Gráfico de " + series.joinToString { it.nome }
    }) {
        val pl = 42.dp.toPx()
        val pr = if (yDir != null) 38.dp.toPx() else 10.dp.toPx()
        val pt = 8.dp.toPx()
        val pb = 18.dp.toPx()
        val w = size.width - pl - pr
        val h = size.height - pt - pb
        if (w <= 0f || h <= 0f || xMax <= xMin) return@Canvas

        fun px(x: Float) = pl + (x - xMin) / (xMax - xMin) * w
        fun py(y: Float, direito: Boolean = false): Float {
            val r = if (direito && yDir != null) yDir else yEsq
            return pt + h - (y - r.start) / (r.endInclusive - r.start) * h
        }

        faixas.forEach { f ->
            val y1 = py(min(f.ate, yEsq.endInclusive))
            val y2 = py(max(f.de, yEsq.start))
            drawRect(f.cor, Offset(pl, y1), Size(w, y2 - y1))
        }
        previsaoDesdeX?.let { xp ->
            val x = px(xp.coerceIn(xMin, xMax))
            drawRect(Cores.Roxo.copy(alpha = 0.07f), Offset(x, pt), Size(pl + w - x, h))
        }

        for (k in 0..4) {
            val v = yEsq.start + (yEsq.endInclusive - yEsq.start) * k / 4f
            val y = py(v)
            drawLine(Cores.Linha, Offset(pl, y), Offset(pl + w, y), 1f)
            texto(medidor, rotuloYEsq(v), Offset(pl - 5.dp.toPx(), y), 1f, 0.5f)
            if (yDir != null) {
                val vr = yDir.start + (yDir.endInclusive - yDir.start) * k / 4f
                texto(medidor, rotuloYDir(vr), Offset(pl + w + 5.dp.toPx(), y), 0f, 0.5f)
            }
        }
        for (k in 0..divisoesX) {
            val x = xMin + (xMax - xMin) * k / divisoesX
            val alinh = when (k) { 0 -> 0f; divisoesX -> 1f; else -> 0.5f }
            texto(medidor, rotuloX(x), Offset(px(x), size.height), alinh, 1f)
        }

        clipRect(pl, pt, pl + w, pt + h) {
            series.forEach { s ->
                if (s.pontos.size < 2) return@forEach
                val path = Path()
                s.pontos.forEachIndexed { i, p ->
                    val x = px(p.x)
                    val y = py(p.y, s.eixoDireito)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                s.preenchimento?.let { cor ->
                    val area = Path().apply {
                        addPath(path)
                        lineTo(px(s.pontos.last().x), pt + h)
                        lineTo(px(s.pontos.first().x), pt + h)
                        close()
                    }
                    drawPath(area, Brush.verticalGradient(listOf(cor, Color.Transparent), startY = pt, endY = pt + h))
                }
                drawPath(
                    path,
                    s.cor,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        join = StrokeJoin.Round,
                        pathEffect = if (s.tracejada) PathEffect.dashPathEffect(floatArrayOf(12f, 9f)) else null,
                    ),
                )
            }
            marcadoresX.filter { it in xMin..xMax }.forEach { mx ->
                val x = px(mx)
                drawLine(
                    Cores.Azul.copy(alpha = 0.5f),
                    Offset(x, pt),
                    Offset(x, pt + h),
                    1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)),
                )
                drawCircle(Cores.Azul, 4.dp.toPx(), Offset(x, pt + 6.dp.toPx()))
            }
        }
        if (series.all { it.pontos.isEmpty() }) {
            texto(medidor, "Sem leituras", center, .5f, .5f)
        }
        cursor.value?.let { mouse ->
            val alvo = xMin + ((mouse - pl) / w).coerceIn(0f, 1f) * (xMax - xMin)
            val ponto = series.asSequence().flatMap { it.pontos.asSequence() }
                .filter { it.x in xMin..xMax }.minByOrNull { abs(it.x - alvo) } ?: return@let
            val x = px(ponto.x)
            val linhas = mutableListOf(detalheX(ponto.x))
            series.forEach { s ->
                s.pontos.firstOrNull { it.x == ponto.x }?.let { p ->
                    drawCircle(s.cor, 4.dp.toPx(), Offset(x, py(p.y, s.eixoDireito)))
                    linhas.add("${s.nome}  ${p.y.fmt(if (s.unidade == "kPa") 2 else 1)} ${s.unidade}")
                }
            }
            detalhe(medidor, x, linhas)
        }
    }
}

@Composable
fun GraficoBarras(
    rotulos: List<String>,
    series: List<SerieBarras>,
    yMax: Float,
    modifier: Modifier = Modifier,
    previsaoDesde: Int? = null,
) {
    val medidor = rememberTextMeasurer()
    val cursor = remember { mutableStateOf<Float?>(null) }
    Canvas(modifier.fillMaxSize().consultar(cursor).semantics {
        contentDescription = "Gráfico de " + series.joinToString { it.nome }
    }) {
        val pl = 42.dp.toPx()
        val pr = 10.dp.toPx()
        val pt = 8.dp.toPx()
        val pb = 18.dp.toPx()
        val w = size.width - pl - pr
        val h = size.height - pt - pb
        val n = rotulos.size
        if (w <= 0f || h <= 0f || n == 0 || yMax <= 0f) return@Canvas
        val gw = w / n
        val bw = min(24.dp.toPx(), gw / (series.size + 1))

        for (k in 0..4) {
            val v = yMax * k / 4f
            val y = pt + h - v / yMax * h
            drawLine(Cores.Linha, Offset(pl, y), Offset(pl + w, y), 1f)
            texto(medidor, v.toInt().toString(), Offset(pl - 5.dp.toPx(), y), 1f, 0.5f)
        }
        rotulos.forEachIndexed { i, rotulo ->
            val cx = pl + gw * i + gw / 2
            texto(medidor, rotulo, Offset(cx, size.height), 0.5f, 1f)
            val previsao = previsaoDesde != null && i >= previsaoDesde
            if (previsao) drawRect(Cores.Roxo.copy(alpha = 0.07f), Offset(pl + gw * i, pt), Size(gw, h))
            series.forEachIndexed serie@{ k, s ->
                val v = s.valores.getOrNull(i) ?: return@serie
                val x = cx - series.size * bw / 2 + k * bw
                val topo = pt + h - (v / yMax).coerceIn(0f, 1f) * h
                drawRect(
                    s.cor.copy(alpha = if (previsao) 0.45f else 1f),
                    Offset(x + 1.dp.toPx(), topo),
                    Size(bw - 2.dp.toPx(), pt + h - topo),
                )
            }
        }
        cursor.value?.let { mouse ->
            val i = ((mouse - pl) / gw).toInt().coerceIn(0, n - 1)
            val linhas = listOf(rotulos[i]) + series.map { s ->
                val valor = s.valores.getOrNull(i)?.let { "${it.fmt()} mL" } ?: "—"
                "${s.nome}  $valor"
            }
            detalhe(medidor, pl + gw * (i + .5f), linhas)
        }
    }
}
