package com.potpals.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

enum class ActKind(val millis: Int) { Water(3000), Feed(1900), Hop(850) }

/** One performance. A new instance plays again, even for the same kind. */
class Act(val kind: ActKind)

private fun bounce(p: Float): Float {
    val x = p.coerceIn(0f, 1f)
    return when {
        x < 0.55f -> (x / 0.55f).pow(2)
        x < 0.82f -> 1f - 0.16f * (1f - ((x - 0.685f) / 0.135f).pow(2))
        else -> 1f - 0.05f * (1f - ((x - 0.91f) / 0.09f).pow(2))
    }
}

@Composable
fun PlantCharacter(plant: Plant, mood: Mood, modifier: Modifier = Modifier, act: Act? = null, arriving: Boolean = false, asleep: Boolean = LocalNight.current) =
    PlantCharacter(plant.personality, plant.species, mood, modifier, act, arriving, asleep, photo = plant.photo)

@Composable
fun PlantCharacter(
    who: Personality,
    species: Species,
    mood: Mood,
    modifier: Modifier = Modifier,
    act: Act? = null,
    arriving: Boolean = false,
    asleep: Boolean = false,
    lively: Boolean = true,
    photo: String? = null,
) {
    val art = remember(species) { artFor(species) }
    val context = LocalContext.current
    val cutout = remember(photo) { photo?.let { PhotoStore.load(context, it) } }
    val moving = motionOn() && lively
    val time = remember { mutableFloatStateOf(1f) }
    if (moving) LaunchedEffect(Unit) {
        val offset = who.ordinal * 1.3f
        val start = withInfiniteAnimationFrameNanos { it }
        while (true) withInfiniteAnimationFrameNanos { time.floatValue = 1f + offset + (it - start) / 1e9f }
    }
    val droop by animateFloatAsState(
        when (mood) { Mood.Happy -> 0f; Mood.Thirsty -> 0.45f; Mood.Parched -> 1f },
        if (act?.kind == ActKind.Water) tween(1500, delayMillis = 900, easing = FastOutSlowInEasing) else tween(500), label = "droop",
    )
    val show = remember { Animatable(1f) }
    // A tap or a drink wakes a sleeping plant for a moment, then it nods off again.
    var woken by remember { mutableStateOf(false) }
    LaunchedEffect(act) {
        if (act != null) {
            woken = true
            show.snapTo(0f); show.animateTo(1f, tween(act.kind.millis, easing = LinearEasing))
            delay(3500)
            woken = false
        }
    }
    val arrival = remember { Animatable(if (arriving) 0f else 1f) }
    LaunchedEffect(Unit) { if (arriving) arrival.animateTo(1f, tween(3200, easing = LinearEasing)) }

    Canvas(modifier.aspectRatio(240f / 300f)) {
        val t = time.floatValue
        val p = show.value
        val a = arrival.value
        var pose = idlePose(who, t)
        var hop = -1f
        var water: Float? = null
        var sparkle: Float? = null
        var delighted = false
        if (act != null && p < 1f) when (act.kind) {
            ActKind.Water -> { water = p; delighted = p > 0.5f; hop = (p - 0.6f) / 0.34f; sparkle = (p - 0.58f) / 0.42f }
            ActKind.Feed -> { delighted = true; hop = p / 0.6f; sparkle = (p - 0.08f) / 0.92f }
            ActKind.Hop -> { delighted = true; hop = p }
        }
        var grown = FULL
        val dozing = asleep && !woken && !arriving
        var awake = !dozing
        if (a < 1f) {
            grown = ((a - 0.3f) / 0.42f).coerceIn(0f, 1f) * FULL
            awake = a > 0.76f
            delighted = awake
            hop = (a - 0.8f) / 0.2f
            sparkle = hop
            if (!awake) pose = Pose(dy = -340f * (1f - bounce(a / 0.28f)), stretch = 1f - 0.12f * squash((a - 0.15f) / 0.1f), left = -55f, right = -55f)
        } else if (dozing) {
            val breath = if (moving) sin(t * 1.25f) else 0f
            pose = Pose(lean = 1.5f * sin(t * 0.6f), stretch = 1f + 0.016f * breath, sway = 2.5f * breath, left = -58f, right = -58f)
        }
        if (hop in 0f..1f) {
            val jump = abs(sin(hop * 2f * PI.toFloat()))
            pose = Pose(-38f * jump, pose.lean * 0.4f, 0.93f + 0.13f * jump, 14f * sin(hop * 4f * PI.toFloat()), 25f + 50f * jump, 25f + 50f * jump)
        }
        scale(size.width / 240f, Offset.Zero) {
            drawPlant(Look(who, mood, art, t, pose, droop, grown, awake, delighted, water, sparkle, cutout, dozing && moving))
        }
    }
}

private fun squash(x: Float) = if (x in 0f..1f) sin(x * PI.toFloat()) else 0f
