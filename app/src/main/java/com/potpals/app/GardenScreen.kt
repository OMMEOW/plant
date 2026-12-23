package com.potpals.app

import androidx.compose.animation.*
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun GardenScreen(plants: List<Plant>, today: LocalDate, hour: Float, onAdd: () -> Unit, onReminders: () -> Unit, onOpen: (List<Plant>) -> Unit) {
    val all = cards(plants, today)
    val dark = Sky.isDark(hour)
    StatusIcons(light = dark)
    var order by remember { mutableStateOf(all.map { it.cardId() }) }
    // Let a freshly watered plant finish its happy dance before its card moves down the list.
    LaunchedEffect(plants, today) {
        val now = all.map { it.cardId() }
        if (order.toSet() == now.toSet()) delay(3800)
        order = now
    }
    val shown = order.mapNotNull { id -> all.find { it.cardId() == id } }
    var undo by remember { mutableStateOf<List<Plant>?>(null) }
    LaunchedEffect(undo) { if (undo != null) { delay(9000); undo = null } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = maxOf(2, (maxWidth / 220.dp).toInt())
        LazyVerticalGrid(
            GridCells.Fixed(columns),
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item("header", span = { GridItemSpan(maxLineSpan) }) { Header(plants, today, hour, onReminders) }
            if (plants.isEmpty()) item("empty", span = { GridItemSpan(maxLineSpan) }) { EmptyGarden() }
            itemsIndexed(shown, key = { _, it -> it.cardId() }) { i, card ->
                // Outer edges line up with the page; the gap in the middle is shared.
                val side = i % columns
                GardenCard(card, today, { onOpen(card) }, Modifier.animateItem().padding(
                    start = if (side == 0) 16.dp else 7.dp, end = if (side == columns - 1) 18.dp else 7.dp)) { thirsty ->
                    undo = thirsty
                    GardenStore.water(thirsty.map { it.id }.toSet(), today)
                }
            }
        }
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Sky.colours(hour).first.copy(alpha = 0.94f)))
        Column(
            Modifier.align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(0f to Ink.Page.copy(alpha = 0f), 0.35f to Ink.Page))
                .navigationBarsPadding().padding(start = 16.dp, end = 18.dp, top = 12.dp, bottom = 8.dp)
                .widthIn(max = 520.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            AnimatedVisibility(undo != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                val last = remember { mutableStateOf(undo) }
                undo?.let { last.value = it }
                last.value?.let { UndoBar("${joinNames(it.map { p -> p.name })} ${if (it.size == 1) "is" else "are"} watered") { GardenStore.undoCare(it); undo = null } }
            }
            SketchButton("Add a plant", onAdd, Modifier.fillMaxWidth(), icon = Doodle.Plus)
        }
    }
}

/** Keeps the phone's clock and battery readable against a dark or light sky. */
@Composable
private fun StatusIcons(light: Boolean) {
    val view = LocalView.current
    DisposableEffect(light) {
        val bars = WindowCompat.getInsetsController((view.context as Activity).window, view)
        bars.isAppearanceLightStatusBars = !light
        onDispose { bars.isAppearanceLightStatusBars = true }
    }
}

@Composable
fun UndoBar(text: String, onUndo: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().sketchBox(Ink.Paper, 4, 18f).padding(start = 18.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f).padding(vertical = 10.dp))
        Box(Modifier.clickable(role = Role.Button, onClick = onUndo).heightIn(min = 56.dp).padding(horizontal = 20.dp), Alignment.Center) {
            Text("Undo", style = Type.Button)
        }
    }
}

@Composable
private fun Header(plants: List<Plant>, today: LocalDate, hour: Float, onReminders: () -> Unit) {
    val due = plants.count { it.daysToWater(today) <= 0 }
    val ink = if (Sky.isDark(hour)) Color.White else Ink.Line
    Box(Modifier.fillMaxWidth()) {
        Balcony(hour, Modifier.matchParentSize())
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 74.dp), Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(when {
                    hour < 5 || hour >= 21 -> "Good night!"
                    hour < 12 -> "Good morning!"
                    hour < 17 -> "Good afternoon!"
                    else -> "Good evening!"
                }, style = Type.Title.copy(color = ink, fontSize = 28.sp, lineHeight = 34.sp))
                Text(when {
                    plants.isEmpty() -> "Let's start your balcony garden."
                    due == 0 && Sky.isNight(hour) -> "Everyone is fast asleep."
                    due == 0 -> "Everyone is happy today."
                    due == 1 -> "1 plant needs water today."
                    else -> "$due plants need water today."
                }, style = Type.Text.copy(color = ink))
            }
            Box(
                Modifier.size(52.dp).sketchTap(Ink.Paper, 6, 18f, onClick = onReminders)
                    .semantics { contentDescription = "Reminders" }, Alignment.Center,
            ) { DoodleIcon(Doodle.Bell) }
        }
    }
}

@Composable
private fun EmptyGarden() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        PlantCharacter(Personality.Cheerleader, Species.Other, Mood.Happy, Modifier.width(190.dp))
        Text("Who lives on your balcony?", style = Type.Heading, textAlign = TextAlign.Center)
        Text("Add your first plant and see what personality it has.", Modifier.padding(top = 6.dp), textAlign = TextAlign.Center)
    }
}

/** Shows the family side by side; anyone still thirsty stays droopy until watered. */
@Composable
fun FamilyPortrait(members: List<Plant>, today: LocalDate, each: Dp, act: Act?, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(-(each * 0.3f)), Alignment.Bottom) {
        members.take(3).forEachIndexed { i, p -> PlantCharacter(p, p.mood(today), Modifier.width(if (i == 0) each else each * 0.86f), act) }
    }
}

/** One plant, or one family. Every card is the same height so four fit neatly on a phone. */
@Composable
private fun GardenCard(card: List<Plant>, today: LocalDate, onOpen: () -> Unit, modifier: Modifier, onWater: (List<Plant>) -> Unit) {
    val first = card.first()
    val family = first.family.takeIf { card.size > 1 }
    val thirsty = card.filter { it.daysToWater(today) <= 0 }
    val days = card.minOf { it.daysToWater(today) }
    val title = family?.name ?: first.name
    var act by remember { mutableStateOf<Act?>(null) }
    val touch = LocalHapticFeedback.current
    val small = Type.Quiet.copy(fontSize = 16.sp, lineHeight = 20.sp)
    Column(
        modifier.fillMaxWidth()
            .sketchTap(first.personality.tint, first.name.length + first.species.ordinal, 24f, "Open $title", onClick = onOpen)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (family != null) FamilyPortrait(card, today, 68.dp, act, Modifier.height(100.dp))
        else PlantCharacter(first, first.mood(today), Modifier.size(80.dp, 100.dp), act)
        Text(title, Modifier.padding(top = 2.dp), style = Type.Button, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(if (family != null) "Family of ${card.size}" else first.personality.title, style = small.copy(color = Ink.Line, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
        Text(if (family != null) first.kind else first.shortAge(today), style = small, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        if (days <= 0) Row(
            Modifier.fillMaxWidth().sketchTap(Ink.Water, title.length, 16f) {
                    touch.performHapticFeedback(HapticFeedbackType.LongPress)
                    act = Act(ActKind.Water)
                    onWater(thirsty)
                }.heightIn(min = 48.dp).semantics { contentDescription = "Water ${joinNames(thirsty.map { it.name })}" },
            Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
        ) { DoodleIcon(Doodle.Drop); Text("Water", style = Type.Button) }
        else Row(Modifier.heightIn(min = 48.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
            val hungry = card.any { it.daysToFeed(today) <= 0 }
            DoodleIcon(if (hungry) Doodle.Food else Doodle.Drop, Modifier.size(22.dp))
            Text(if (hungry) "Plant food due" else dueText(days), style = small.copy(color = Ink.Line, fontWeight = FontWeight.Bold))
        }
    }
}
