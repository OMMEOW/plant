package com.potpals.app

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The sky follows the phone's clock. All times are hours, so 18.5 is half past six in the evening. */
object Sky {
    const val SUNRISE = 6f
    const val SUNSET = 19f

    fun hour(time: LocalTime) = time.hour + time.minute / 60f + time.second / 3600f

    /** The moon is up and every plant is asleep. */
    fun isNight(hour: Float) = hour < SUNRISE || hour >= SUNSET

    /** How far the sun has travelled across the sky, 0 at sunrise and 1 at sunset. Null at night. */
    fun sun(hour: Float): Float? = if (isNight(hour)) null else (hour - SUNRISE) / (SUNSET - SUNRISE)

    /** The same for the moon, from sunset round to sunrise. Null by day. */
    fun moon(hour: Float): Float? = if (!isNight(hour)) null else ((hour - SUNSET + 24f) % 24f) / (24f - SUNSET + SUNRISE)

    private class Look(val at: Float, val top: Color, val low: Color)

    private val looks = listOf(
        Look(0f, Color(0xFF302F63), Color(0xFF4E4A8A)),
        Look(5.3f, Color(0xFF302F63), Color(0xFF4E4A8A)),
        Look(5.9f, Color(0xFFE3CBEF), Color(0xFFFFD0C4)),
        Look(7f, Color(0xFFFFDCCB), Color(0xFFFFEBC9)),
        Look(7.8f, Color(0xFFE2E0FA), Color(0xFFFFF0D8)),
        Look(8.5f, Color(0xFFCFE6FA), Color(0xFFE9F4FC)),
        Look(12.5f, Color(0xFFBFE1FC), Color(0xFFDDF1FE)),
        Look(16.5f, Color(0xFFCFE6FA), Color(0xFFFFF0D2)),
        Look(18f, Color(0xFFFFDDB3), Color(0xFFFFC4C4)),
        Look(19f, Color(0xFFD5BFEE), Color(0xFFFFBFD0)),
        Look(19.35f, Color(0xFF302F63), Color(0xFF4E4A8A)),
        Look(24f, Color(0xFF302F63), Color(0xFF4E4A8A)),
    )

    /** Sky colour at the top and just above the roofs. */
    fun colours(hour: Float): Pair<Color, Color> {
        val i = looks.indexOfLast { it.at <= hour }.coerceIn(0, looks.size - 2)
        val a = looks[i]; val b = looks[i + 1]
        val t = ((hour - a.at) / (b.at - a.at)).coerceIn(0f, 1f)
        return lerp(a.top, b.top, t) to lerp(a.low, b.low, t)
    }

    /** True when the sky is dark enough that text and status icons must turn light. */
    fun isDark(hour: Float) = colours(hour).first.luminance() < 0.25f
}

/** Lets every plant know when it is bedtime. */
val LocalNight = compositionLocalOf { false }

/** The view from the flat: sun or moon crossing the sky, clouds or stars, the neighbours' roofs and a balcony rail. */
@Composable
fun Balcony(hour: Float, modifier: Modifier) {
    val moving = motionOn()
    val time = remember { mutableFloatStateOf(0f) }
    if (moving) LaunchedEffect(Unit) {
        val start = withInfiniteAnimationFrameNanos { it }
        while (true) withInfiniteAnimationFrameNanos { time.floatValue = (it - start) / 1e9f }
    }
    val (top, low) = Sky.colours(hour)
    val dark = 1f - ((top.luminance() - 0.03f) / 0.6f).coerceIn(0f, 1f)
    Canvas(modifier) {
        val u = 1.dp.toPx()
        val t = time.floatValue
        val w = size.width
        val floor = size.height - 10 * u
        drawRect(Brush.verticalGradient(listOf(top, low), 0f, floor))
        clipRect {
            if (dark > 0.3f) for (k in 0 until 22) {
                val at = Offset(w * ((k * 37 % 100) / 100f), floor * ((k * 53 % 74) / 100f) + 4 * u)
                val twinkle = 0.45f + 0.4f * sin(t * 1.4f + k * 1.7f)
                drawCircle(Color(0xFFFFF6D6), (0.9f + k % 3 * 0.45f) * u, at, alpha = twinkle * dark)
            }
            // Both rise from behind the roofs on the left and set behind them on the right.
            fun onArc(p: Float) = Offset(w * (0.07f + 0.86f * p), floor + 6 * u - 45 * u * sqrt(1f - (2 * p - 1) * (2 * p - 1)))
            Sky.sun(hour)?.let { drawSun(onArc(it), t, u) }
            Sky.moon(hour)?.let { drawMoon(onArc(it), u) }
            for ((x0, y, s) in listOf(Triple(0.1f, 0.2f, 1f), Triple(0.62f, 0.13f, 0.75f))) {
                val span = w + 160 * u
                val x = (x0 * w + t * 5f * s * u) % span - 80 * u
                translate(x, y * size.height) { scale(s * u, Offset.Zero) { drawPath(Cloud, Color.White, alpha = 1f - 0.86f * dark) } }
            }
            drawRoofs(w, floor, u, dark)
        }
        drawRect(lerp(Color(0xFFFFF4DC), Color(0xFFB9AEDB), dark * 0.7f), Offset(0f, floor), Size(w, 10 * u))
        drawLine(Ink.Line, Offset(0f, floor), Offset(w, floor - u), 2.4f * u)
        drawLine(Ink.Line, Offset(0f, size.height - u), Offset(w, size.height), 2.4f * u)
    }
}

private fun DrawScope.drawSun(c: Offset, t: Float, u: Float) {
    val pen = Stroke(2.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    for (k in 0 until 10) {
        val a = k * 0.628f + t * 0.12f
        val way = Offset(cos(a), sin(a))
        drawLine(Ink.Line, c + way * (20.5f * u), c + way * ((23.5f + 1f * sin(t * 2f + k)) * u), 2.2f * u, StrokeCap.Round)
    }
    drawCircle(Ink.Butter, 16f * u, c + Offset(1.5f * u, 1.5f * u))
    drawCircle(Ink.Line, 16f * u, c, style = pen)
    for (x in listOf(-5.5f, 5.5f)) drawCircle(Ink.Line, 1.9f * u, c + Offset(x * u, -2.5f * u))
    drawArc(Ink.Line, 20f, 140f, false, c + Offset(-5.5f * u, -4 * u), Size(11 * u, 10 * u), style = pen)
}

private fun DrawScope.drawMoon(c: Offset, u: Float) {
    val pen = Stroke(2.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawCircle(Color(0xFFFFF3CF), 26f * u, c, alpha = 0.16f)
    drawCircle(Color(0xFFFFF3CF), 16f * u, c + Offset(1.2f * u, 1.2f * u))
    drawCircle(Color(0xFFF3DFAE), 3.2f * u, c + Offset(9 * u, -8 * u))
    drawCircle(Color(0xFFF3DFAE), 2.2f * u, c + Offset(-10 * u, 8 * u))
    drawCircle(Ink.Line, 16f * u, c, style = pen)
    for (x in listOf(-9.5f, 2.5f)) drawArc(Ink.Line, 20f, 140f, false, c + Offset(x * u, -5.5f * u), Size(7 * u, 6 * u), style = pen)
    drawArc(Ink.Line, 30f, 120f, false, c + Offset(-3.5f * u, 1.5f * u), Size(7 * u, 6 * u), style = pen)
}

private fun DrawScope.drawRoofs(w: Float, floor: Float, u: Float, dark: Float) {
    val colours = listOf(Ink.Blush, Ink.Lilac, Color(0xFFFFD9BF), Ink.Mint, Color(0xFFFFEDB8))
    val heights = listOf(26f, 17f, 29f, 14f, 24f, 12f, 18f, 26f, 15f)
    var x = -8 * u
    var k = 0
    while (x < w) {
        val bw = (52f + (k * 17) % 22) * u
        val h = heights[k % heights.size] * u
        drawRect(lerp(colours[k % colours.size], Color(0xFF6A62A8), dark * 0.6f), Offset(x + 2 * u, floor - h + 2 * u), Size(bw, h))
        drawLine(Ink.Line, Offset(x, floor), Offset(x + u, floor - h), 2.2f * u, StrokeCap.Round)
        drawLine(Ink.Line, Offset(x + u, floor - h), Offset(x + bw, floor - h - u), 2.2f * u, StrokeCap.Round)
        drawLine(Ink.Line, Offset(x + bw, floor - h - u), Offset(x + bw, floor), 2.2f * u, StrokeCap.Round)
        if (h > 23 * u) for (side in 0..1) {
            val at = Offset(x + bw * (if (side == 0) 0.24f else 0.6f), floor - h + 7 * u)
            // After dark some neighbours still have a light on.
            val glass = if ((k + side) % 3 == 0) lerp(Color.White, Color(0xFF4B4785), dark) else lerp(Color.White, Color(0xFFFFE08A), dark)
            drawRoundRect(glass, at, Size(9 * u, 10 * u), CornerRadius(2 * u))
            drawRoundRect(Ink.Line, at, Size(9 * u, 10 * u), CornerRadius(2 * u), Stroke(1.6f * u))
        }
        x += bw; k++
    }
}

private val Cloud = Path().apply {
    moveTo(8f, 30f); cubicTo(-6f, 30f, -4f, 12f, 12f, 14f); cubicTo(14f, -2f, 38f, -4f, 42f, 10f)
    cubicTo(56f, 2f, 70f, 12f, 64f, 20f); cubicTo(74f, 22f, 72f, 30f, 62f, 30f); close()
}
