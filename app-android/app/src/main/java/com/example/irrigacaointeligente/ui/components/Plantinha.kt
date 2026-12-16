package com.example.irrigacaointeligente.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale

enum class Plantinha(val destaque: Color, val vaso: Color) {
    CACTO(Color(0xFFFFC477), Color(0xFFF69A5B)),
    FLOR(Color(0xFFFF9BB4), Color(0xFFC1A5FF)),
    FOLHAGEM(Color(0xFF79E5B0), Color(0xFF6ADBCD)),
    BROTO(Color(0xFFC5E888), Color(0xFFFFC55D));

    companion object {
        fun para(nome: String, tipo: String): Plantinha {
            val texto = "$tipo $nome".lowercase()
            return when {
                listOf("cact", "suculent", "babosa").any(texto::contains) -> CACTO
                listOf("ornamental", "flor", "rosa", "orquídea", "ixória", "violeta")
                    .any(texto::contains) -> FLOR
                listOf("hortali", "folh", "samambaia", "erva", "manjericão", "hortelã")
                    .any(texto::contains) -> FOLHAGEM
                else -> BROTO
            }
        }
    }
}

private val verde = Color(0xFF42BF83)
private val lima = Color(0xFFBCE978)
private val musgo = Color(0xFF19866A)
private val tinta = Color(0xFF192D34)

// Desenho vetorial em uma prancheta de 100 × 100, compartilhado pelo painel e pelos cartões.
@Composable
fun Vaso(planta: Plantinha, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            drawOval(Color.Black.copy(alpha = .19f), Offset(19f, 88f), Size(62f, 9f))
            when (planta) {
                Plantinha.CACTO -> cacto()
                Plantinha.FLOR -> {
                    for ((x, y) in listOf(30f to 32f, 70f to 34f, 51f to 20f)) {
                        drawLine(verde, Offset(50f, 64f), Offset(x, y), 4f)
                    }
                    folha(-70f, 34f, verde)
                    folha(70f, 32f, lima)
                    flor(29f, 33f, 13f, Color(0xFFFF9279))
                    flor(71f, 34f, 12f, Color(0xFFFFAACB))
                    flor(51f, 20f, 16f, Color(0xFFFF678C))
                }
                Plantinha.FOLHAGEM -> {
                    folha(-43f, 48f, verde)
                    folha(46f, 46f, musgo)
                    folha(8f, 55f, lima)
                    folha(-69f, 37f, lima)
                    folha(73f, 39f, verde)
                    folha(-15f, 34f, verde)
                }
                Plantinha.BROTO -> {
                    drawLine(verde, Offset(50f, 64f), Offset(50f, 36f), 5f, StrokeCap.Round)
                    folha(-57f, 40f, verde, 41f)
                    folha(43f, 43f, lima, 41f)
                }
            }

            val corpo =
                Path().apply {
                    moveTo(27f, 63f)
                    lineTo(73f, 63f)
                    lineTo(69f, 86f)
                    quadraticTo(68f, 92f, 61f, 92f)
                    lineTo(39f, 92f)
                    quadraticTo(32f, 92f, 31f, 86f)
                    close()
                }
            drawPath(corpo, planta.vaso)
            drawPath(
                corpo,
                Brush.horizontalGradient(
                    listOf(
                        Color.Black.copy(.15f),
                        Color.Transparent,
                        Color.White.copy(.16f),
                        Color.Black.copy(.14f),
                    ),
                    27f,
                    73f,
                ),
            )
            drawLine(tinta.copy(.13f), Offset(30f, 69f), Offset(70f, 69f), 4f)
            drawRoundRect(planta.vaso, Offset(23f, 58f), Size(54f, 11f), CornerRadius(4f))
            drawLine(
                Color.White.copy(.43f),
                Offset(28f, 61f),
                Offset(44f, 61f),
                2f,
                StrokeCap.Round,
            )
            for (x in listOf(41f, 59f)) {
                drawCircle(tinta, 2.1f, Offset(x, 78f))
                drawCircle(Color.White, .65f, Offset(x + .6f, 77.3f))
                drawOval(Color(0xAAFF787F), Offset(x - 3f, 81f), Size(6f, 3f))
            }
            drawArc(
                tinta,
                15f,
                150f,
                false,
                Offset(46.8f, 77f),
                Size(6.4f, 6f),
                style = Stroke(1.7f, cap = StrokeCap.Round),
            )
        }
    }
}

private fun DrawScope.folha(angulo: Float, altura: Float, cor: Color, base: Float = 61f) {
    rotate(angulo, Offset(50f, base)) {
        val ponta = base - altura
        val meio = base - altura * .48f
        val largura = altura * .34f
        val folha =
            Path().apply {
                moveTo(50f, base)
                cubicTo(50f - largura, base - 4f, 50f - largura, meio, 50f, ponta)
                cubicTo(50f + largura, meio, 50f + largura, base - 4f, 50f, base)
            }
        drawPath(folha, Brush.verticalGradient(listOf(cor, musgo), ponta, base + 5f))
        drawLine(
            Color.White.copy(.42f),
            Offset(50f, base - 2f),
            Offset(50f, ponta + 9f),
            1.6f,
            StrokeCap.Round,
        )
    }
}

private fun DrawScope.flor(x: Float, y: Float, raio: Float, cor: Color) {
    val centro = Offset(x, y)
    repeat(5) {
        rotate(72f * it, centro) { drawCircle(cor, raio * .48f, Offset(x, y - raio * .56f)) }
    }
    drawCircle(Color(0xFFFFDA66), raio * .36f, centro)
    drawCircle(Color(0xFFFFF1AE), raio * .14f, centro - Offset(1f, 1f))
}

private fun DrawScope.cacto() {
    val bracos =
        Path().apply {
            moveTo(24f, 32f)
            quadraticTo(22f, 52f, 48f, 46f)
            moveTo(52f, 52f)
            quadraticTo(78f, 54f, 76f, 26f)
        }
    drawPath(bracos, verde, style = Stroke(13f, cap = StrokeCap.Round))
    drawRoundRect(
        Brush.horizontalGradient(listOf(lima, verde, musgo), 36f, 65f),
        Offset(36f, 12f),
        Size(28f, 50f),
        CornerRadius(14f),
    )
    for (x in listOf(43f, 50f, 57f)) {
        drawLine(musgo.copy(.48f), Offset(x, 24f), Offset(x, 57f), 1.5f, StrokeCap.Round)
        for (y in listOf(28f, 39f, 50f)) drawCircle(
            Color(0xFFFFF3B9),
            1.3f,
            Offset(x, y + if (x == 50f) 4f else 0f),
        )
    }
    flor(57f, 13f, 9f, Color(0xFFFF8D95))
}
