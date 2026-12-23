package com.potpals.app

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Ink {
    val Line = Color(0xFF3A2F55)
    val Soft = Color(0xFF5C5276)
    val Page = Color(0xFFEDF7F1)
    val Paper = Color(0xFFFFFFFF)
    val Sky = Color(0xFFCFE6FA)
    val Butter = Color(0xFFFFE08A)
    val Water = Color(0xFFA9D6F5)
    val Mint = Color(0xFFBFE8C5)
    val Blush = Color(0xFFFFC2D1)
    val Lilac = Color(0xFFDCD0F5)
}

@OptIn(ExperimentalTextApi::class)
private fun face(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Grandstander has the hand-lettered bounce; Atkinson Hyperlegible was drawn for easy reading. */
val Display = FontFamily(face(R.font.grandstander, 700))
val Body = FontFamily(face(R.font.atkinson, 400), face(R.font.atkinson, 700))

object Type {
    val Title = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, color = Ink.Line)
    val Heading = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 30.sp, color = Ink.Line)
    val Button = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 25.sp, color = Ink.Line)
    val Text = TextStyle(fontFamily = Body, fontSize = 19.sp, lineHeight = 27.sp, color = Ink.Line)
    val Strong = Text.copy(fontWeight = FontWeight.Bold)
    val Quiet = Text.copy(fontSize = 18.sp, lineHeight = 25.sp, color = Ink.Soft)
}

@Composable
fun PotPalsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Ink.Line, onPrimary = Ink.Paper, background = Ink.Page, onBackground = Ink.Line,
            surface = Ink.Paper, onSurface = Ink.Line, onSurfaceVariant = Ink.Soft, outline = Ink.Line,
            surfaceContainerHigh = Ink.Paper, secondaryContainer = Ink.Lilac, onSecondaryContainer = Ink.Line,
        ),
        typography = Typography(bodyLarge = Type.Text, bodyMedium = Type.Text, bodySmall = Type.Quiet.copy(fontSize = 16.sp, lineHeight = 20.sp), labelLarge = Type.Strong, headlineSmall = Type.Heading),
    ) { CompositionLocalProvider(LocalTextStyle provides Type.Text, content = content) }
}

/** False when the person has turned animations off in the phone's accessibility settings. */
@Composable
fun motionOn(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/** A rounded box whose sides bow a little, as if drawn in one go with a felt pen. */
private fun handDrawnBox(size: Size, r: Float, bow: Float, seed: Int): Path {
    val b = { i: Int -> bow * (((seed * 7 + i * 5) % 9) / 4f - 1f) }
    val w = size.width
    val h = size.height
    return Path().apply {
        moveTo(r, 0f)
        quadraticTo(w / 2, b(1), w - r * 1.15f, 0f)
        quadraticTo(w, 0f, w, r * 0.95f)
        quadraticTo(w + b(2), h / 2, w, h - r)
        quadraticTo(w, h, w - r * 0.9f, h)
        quadraticTo(w / 2, h + b(3), r * 1.1f, h)
        quadraticTo(0f, h, 0f, h - r * 0.9f)
        quadraticTo(b(4), h / 2, 0f, r)
        quadraticTo(0f, 0f, r, 0f)
        close()
    }
}

/** The colour sits slightly off the outline, like a marker filling in a sketch. */
fun Modifier.sketchBox(fill: Color, seed: Int = 1, radius: Float = 24f, line: Boolean = true) = drawBehind {
    val path = handDrawnBox(size, minOf(radius.dp.toPx(), size.minDimension / 2.1f), 2.dp.toPx(), seed)
    val shift = if (line) 3.dp.toPx() else 0f
    translate(shift, shift) { drawPath(path, fill) }
    if (line) drawPath(path, Ink.Line, style = Stroke(2.2.dp.toPx(), join = StrokeJoin.Round))
}

/** A press squashes the drawing a little instead of flashing a grey box behind it. Put it before sketchBox. */
@Composable
fun Modifier.squish(press: MutableInteractionSource, by: Float = 0.96f): Modifier {
    val down by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) by else 1f, spring(0.4f, 700f), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** A tappable hand-drawn box. */
@Composable
fun Modifier.sketchTap(fill: Color, seed: Int, radius: Float, label: String? = null, role: Role? = Role.Button, onClick: () -> Unit): Modifier {
    val press = remember { MutableInteractionSource() }
    return squish(press).sketchBox(fill, seed, radius).clickable(press, null, onClickLabel = label, role = role, onClick = onClick)
}

@Composable
fun SketchButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Ink.Butter,
    icon: Doodle? = null,
    enabled: Boolean = true,
) {
    val press = remember { MutableInteractionSource() }
    Row(
        modifier
            .squish(press)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .sketchBox(fill, seed = text.length)
            .clickable(press, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        if (icon != null) DoodleIcon(icon)
        Text(text, style = Type.Button, textAlign = TextAlign.Center)
    }
}

/** A choice in a list. The tick, not only the colour, shows what is picked. */
@Composable
fun SketchChoice(text: String, picked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .sketchTap(if (picked) Ink.Mint else Ink.Paper, text.length, 18f, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), style = if (picked) Type.Strong else Type.Text)
        if (picked) DoodleIcon(Doodle.Check)
    }
}

@Composable
fun TopRow(title: String, onBack: () -> Unit, backLabel: String = "Back") {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Row(
            Modifier.sketchTap(Ink.Paper, 3, 18f, onClick = onBack)
                .heightIn(min = 52.dp).padding(horizontal = 14.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            DoodleIcon(Doodle.Back)
            Text(backLabel, style = Type.Strong)
        }
        Text(title, Modifier.weight(1f), style = Type.Heading)
    }
}

enum class Doodle { Drop, Food, Bell, Back, Plus, Check, Pencil, Camera, Family }

/** Always sits beside a text label, so screen readers can skip it. */
@Composable
fun DoodleIcon(kind: Doodle, modifier: Modifier = Modifier) {
    Spacer(modifier.size(26.dp).drawBehind {
        scale(size.width / 24f, Offset.Zero) {
            val pen = Stroke(2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun shape(fill: Color?, build: Path.() -> Unit) {
                val p = Path().apply(build)
                if (fill != null) translate(1f, 1f) { drawPath(p, fill) }
                drawPath(p, Ink.Line, style = pen)
            }
            when (kind) {
                Doodle.Drop -> shape(Color(0xFFE3F3FF)) {
                    moveTo(12f, 2.5f); cubicTo(15f, 8f, 19f, 11f, 18.6f, 15.5f)
                    cubicTo(18f, 23.5f, 6f, 23.5f, 5.4f, 15.5f); cubicTo(5f, 11f, 9.5f, 8f, 12f, 2.5f); close()
                }
                Doodle.Food -> {
                    shape(Color(0xFFFFF3C9)) { moveTo(6f, 8f); lineTo(18f, 8f); lineTo(19.5f, 21f); lineTo(4.5f, 21f); close() }
                    shape(null) { moveTo(7f, 7.5f); lineTo(5.5f, 3.5f); lineTo(18.5f, 3.5f); lineTo(17f, 7.5f) }
                    shape(Ink.Mint) { moveTo(12f, 18f); quadraticTo(7.5f, 15f, 12f, 11f); quadraticTo(16.5f, 15f, 12f, 18f); close() }
                }
                Doodle.Bell -> {
                    shape(Ink.Butter) {
                        moveTo(4f, 17.5f); quadraticTo(6.5f, 15f, 6.5f, 10f); cubicTo(6.8f, 2.5f, 17.2f, 2.5f, 17.5f, 10f)
                        quadraticTo(17.5f, 15f, 20f, 17.5f); close()
                    }
                    shape(null) { moveTo(10f, 20.5f); quadraticTo(12f, 22.5f, 14f, 20.5f) }
                }
                Doodle.Back -> shape(null) { moveTo(20f, 12f); quadraticTo(12f, 11.2f, 4f, 12f); moveTo(10.5f, 5.5f); lineTo(4f, 12f); lineTo(10.5f, 18.5f) }
                Doodle.Plus -> shape(null) { moveTo(12f, 4f); quadraticTo(12.6f, 12f, 12f, 20f); moveTo(4f, 12f); quadraticTo(12f, 11.4f, 20f, 12f) }
                Doodle.Check -> shape(null) { moveTo(4f, 13f); lineTo(9.5f, 18.5f); quadraticTo(13f, 10f, 20.5f, 5f) }
                Doodle.Camera -> {
                    shape(Ink.Lilac) { moveTo(3f, 8f); lineTo(8f, 7.5f); lineTo(9.5f, 4.5f); lineTo(14.5f, 4.5f); lineTo(16f, 7.5f); lineTo(21f, 8f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close() }
                    drawCircle(Ink.Paper, 3.8f, Offset(12f, 13.3f)); drawCircle(Ink.Line, 3.8f, Offset(12f, 13.3f), style = pen)
                }
                Doodle.Family -> for ((x, top, w) in listOf(Triple(2.5f, 9f, 11f), Triple(13.5f, 13f, 8f))) {
                    shape(Ink.Blush) { moveTo(x, top); lineTo(x + w, top); lineTo(x + w * 0.82f, 21f); lineTo(x + w * 0.18f, 21f); close() }
                    shape(null) { moveTo(x + w / 2, top); quadraticTo(x + w * 0.45f, top - 3f, x + w * 0.55f, top - 6f) }
                }
                Doodle.Pencil -> shape(Ink.Butter) { moveTo(4f, 20f); lineTo(5.5f, 14.5f); lineTo(16f, 4f); lineTo(20f, 8f); lineTo(9.5f, 18.5f); close() }
            }
        }
    })
}
