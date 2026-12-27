package com.tarikbulbul.horoz.ekran

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

/** Horozun yüzü. goz: açıklık, gaga: ağız açıklığı, kas: -1 üzgün, 1 kızgın. */
data class Yuz(
    val goz: Float = 1f,
    val gaga: Float = 0.35f,
    val kas: Float = 0f,
    val mutlu: Boolean = false,
    val iri: Float = 1f,
    val gozyasi: Boolean = false,
    val egim: Float = 0f,
) {
    companion object {
        val UYKU = Yuz(goz = 0f, gaga = 0f)
        val OTUS = Yuz(gaga = 1f)
        val MUTLU = Yuz(mutlu = true, gaga = 0.6f)
    }
}

private class Yollar {
    private fun y(s: String): Path = PathParser().parsePathString(s).toPath()
    val kuyruk = listOf(
        Triple(y("M168 176 C206 170 222 138 212 104"), Color(0xFF2E9C8F), 17f),
        Triple(y("M168 186 C200 190 226 170 226 140"), Color(0xFFE2703A), 15f),
        Triple(y("M164 166 C192 154 200 124 188 96"), Color(0xFF4C6FBF), 15f),
    )
    val ayak = listOf(98, 142).map { y("M$it 206 V226 M$it 226 l-14 6 M$it 226 v8 M$it 226 l14 6") }
    val govde = y("M120 50 C156 50 170 78 170 108 C186 132 190 158 180 180 C170 206 146 214 120 214 C94 214 70 206 60 180 C50 158 54 132 70 108 C70 78 84 50 120 50Z")
    val karin = y("M80 196 C92 210 148 210 160 196 C150 212 138 214 120 214 C102 214 90 212 80 196Z")
    val kanatSol = y("M62 134 C40 146 38 178 54 192 C70 188 78 164 74 142Z")
    val kanatSag = y("M178 134 C200 146 202 178 186 192 C170 188 162 164 166 142Z")
    val sakal = y("M112 0 C104 6 105 20 113 21 C120 21 120 10 118 0Z M128 0 C136 6 135 20 127 21 C120 21 120 10 122 0Z")
    val tuyler = y("M98 170 q8 8 16 0 M126 170 q8 8 16 0 M112 186 q8 8 16 0")
    val ust = y("M120 100 L139 115 Q120 124 101 115Z")
}

/** 240 x 240 birimlik tuvale çizilen horoz. yakin: yalnızca başı. */
@Composable
fun HorozCizim(modifier: Modifier = Modifier, yuz: Yuz = Yuz(), kanat: Float = 0f, yakin: Boolean = false) {
    val y = remember { Yollar() }
    Canvas(modifier) {
        val o = size.minDimension / if (yakin) 158f else 240f
        if (yakin) clipRect { scale(o, o, Offset.Zero) { translate(-41f, -8f) { ciz(y, yuz, kanat) } } }
        else scale(o, o, Offset.Zero) { ciz(y, yuz, kanat) }
    }
}

private fun DrawScope.ciz(y: Yollar, f: Yuz, kanat: Float) {
    for ((yol, renk, kalin) in y.kuyruk) drawPath(yol, renk, style = Stroke(kalin, cap = StrokeCap.Round))
    for (a in y.ayak) drawPath(a, Color(0xFFF0A030), style = Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    rotate(f.egim, Offset(120f, 190f)) {
        for ((x, yy, r) in listOf(Triple(99f, 42f, 15f), Triple(121f, 32f, 18f), Triple(143f, 43f, 15f))) drawCircle(Renk.ibik, r, Offset(x, yy))
        drawRoundRect(Renk.ibik, Offset(88f, 42f), Size(66f, 22f), CornerRadius(10f))
        drawPath(y.govde, Renk.tuy)
        drawPath(y.karin, Color(0xFFF1E2C4))
        rotate(kanat * 38f, Offset(68f, 138f)) { drawPath(y.kanatSol, Renk.tuyGolge) }
        rotate(-kanat * 38f, Offset(172f, 138f)) { drawPath(y.kanatSag, Renk.tuyGolge) }
        drawPath(y.tuyler, Color(0xFFEBD6AE), style = Stroke(4f, cap = StrokeCap.Round))
        drawCircle(Color(0x80F58F7C), 9f, Offset(82f, 114f))
        drawCircle(Color(0x80F58F7C), 9f, Offset(158f, 114f))
        yuzCiz(y, f)
    }
}

private fun DrawScope.yuzCiz(y: Yollar, f: Yuz) {
    val cizgi = Stroke(5f, cap = StrokeCap.Round)
    for (x in listOf(97f, 143f)) {
        val r = 8f * f.iri
        when {
            f.mutlu -> drawArc(Renk.murekkep, 200f, 140f, false, Offset(x - 10f, 91f), Size(20f, 18f), style = cizgi)
            f.goz < 0.15f -> drawArc(Renk.murekkep, 20f, 140f, false, Offset(x - 10f, 86f), Size(20f, 16f), style = cizgi)
            else -> {
                if (f.iri > 1.15f) {
                    drawCircle(Color.White, r + 6f, Offset(x, 98f))
                    drawCircle(Renk.murekkep, r + 6f, Offset(x, 98f), style = Stroke(3f))
                }
                val h = r * f.goz.coerceIn(0.2f, 1f)
                drawOval(Renk.murekkep, Offset(x - r, 98f - h), Size(2 * r, 2 * h))
                if (f.goz > 0.5f) drawCircle(Color.White, 2.6f * f.iri, Offset(x + 3f, 95f))
            }
        }
        if (f.kas != 0f) {
            val ic = if (x < 120f) 1f else -1f
            drawLine(Renk.murekkep, Offset(x - ic * 11f, 80f - f.kas * 6f), Offset(x + ic * 11f, 80f + f.kas * 6f), 5.5f, StrokeCap.Round)
        }
    }
    val ac = f.gaga.coerceIn(0f, 1f) * 24f
    val alt = Path().apply {
        moveTo(104f, 117f)
        quadraticTo(120f, 124f + ac * 1.3f, 136f, 117f)
        quadraticTo(120f, 124f, 104f, 117f)
        close()
    }
    kaydirCiz(y.sakal, Renk.ibik, ac * 0.55f + 123f)
    if (ac > 8f) drawPath(alt, Color(0xFF9C2B2B))
    drawPath(alt, Renk.gagaKoyu, style = Stroke(5f, join = StrokeJoin.Round))
    if (ac <= 8f) drawPath(alt, Renk.gagaKoyu)
    drawPath(y.ust, Renk.gaga)
    drawPath(y.ust, Renk.gaga, style = Stroke(5f, join = StrokeJoin.Round))
    if (f.gozyasi) for (x in listOf(90f, 150f)) drawCircle(Color(0xFF55B4E8), 5.5f, Offset(x, 119f))
}

private fun DrawScope.kaydirCiz(p: Path, c: Color, asagi: Float) {
    drawContext.canvas.save()
    drawContext.canvas.translate(0f, asagi)
    drawPath(p, c)
    drawContext.canvas.restore()
}
