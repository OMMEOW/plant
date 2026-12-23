package com.potpals.app

import android.graphics.PathMeasure
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * Every plant is drawn in a 240 x 300 space. The pot carries the face; the species grows out of
 * its rim at (120, 172). Each outline is redrawn three times with a small wobble and the versions
 * are cycled, which gives the "boiling line" look of hand-drawn animation.
 */

class Sketch(val shape: Path, seed: Int, amp: Float = 1.1f) {
    val lines: List<Path> = List(3) { wobble(shape, amp, seed * 3 + it) }
}

private fun wobble(src: Path, amp: Float, seed: Int): Path {
    val measure = PathMeasure(src.asAndroidPath(), false)
    val out = Path()
    val p = FloatArray(2)
    val steps = (measure.length / 5f).toInt().coerceAtLeast(6)
    for (i in 0..steps) {
        val d = measure.length * i / steps
        measure.getPosTan(d, p, null)
        // Fade to nothing at both ends so closed shapes meet cleanly.
        val fade = minOf(1f, minOf(d, measure.length - d) / 10f)
        val x = p[0] + amp * fade * (sin(d * 0.13f + seed * 2.1f) + sin(d * 0.21f + seed * 4.7f)) / 1.6f
        val y = p[1] + amp * fade * (sin(d * 0.11f + seed * 3.3f) + sin(d * 0.19f + seed * 1.9f)) / 1.6f
        if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
    }
    if (measure.isClosed) out.close()
    return out
}

/** One leaf, petal or fruit. It is drawn pointing up from its own base, then turned to [angle]. */
class Part(
    val x: Float, val y: Float, val angle: Float,
    val sketch: Sketch, val fill: Color,
    val detail: Path? = null, val detailColor: Color = Ink.Line.copy(alpha = 0.35f), val detailWidth: Float = 2f,
    val stiff: Boolean = false,
)

class PlantArt(val stems: List<Path>, val parts: List<Part>)

private val Leaf = Color(0xFF9BD6A3)
private val LeafLight = Color(0xFFBCE6A8)
private val LeafCool = Color(0xFF8FD0BC)
private val StemGreen = Color(0xFF7CBF8E)
private val Tired = Color(0xFFE6DDA6)

private fun oval(w: Float, h: Float) = Path().apply { addOval(Rect(-w / 2, -h, w / 2, 0f)) }

private fun leaf(w: Float, h: Float) = Path().apply {
    moveTo(0f, 0f)
    cubicTo(-w * 0.75f, -h * 0.25f, -w * 0.5f, -h * 0.8f, 0f, -h)
    cubicTo(w * 0.5f, -h * 0.8f, w * 0.75f, -h * 0.25f, 0f, 0f)
    close()
}

private fun blade(w: Float, h: Float) = Path().apply {
    moveTo(-w * 0.35f, 0f)
    cubicTo(-w * 0.7f, -h * 0.4f, -w * 0.4f, -h * 0.8f, 0f, -h)
    cubicTo(w * 0.45f, -h * 0.8f, w * 0.7f, -h * 0.4f, w * 0.35f, 0f)
    close()
}

private fun heart(w: Float, h: Float) = Path().apply {
    moveTo(0f, -h * 0.12f)
    cubicTo(-w * 0.3f, h * 0.08f, -w * 0.75f, -h * 0.3f, 0f, -h)
    cubicTo(w * 0.75f, -h * 0.3f, w * 0.3f, h * 0.08f, 0f, -h * 0.12f)
    close()
}

private fun vein(h: Float) = Path().apply { moveTo(0f, -h * 0.12f); quadraticTo(h * 0.04f, -h * 0.5f, 0f, -h * 0.78f) }

private fun curve(x1: Float, y1: Float, cx: Float, cy: Float, x2: Float, y2: Float) =
    Path().apply { moveTo(x1, y1); quadraticTo(cx, cy, x2, y2) }

fun artFor(species: Species): PlantArt {
    val stems = mutableListOf<Path>()
    val parts = mutableListOf<Part>()
    fun add(x: Float, y: Float, angle: Float, path: Path, fill: Color, detail: Path? = null,
            detailColor: Color = Ink.Line.copy(alpha = 0.35f), detailWidth: Float = 2f, stiff: Boolean = false) {
        parts += Part(x, y, angle, Sketch(path, parts.size + species.ordinal * 11), fill, detail, detailColor, detailWidth, stiff)
    }
    fun flower(x: Float, y: Float, petal: Color, r: Float) {
        repeat(5) { add(x, y, it * 72f + 10f, oval(r * 0.95f, r * 1.2f), petal, stiff = true) }
        add(x, y + r * 0.42f, 0f, oval(r * 0.84f, r * 0.84f), Ink.Butter, stiff = true)
    }
    when (species) {
        Species.Basil -> {
            stems += curve(120f, 175f, 117f, 120f, 120f, 70f)
            for ((i, y) in listOf(150f, 118f, 88f).withIndex()) {
                val s = 1f - i * 0.12f
                for (a in listOf(-66f, 66f)) add(120f, y, a + if (a > 0) -4f else 0f, leaf(50f * s, 62f * s), if (i == 1) LeafLight else Leaf, vein(62f * s))
            }
            for (a in listOf(-30f, 32f)) add(120f, 74f, a, leaf(34f, 44f), LeafLight, vein(44f))
        }
        Species.Pothos -> {
            val tips = listOf(Triple(48f, 128f, -78f), Triple(192f, 130f, 80f), Triple(66f, 88f, -44f), Triple(176f, 90f, 42f), Triple(120f, 74f, 2f), Triple(94f, 124f, -26f), Triple(146f, 126f, 24f))
            tips.forEachIndexed { i, (x, y, a) ->
                stems += curve(120f, 176f, (120f + x) / 2 + (x - 120f) * 0.05f, y + 8f, x, y)
                add(x, y, a, heart(56f, 54f), if (i % 2 == 0) LeafLight else Leaf, vein(54f), Color(0xFFF4F3B8), 4f)
            }
        }
        Species.Aloe -> {
            for ((a, h) in listOf(-62f to 84f, 62f to 86f, -40f to 112f, 42f to 110f, -20f to 134f, 21f to 130f, 0f to 142f)) {
                val dots = Path().apply { for (k in 2..5) addOval(Rect(Offset(if (k % 2 == 0) -3f else 3f, -h * k / 7f), 1.6f)) }
                add(120f + a * 0.45f, 178f, a, blade(29f, h), LeafCool, dots, Color.White.copy(alpha = 0.9f), 2.4f)
            }
        }
        Species.Snake -> {
            for ((a, h) in listOf(-20f to 112f, 21f to 118f, -9f to 146f, 11f to 138f, 1f to 158f)) {
                val zig = Path().apply {
                    for (k in 1..5) { val y = -h * k / 6.6f; moveTo(-6f, y); lineTo(-2f, y - 5f); lineTo(2f, y); lineTo(6f, y - 5f) }
                }
                add(120f + a * 1.7f, 178f, a, blade(30f, h), LeafLight, zig, Color(0xFF5FA57C), 2.6f)
            }
        }
        Species.Cactus -> {
            fun spikes(w: Float, h: Float) = Path().apply {
                var y = -14f
                var k = 0
                while (y > -h + 14f) {
                    for (x in listOf(-w * 0.24f, w * 0.24f)) { val yy = y - if (x > 0) 7f else 0f; moveTo(x - 3f, yy - 4f); lineTo(x, yy); lineTo(x + 3f, yy - 4f) }
                    y -= 20f; k++
                }
            }
            fun column(w: Float, h: Float) = Path().apply { addRoundRect(RoundRect(Rect(-w / 2, -h, w / 2, 0f), CornerRadius(w / 2, w / 2))) }
            add(98f, 128f, -58f, column(26f, 46f), LeafCool, stiff = true)
            add(70f, 118f, -4f, column(27f, 44f), LeafCool, stiff = true)
            add(142f, 114f, 58f, column(24f, 42f), LeafCool, stiff = true)
            add(169f, 104f, 5f, column(25f, 38f), LeafCool, stiff = true)
            add(120f, 184f, 0f, column(66f, 132f), LeafCool, spikes(66f, 132f), Color.White, 2.6f, stiff = true)
            flower(126f, 52f, Ink.Blush, 19f)
        }
        Species.Tomato -> {
            stems += curve(120f, 175f, 126f, 110f, 118f, 48f)
            stems += curve(122f, 128f, 146f, 116f, 160f, 124f)
            stems += curve(121f, 104f, 98f, 96f, 82f, 108f)
            for ((x, y, a) in listOf(Triple(122f, 150f, -72f), Triple(123f, 146f, 74f), Triple(122f, 98f, 60f), Triple(121f, 82f, -62f), Triple(118f, 56f, 34f), Triple(118f, 54f, -22f)))
                add(x, y, a, leaf(38f, 54f), if (a > 0) Leaf else LeafLight, vein(54f))
            val shine = Path().apply { moveTo(-8f, -20f); quadraticTo(-7f, -25f, -2f, -27f) }
            for ((x, y) in listOf(82f to 140f, 163f to 156f, 142f to 96f))
                add(x, y, 0f, oval(35f, 33f), Color(0xFFFF9E92), shine, Color.White, 3f, stiff = true)
        }
        Species.Rose -> {
            stems += curve(120f, 175f, 114f, 130f, 122f, 84f)
            stems += curve(118f, 138f, 146f, 126f, 162f, 98f)
            for ((x, y, a) in listOf(Triple(118f, 154f, -70f), Triple(119f, 150f, 72f), Triple(118f, 120f, -58f), Triple(150f, 118f, 82f)))
                add(x, y, a, leaf(36f, 50f), Leaf, vein(50f))
            val swirl = Path().apply {
                moveTo(-3f, -31f); cubicTo(5f, -38f, 12f, -26f, 1f, -23f); cubicTo(-14f, -21f, -15f, -43f, 3f, -44f)
                cubicTo(23f, -43f, 23f, -14f, 1f, -13f)
            }
            repeat(5) { add(121f, 60f, it * 72f, oval(38f, 38f), Color(0xFFFFB3C7), stiff = true) }
            add(121f, 89f, 0f, oval(54f, 56f), Color(0xFFFFC9D7), swirl, Ink.Line.copy(alpha = 0.7f), 2.6f, stiff = true)
            add(162f, 104f, 12f, leaf(30f, 36f), Color(0xFFFFB3C7), stiff = true)
        }
        Species.PeaceLily -> {
            for ((a, h) in listOf(-64f to 92f, 64f to 92f, -38f to 116f, 40f to 114f, -14f to 104f, 16f to 108f))
                add(120f + a * 0.2f, 178f, a, leaf(38f, h), if (abs(a) > 50) Leaf else LeafCool, vein(h))
            for ((x, y, a) in listOf(Triple(104f, 82f, -14f), Triple(146f, 100f, 18f))) {
                stems += curve(120f, 175f, (120f + x) / 2, 130f, x, y)
                add(x, y, a, leaf(42f, 60f), Color(0xFFFFFDF6), stiff = true)
                add(x, y - 4f, a, oval(9f, 32f), Ink.Butter, stiff = true)
            }
        }
        Species.Other -> {
            stems += curve(120f, 175f, 112f, 130f, 120f, 100f)
            add(120f, 104f, -56f, leaf(58f, 80f), LeafLight, vein(80f))
            add(120f, 104f, 52f, leaf(62f, 86f), Leaf, vein(86f))
            add(120f, 102f, -4f, leaf(26f, 40f), LeafLight, vein(40f))
        }
    }
    return PlantArt(stems, parts)
}

val Personality.pot: Color
    get() = when (this) {
        Personality.Cheerleader -> Color(0xFFFFE08A)
        Personality.Dreamer -> Color(0xFFD5C7F5)
        Personality.Star -> Color(0xFFFFB8CC)
        Personality.Shy -> Color(0xFFFFD2B5)
        Personality.Dancer -> Color(0xFFA9E3DE)
        Personality.Thinker -> Color(0xFFB4D4F7)
        Personality.Explorer -> Color(0xFFCDE8A0)
        Personality.Joker -> Color(0xFFFFB5A6)
    }

/** The softer version of the pot colour, used behind text. */
val Personality.tint: Color get() = lerp(pot, Color.White, 0.52f)

private val PotBody = Sketch(Path().apply {
    moveTo(68f, 186f); lineTo(172f, 186f); quadraticTo(168f, 232f, 159f, 266f)
    quadraticTo(157f, 276f, 146f, 276f); lineTo(94f, 276f); quadraticTo(83f, 276f, 81f, 266f)
    quadraticTo(72f, 232f, 68f, 186f); close()
}, 5)
private val PotRim = Sketch(Path().apply {
    moveTo(66f, 170f); lineTo(174f, 170f); quadraticTo(181f, 171f, 180f, 179f); quadraticTo(180f, 189f, 172f, 189f)
    lineTo(68f, 189f); quadraticTo(60f, 189f, 60f, 179f); quadraticTo(59f, 171f, 66f, 170f); close()
}, 9)
private val HeartShape = heart(20f, 20f)
private val DropShape = Path().apply { moveTo(0f, -8f); cubicTo(3f, -2f, 6f, 1f, 5f, 5f); cubicTo(3f, 10f, -3f, 10f, -5f, 5f); cubicTo(-6f, 1f, -3f, -2f, 0f, -8f); close() }
private val CanBody = Sketch(Path().apply { moveTo(-26f, -20f); lineTo(26f, -20f); lineTo(31f, 24f); quadraticTo(0f, 30f, -31f, 24f); close() }, 3)
private val CanSpout = Sketch(Path().apply { moveTo(-28f, 14f); lineTo(-58f, -16f); lineTo(-66f, -9f); lineTo(-70f, -24f); lineTo(-52f, -26f); lineTo(-51f, -23f); lineTo(-27f, 0f); close() }, 4)

private fun pen(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.sketch(s: Sketch, fill: Color, boil: Int, width: Float = 3.2f) {
    translate(2.4f, 2.4f) { drawPath(s.shape, fill) }
    drawPath(s.lines[boil], Ink.Line, style = pen(width))
}

/** How the body is held at one instant. */
class Pose(
    val dy: Float = 0f, val lean: Float = 0f, val stretch: Float = 1f,
    val sway: Float = 0f, val left: Float = -20f, val right: Float = -20f,
)

/** Each personality has its own way of standing around. [t] is in seconds; arms are degrees above level. */
fun idlePose(who: Personality, t: Float): Pose {
    fun s(speed: Float, shift: Float = 0f) = sin(t * speed + shift)
    return when (who) {
        Personality.Cheerleader -> Pose(-abs(s(4.2f)) * 9f, 0f, 1f + 0.03f * s(8.4f), 5f * s(4.2f), 48f + 22f * s(8.4f), 48f + 22f * s(8.4f))
        Personality.Dreamer -> Pose(0f, 2.5f * s(0.9f), 1f + 0.018f * s(1.3f), 4f * s(0.9f), -48f, -48f)
        Personality.Star -> Pose(0f, 4f * s(1.5f), 1f, 6f * s(1.5f, 0.5f), 38f + 6f * s(1.5f), -35f)
        Personality.Shy -> Pose(0f, -3f + 1.5f * s(1.7f), 0.985f + 0.012f * s(1.7f), 3f * s(1.7f), -62f, -62f)
        Personality.Dancer -> Pose(-abs(s(3.4f)) * 5f, 8f * s(3.4f), 1f + 0.03f * s(6.8f), 12f * s(3.4f, -0.6f), 40f * s(3.4f), -40f * s(3.4f))
        Personality.Thinker -> Pose(0f, 1.6f * s(1.1f), 1f, 3f * s(1.1f), -50f, 58f + 5f * s(2.2f))
        Personality.Explorer -> Pose(-2f - 2f * s(2.4f), 6f * s(1.2f), 1.015f + 0.02f * s(2.4f), 5f * s(2.4f), 20f + 8f * s(2.4f), 62f)
        Personality.Joker -> Pose(-abs(s(2.6f)) * 3f, 4f * s(5.2f) * (0.4f + 0.6f * abs(s(0.7f))), 1f, 7f * s(5.2f), 14f + 26f * s(5.2f), -20f)
    }
}

const val FULL = 1.2f

class Look(
    val who: Personality,
    val mood: Mood,
    val art: PlantArt,
    val t: Float,
    val pose: Pose,
    val droop: Float,
    /** 0 = bare pot, FULL = every leaf out. */
    val grown: Float = FULL,
    val awake: Boolean = true,
    val delighted: Boolean = false,
    val water: Float? = null,
    val sparkle: Float? = null,
    /** A cutout of the person's own plant, used in place of [art]'s leaves. */
    val photo: ImageBitmap? = null,
    /** Fast asleep, with little z's drifting up. */
    val dozing: Boolean = false,
)

fun DrawScope.drawPlant(look: Look) {
    val boil = (look.t * 4f).toInt().mod(3)
    val pose = look.pose
    val air = (-pose.dy / 60f).coerceIn(0f, 0.6f)
    drawOval(Ink.Line.copy(alpha = 0.16f), Offset(68f + 50f * air, 283f), Size(104f - 100f * air, 12f))

    look.sparkle?.let { drawHearts(it) }
    withTransform({
        translate(0f, pose.dy)
        rotate(pose.lean, Offset(120f, 284f))
        scale(2f - pose.stretch, pose.stretch, Offset(120f, 284f))
    }) {
        for (x in listOf(101f, 139f)) {
            drawLine(Ink.Line, Offset(x, 274f), Offset(x, 284f), 4f, StrokeCap.Round)
            drawLine(Ink.Line, Offset(x, 285f), Offset(x + if (x < 120f) -7f else 7f, 286f), 5f, StrokeCap.Round)
        }
        drawGreenery(look, boil)
        drawArm(-1, pose.left, look.who)
        drawArm(1, pose.right, look.who)
        sketch(PotBody, look.who.pot, boil)
        clipPath(PotBody.shape) { drawPattern(look.who) }
        sketch(PotRim, lerp(look.who.pot, Color.White, 0.35f), (boil + 1) % 3)
        drawFace(look)
        if (look.who == Personality.Shy) drawBow(Offset(160f, 176f))
        if (look.dozing || look.who == Personality.Dreamer && look.awake && !look.delighted) drawSnooze(look.t)
    }
    look.water?.let { drawWatering(it, boil) }
}

private fun DrawScope.drawGreenery(look: Look, boil: Int) {
    val tired = look.droop * 0.55f
    if (look.photo != null) return drawPhoto(look, look.photo)
    rotate(look.pose.sway * 0.35f + look.droop * 4f, Offset(120f, 175f)) {
        val stem = (look.grown * 2f).coerceIn(0f, 1f)
        scale(stem, stem, Offset(120f, 178f)) {
            for (s in look.art.stems) {
                drawPath(s, Ink.Line, style = pen(9.5f))
                drawPath(s, lerp(StemGreen, Tired, tired), style = pen(4.6f))
            }
            look.art.parts.forEachIndexed { i, part ->
                val pop = ((look.grown - 0.3f - i * 0.035f) * 2.6f).coerceIn(0f, 1f)
                val size = if (look.grown >= FULL) 1f else pop * (1f + 0.35f * sin(pop * Math.PI.toFloat()))
                if (size <= 0f) return@forEachIndexed
                val flutter = look.pose.sway * 0.6f * sin(look.t * 1.7f + i * 0.9f)
                val sag = if (part.angle > 0f || (part.angle == 0f && i % 2 == 0)) 1f else -1f
                val angle = part.angle + if (part.stiff) 0f else flutter + sag * look.droop * 34f
                withTransform({
                    translate(part.x, part.y)
                    rotate(angle, Offset.Zero)
                    scale(size, size, Offset.Zero)
                }) {
                    sketch(part.sketch, if (part.stiff) part.fill else lerp(part.fill, Tired, tired), (boil + i) % 3, 3f)
                    part.detail?.let { drawPath(it, part.detailColor, style = pen(part.detailWidth)) }
                }
            }
        }
    }
}

private fun DrawScope.drawPhoto(look: Look, photo: ImageBitmap) {
    val pop = ((look.grown - 0.15f) / 0.75f).coerceIn(0f, 1f)
    if (pop <= 0f) return
    val fit = minOf(214f / photo.width, 168f / photo.height)
    val size = pop * (1f + 0.3f * sin(pop * Math.PI.toFloat()))
    val base = Offset(120f, 180f)
    val lean = Matrix().apply {
        // Slide the top sideways while the base stays put, like stems in a breeze.
        values[Matrix.SkewX] = -(look.pose.sway * 0.011f + look.droop * 0.16f)
        values[Matrix.TranslateX] = -values[Matrix.SkewX] * base.y
    }
    withTransform({
        transform(lean)
        scale(size, size * (1f - 0.14f * look.droop), base)
        translate(base.x - photo.width * fit / 2, base.y - photo.height * fit)
        scale(fit, fit, Offset.Zero)
    }) {
        val tint = if (look.droop > 0f) ColorFilter.tint(lerp(Color.White, Tired, look.droop * 0.8f), BlendMode.Modulate) else null
        drawImage(photo, colorFilter = tint)
    }
}

private fun DrawScope.drawArm(side: Int, degrees: Float, who: Personality) {
    val from = Offset(120f + side * 47f, 220f)
    val a = Math.toRadians(degrees.toDouble())
    val hand = from + Offset(side * 30f * cos(a).toFloat(), -30f * sin(a).toFloat())
    val arm = curve(from.x, from.y, (from.x + hand.x) / 2 + side * 3f, (from.y + hand.y) / 2 + 9f, hand.x, hand.y)
    drawPath(arm, Ink.Line, style = pen(4f))
    if (who == Personality.Cheerleader) {
        for (k in 0 until 8) {
            val r = k * 0.785f + degrees * 0.02f
            drawLine(Color(0xFFFF9DB8), hand, hand + Offset(12f * cos(r), 12f * sin(r)), 5f, StrokeCap.Round)
        }
        drawCircle(Ink.Blush, 5f, hand)
    } else {
        drawCircle(who.pot, 5.4f, hand)
        drawCircle(Ink.Line, 5.4f, hand, style = pen(2.6f))
    }
}

private fun DrawScope.drawPattern(who: Personality) {
    val c = Color.White.copy(alpha = 0.75f)
    when (who) {
        Personality.Cheerleader, Personality.Explorer -> for (x in 80..165 step 14) drawCircle(c, 3.6f, Offset(x.toFloat(), 262f + if ((x / 14) % 2 == 0) 5f else -3f))
        Personality.Dancer, Personality.Joker -> drawPath(Path().apply {
            moveTo(70f, 266f); var x = 70f; var up = true
            while (x < 172f) { x += 10f; lineTo(x, if (up) 256f else 266f); up = !up }
        }, c, style = pen(4f))
        Personality.Star -> for (x in 88..152 step 16) translate(x.toFloat(), 270f) { scale(0.6f, -0.6f, Offset.Zero) { drawPath(HeartShape, c) } }
        else -> { drawLine(c, Offset(74f, 257f), Offset(168f, 257f), 4f); drawLine(c, Offset(74f, 267f), Offset(168f, 267f), 4f) }
    }
}

private fun DrawScope.drawFace(look: Look) {
    val who = look.who
    val sad = look.mood != Mood.Happy && !look.delighted
    val l = Offset(102f, 215f)
    val r = Offset(138f, 215f)
    val ink = Ink.Line
    fun arcEye(c: Offset, up: Boolean) = drawPath(curve(c.x - 7f, c.y + if (up) 2f else -1f, c.x, c.y + if (up) -9f else 8f, c.x + 7f, c.y + if (up) 2f else -1f), ink, style = pen(3.6f))
    fun roundEye(c: Offset, size: Float, dx: Float = 0f, dy: Float = 0f) {
        drawOval(ink, Offset(c.x - size * 0.85f, c.y - size), Size(size * 1.7f, size * 2f))
        drawCircle(Color.White, size * 0.38f, Offset(c.x + size * 0.25f + dx, c.y - size * 0.4f + dy))
    }
    val cheek = if (who == Personality.Shy) 0.95f else 0.6f
    for (x in listOf(87f, 153f)) drawOval(Color(0xFFFF8FA9).copy(alpha = cheek * 0.7f), Offset(x - 8f, 224f), Size(16f, 9f))

    val blink = !look.awake || (look.t + who.ordinal * 0.7f).mod(4.3f) < 0.13f
    when {
        !look.awake -> { arcEye(l, false); arcEye(r, false) }
        who == Personality.Star -> {
            for (c in listOf(l, r)) {
                drawRoundRect(ink, Offset(c.x - 14f, c.y - 9f), Size(28f, 19f), CornerRadius(8f, 9f))
                drawLine(Color.White.copy(alpha = 0.85f), Offset(c.x - 7f, c.y + 2f), Offset(c.x - 1f, c.y - 5f), 3f, StrokeCap.Round)
            }
            drawLine(ink, Offset(112f, 211f), Offset(128f, 211f), 4f)
        }
        look.delighted -> { arcEye(l, true); arcEye(r, true) }
        blink -> { arcEye(l, false); arcEye(r, false) }
        who == Personality.Dreamer -> { arcEye(l, false); arcEye(r, false) }
        who == Personality.Dancer && !sad -> { arcEye(l, true); arcEye(r, true) }
        who == Personality.Joker && !sad -> { roundEye(l, 7f); arcEye(r, true) }
        who == Personality.Shy -> { roundEye(l, 6.4f, -4f, 3f); roundEye(r, 6.4f, -4f, 3f) }
        who == Personality.Explorer -> { val look2 = 2.4f * sin(look.t * 1.2f); roundEye(l, 9f, look2); roundEye(r, 9f, look2) }
        else -> { roundEye(l, 7f); roundEye(r, 7f) }
    }
    if (who == Personality.Thinker) {
        for (c in listOf(l, r)) drawCircle(ink, 13.5f, c, style = pen(2.8f))
        drawPath(curve(115f, 213f, 120f, 209f, 125f, 213f), ink, style = pen(2.8f))
    }
    if (sad && who != Personality.Star) {
        drawLine(ink, Offset(93f, 202f), Offset(104f, 197f), 3f, StrokeCap.Round)
        drawLine(ink, Offset(147f, 202f), Offset(136f, 197f), 3f, StrokeCap.Round)
    }

    val grin = Path().apply { moveTo(108f, 230f); quadraticTo(120f, 233f, 132f, 230f); quadraticTo(130f, 247f, 120f, 247f); quadraticTo(110f, 247f, 108f, 230f); close() }
    when {
        !look.awake -> drawPath(curve(115f, 234f, 120f, 238f, 125f, 234f), ink, style = pen(3.2f))
        look.delighted -> { drawPath(grin, Color(0xFFFF8FA9)); drawPath(grin, ink, style = pen(3.2f)) }
        sad -> drawPath(Path().apply { moveTo(110f, 240f); cubicTo(114f, 232f, 118f, 239f, 121f, 236f); cubicTo(124f, 232f, 127f, 235f, 130f, 240f) }, ink, style = pen(3.2f))
        who == Personality.Cheerleader || who == Personality.Dancer -> { drawPath(grin, Color(0xFFFF8FA9)); drawPath(grin, ink, style = pen(3.2f)) }
        who == Personality.Explorer -> { drawOval(Color(0xFFFF8FA9), Offset(115f, 230f), Size(10f, 13f)); drawOval(ink, Offset(115f, 230f), Size(10f, 13f), style = pen(3f)) }
        who == Personality.Joker -> {
            val tongue = Path().apply { moveTo(118f, 238f); quadraticTo(118f, 251f, 125f, 250f); quadraticTo(131f, 249f, 129f, 236f); close() }
            drawPath(tongue, Color(0xFFFF8FA9)); drawPath(tongue, ink, style = pen(2.6f))
            drawPath(curve(107f, 231f, 120f, 244f, 134f, 230f), ink, style = pen(3.4f))
        }
        who == Personality.Star -> drawPath(curve(112f, 236f, 124f, 241f, 131f, 231f), ink, style = pen(3.4f))
        who == Personality.Shy -> drawPath(curve(115f, 234f, 120f, 238f, 125f, 234f), ink, style = pen(3.2f))
        else -> drawPath(curve(110f, 233f, 120f, 243f, 130f, 233f), ink, style = pen(3.4f))
    }
    if (look.mood == Mood.Parched && !look.delighted) {
        val slide = (look.t * 0.5f).mod(1f)
        translate(164f, 204f + 14f * slide) { drawPath(DropShape, Ink.Water); drawPath(DropShape, ink, style = pen(2f)) }
    }
}

private fun DrawScope.drawBow(c: Offset) = translate(c.x, c.y) {
    for (side in listOf(-1f, 1f)) {
        val loop = Path().apply { moveTo(0f, 0f); cubicTo(side * 8f, -14f, side * 20f, -12f, side * 18f, 0f); cubicTo(side * 20f, 11f, side * 8f, 12f, 0f, 0f); close() }
        drawPath(loop, Color(0xFFFF9DB8)); drawPath(loop, Ink.Line, style = pen(2.8f))
    }
    drawCircle(Ink.Blush, 4.6f, Offset.Zero); drawCircle(Ink.Line, 4.6f, Offset.Zero, style = pen(2.4f))
}

private fun DrawScope.drawSnooze(t: Float) {
    for (k in 0..1) {
        val f = (t * 0.32f + k * 0.5f).mod(1f)
        val s = 5f + 7f * f
        val x = 184f + 14f * f + 4f * sin(f * 6f)
        val y = 196f - 46f * f
        drawPath(Path().apply { moveTo(x, y); lineTo(x + s, y); lineTo(x, y + s); lineTo(x + s, y + s) }, Ink.Line.copy(alpha = 1f - f), style = pen(2.8f))
    }
}

/** The can swings in, pours, and leaves. [p] runs 0..1. */
private fun DrawScope.drawWatering(p: Float, boil: Int) {
    val show = when { p < 0.14f -> p / 0.14f; p > 0.56f -> 1f - (p - 0.56f) / 0.14f; else -> 1f }.coerceIn(0f, 1f)
    if (show > 0f) withTransform({
        translate(196f + 70f * (1f - show), 44f - 30f * (1f - show))
        rotate(-26f * ((p - 0.1f) / 0.12f).coerceIn(0f, 1f), Offset.Zero)
    }) {
        drawArc(Ink.Line, -80f, 160f, false, Offset(8f, -22f), Size(38f, 40f), alpha = show, style = pen(5f))
        if (show > 0.05f) { sketch(CanSpout, Color(0xFFFFD2B5), boil); sketch(CanBody, Color(0xFFFFD2B5), boil) }
    }
    if (p in 0.2f..0.68f) for (k in 0 until 9) {
        val f = ((p - 0.2f) * 5.5f + k * 0.111f).mod(1f)
        val alpha = if (p > 0.56f) 1f - (p - 0.56f) / 0.12f else 1f
        translate(122f - (k % 3) * 13f - 8f * f, 58f + 112f * f * (0.4f + 0.6f * f)) {
            drawPath(DropShape, Color(0xFF8CC8F2), alpha); drawPath(DropShape, Ink.Line, alpha, pen(2f))
        }
    }
}

private fun DrawScope.drawHearts(p: Float) {
    if (p <= 0f || p >= 1f) return
    for (k in 0 until 8) {
        val f = ((p * 1.3f) - k * 0.035f).coerceIn(0f, 1f)
        val dir = (k - 3.5f) / 3.5f
        val x = 120f + dir * 98f * (1f - (1f - f) * (1f - f))
        val y = 168f - (120f + (k % 3) * 26f) * f + 34f * f * f
        withTransform({ translate(x, y); rotate(180f + dir * 24f + 14f * sin(f * 9f + k), Offset.Zero); scale(1f + 0.25f * (k % 2), 1f + 0.25f * (k % 2), Offset.Zero) }) {
            val c = listOf(Color(0xFFFF9DB8), Ink.Butter, Color(0xFFC3B0F0))[k % 3]
            drawPath(HeartShape, c, 1f - f * f); drawPath(HeartShape, Ink.Line, 1f - f * f, pen(2.2f))
        }
    }
}
