package com.tarikbulbul.horoz.ekran

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

private val USTLER = listOf(Color(0xFF0E1530), Color(0xFF3A3572), Color(0xFF5E7CC4), Color(0xFF63BDF0))
private val ALTLAR = listOf(Color(0xFF26376B), Color(0xFFE88A6E), Color(0xFFFFCB8E), Color(0xFFFFF3D2))
private val TEPE = listOf(Color(0xFF182347), Color(0xFF4A3D66), Color(0xFF5B8A6A), Color(0xFF6DB66B))
private val TEPE_ON = listOf(Color(0xFF10193A), Color(0xFF372D55), Color(0xFF427458), Color(0xFF4E9E58))

private fun ara(l: List<Color>, t: Float): Color {
    val k = t.coerceIn(0f, 1f) * (l.size - 1)
    val i = k.toInt().coerceAtMost(l.size - 2)
    return lerp(l[i], l[i + 1], k - i)
}

/** Gökyüzü. t: 0 gece, 1 gündüz. Alarm ilerledikçe gün doğar. */
@Composable
fun Gokyuzu(t: Float, modifier: Modifier = Modifier, tepe: Boolean = true) {
    val g by animateFloatAsState(t, tween(1400), label = "gun")
    val yildiz = remember { Random(4).let { r -> List(46) { Triple(r.nextFloat(), r.nextFloat() * 0.75f, 1f + r.nextFloat() * 1.8f) } } }
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(ara(USTLER, g), ara(ALTLAR, g)), endY = size.height * 0.92f))
        val yr = (1f - g * 2.4f).coerceIn(0f, 1f)
        if (yr > 0f) {
            for ((x, y, r) in yildiz) drawCircle(Color.White.copy(alpha = yr * 0.8f), r * density * 0.55f, Offset(x * size.width, y * size.height))
            val m = Offset(size.width * 0.82f, (size.height * 0.17f).coerceAtLeast(84.dp.toPx()))
            val b = minOf(size.minDimension * 0.075f, 34f * density)
            val ay = Path().apply { addOval(androidx.compose.ui.geometry.Rect(m, b)) }
            val kes = Path().apply { addOval(androidx.compose.ui.geometry.Rect(m + Offset(-b * 0.5f, -b * 0.28f), b * 0.86f)) }
            drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, ay, kes), Color(0xFFFDEBB0).copy(alpha = yr))
        }
        if (g > 0.22f) {
            val k = ((g - 0.22f) / 0.78f).coerceIn(0f, 1f)
            val m = Offset(size.width * 0.8f, size.height * (0.86f - 0.68f * k))
            val b = minOf(size.minDimension * 0.095f, 44f * density)
            drawCircle(Color(0xFFFFE08A).copy(alpha = 0.28f), b * 1.75f, m)
            drawCircle(Color(0xFFFFD45E), b, m)
        }
        if (tepe) tepeler(g)
    }
}

private fun DrawScope.tepeler(g: Float) {
    val w = size.width
    val h = size.height
    fun tepe(renk: Color, y0: Float, y1: Float, y2: Float) = drawPath(
        Path().apply {
            moveTo(0f, h * y0)
            cubicTo(w * 0.28f, h * (y1 - 0.05f), w * 0.55f, h * (y1 + 0.06f), w, h * y2)
            lineTo(w, h); lineTo(0f, h); close()
        }, renk,
    )
    tepe(ara(TEPE, g), 0.84f, 0.80f, 0.78f)
    tepe(ara(TEPE_ON, g), 0.90f, 0.87f, 0.92f)
}

/** Yumurta: görev bitince çatlar, civciv çıkar. */
@Composable
fun Yumurta(catlak: Float, modifier: Modifier = Modifier, renk: Color = Color(0xFFFFF7E8), parlak: Boolean = true) {
    Canvas(modifier) {
        val o = size.minDimension / 100f
        val c = drawContext.canvas
        c.save(); c.scale(o, o)
        if (catlak >= 1f) civciv(renk) else yumurta(catlak, renk, parlak)
        c.restore()
    }
}

private fun yol(vararg n: Float) = Path().apply {
    moveTo(n[0], n[1])
    for (i in 2 until n.size step 2) lineTo(n[i], n[i + 1])
}

private fun DrawScope.yumurta(k: Float, renk: Color, parlak: Boolean) {
    val y = Path().apply {
        moveTo(50f, 6f)
        cubicTo(74f, 6f, 86f, 40f, 86f, 60f)
        cubicTo(86f, 82f, 70f, 95f, 50f, 95f)
        cubicTo(30f, 95f, 14f, 82f, 14f, 60f)
        cubicTo(14f, 40f, 26f, 6f, 50f, 6f)
        close()
    }
    drawPath(y, renk)
    if (parlak) for ((x, yy, r) in listOf(Triple(36f, 38f, 4f), Triple(62f, 30f, 3f), Triple(68f, 66f, 5f), Triple(32f, 70f, 3.5f), Triple(50f, 82f, 3f))) {
        drawCircle(Color(0xFFEBD6AE), r, Offset(x, yy))
    }
    val iz = androidx.compose.ui.graphics.drawscope.Stroke(2.6f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    val parca = listOf(
        yol(50f, 48f, 42f, 54f, 49f, 60f), yol(50f, 48f, 59f, 42f, 56f, 52f), yol(42f, 54f, 32f, 50f, 25f, 57f, 15f, 52f),
        yol(59f, 42f, 68f, 50f, 75f, 44f, 84f, 51f), yol(49f, 60f, 44f, 70f, 52f, 78f), yol(59f, 42f, 56f, 32f, 62f, 24f), yol(32f, 50f, 34f, 40f, 27f, 34f),
    )
    parca.take((k * 8f).toInt()).forEach { drawPath(it, Color(0xFF6B5A3A), style = iz) }
}

private fun DrawScope.civciv(renk: Color) {
    drawCircle(Color(0xFFFFD34D), 27f, Offset(50f, 42f))
    drawOval(Renk.murekkep, Offset(38f, 35f), Size(6.5f, 7.5f))
    drawOval(Renk.murekkep, Offset(56f, 35f), Size(6.5f, 7.5f))
    drawPath(Path().apply { moveTo(44f, 47f); lineTo(56f, 47f); lineTo(50f, 55f); close() }, Color(0xFFF08A2B))
    drawPath(
        Path().apply {
            moveTo(14f, 58f)
            for ((x, y) in listOf(24f to 66f, 33f to 57f, 42f to 66f, 50f to 57f, 58f to 66f, 67f to 57f, 76f to 66f, 86f to 58f)) lineTo(x, y)
            cubicTo(86f, 82f, 70f, 95f, 50f, 95f)
            cubicTo(30f, 95f, 14f, 82f, 14f, 58f)
            close()
        }, renk,
    )
}
