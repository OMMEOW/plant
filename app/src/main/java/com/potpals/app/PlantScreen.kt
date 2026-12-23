package com.potpals.app

import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun PlantScreen(plant: Plant, relatives: List<Plant>, today: LocalDate, backLabel: String, onBack: () -> Unit, onFamily: () -> Unit, onPhoto: () -> Unit) {
    val context = LocalContext.current
    val who = plant.personality
    val touch = LocalHapticFeedback.current
    var act by remember { mutableStateOf<Act?>(null) }
    var chat by remember { mutableIntStateOf(0) }
    val night = LocalNight.current
    val happy = plant.mood(today) == Mood.Happy
    var line by remember { mutableStateOf(if (night) (if (happy) "Zzz…" else "Zzz… dreaming of rain…") else if (happy) who.chatter[0] else who.thirsty) }
    // Schedule changes are a draft until the person taps Save.
    var waterEvery by rememberSaveable(plant.waterEvery) { mutableIntStateOf(plant.waterEvery) }
    var feedEvery by rememberSaveable(plant.feedEvery) { mutableIntStateOf(plant.feedEvery) }
    val draft = plant.copy(waterEvery = waterEvery, feedEvery = feedEvery)
    val unsaved = draft != plant
    var leaveTo by remember { mutableStateOf<(() -> Unit)?>(null) }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(saved) { if (saved) { delay(2500); saved = false } }
    fun leave(go: () -> Unit) { if (unsaved) leaveTo = go else go() }
    fun save() { GardenStore.put(draft); saved = true }
    BackHandler(unsaved) { leave(onBack) }
    var undo by remember { mutableStateOf<Pair<String, Plant>?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    LaunchedEffect(act) { if (act != null) scroll.animateScrollTo(0) }
    LaunchedEffect(undo) { if (undo != null) { delay(9000); undo = null } }

    fun care(kind: ActKind, done: String, next: Plant) {
        touch.performHapticFeedback(HapticFeedbackType.LongPress)
        undo = done to plant
        act = Act(kind)
        line = who.thanks
        GardenStore.put(next)
    }

    Box(Modifier.fillMaxSize().background(who.tint)) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(scroll).padding(horizontal = 20.dp).padding(bottom = if (unsaved) 190.dp else 90.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TopRow("", { leave(onBack) }, backLabel)
            AnimatedContent(line, label = "speech", transitionSpec = {
                (scaleIn(spring(0.5f, 500f), 0.7f) + fadeIn()) togetherWith fadeOut()
            }) {
                Text("“$it”", Modifier.padding(4.dp).sketchBox(Ink.Paper, 2, 22f).padding(horizontal = 20.dp, vertical = 14.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }, textAlign = TextAlign.Center)
            }
            PlantCharacter(plant, plant.mood(today), Modifier.width(230.dp).clickable(
                remember { MutableInteractionSource() }, null, onClickLabel = "Say hello to ${plant.name}",
            ) {
                chat++
                act = Act(ActKind.Hop)
                line = if (plant.mood(today) == Mood.Happy) who.chatter[chat % who.chatter.size] else who.thirsty
            }.semantics { contentDescription = "${plant.name}, ${plant.kind}" }, act)
            Text(plant.name, Modifier.padding(top = 6.dp), style = Type.Title, textAlign = TextAlign.Center)
            Text(who.title, style = Type.Heading, textAlign = TextAlign.Center)
            Text(who.trait, textAlign = TextAlign.Center)
            Text("${plant.kind}, ${plant.age(today).replaceFirstChar { it.lowercase() }}", Modifier.padding(top = 4.dp, bottom = 18.dp), style = Type.Quiet, textAlign = TextAlign.Center)

            CareBox("Water", Doodle.Drop, draft.daysToWater(today), waterEvery, plant.waterEvery, plant.lastWatered == today, "Watered today",
                { waterEvery = it }) {
                care(ActKind.Water, "${plant.name} is watered", plant.copy(lastWatered = today))
            }
            Spacer(Modifier.height(18.dp))
            CareBox("Plant food", Doodle.Food, draft.daysToFeed(today), feedEvery, plant.feedEvery, plant.lastFed == today, null,
                { feedEvery = it }) {
                care(ActKind.Feed, "${plant.name} is fed", plant.copy(lastFed = today))
            }
            Text(plant.species.tip, Modifier.padding(vertical = 20.dp), textAlign = TextAlign.Center)
            if (plant.family != null || relatives.isNotEmpty()) {
                SketchButton(if (plant.family != null) "See the ${plant.family.name} family" else "Make a family", { leave(onFamily) }, Modifier.fillMaxWidth(), Ink.Blush, Doodle.Family)
                Spacer(Modifier.height(16.dp))
            }
            if (plant.species == Species.Other) {
                SketchButton(if (plant.photo == null) "Add type and photo" else "Change type or photo", { leave(onPhoto) }, Modifier.fillMaxWidth(), Ink.Lilac, Doodle.Camera)
                Spacer(Modifier.height(16.dp))
            }
            SketchButton("Change name", { renaming = true }, Modifier.fillMaxWidth(), Ink.Paper, Doodle.Pencil)
            TextButton({ leaving = true }, Modifier.padding(top = 12.dp).heightIn(min = 52.dp)) { Text("Remove from my garden", style = Type.Strong) }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(if (unsaved) who.tint else Color.Transparent)
            .navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp)) {
            AnimatedVisibility(undo != null, enter = fadeIn(), exit = fadeOut()) {
                val last = remember { mutableStateOf(undo) }
                undo?.let { last.value = it }
                last.value?.let { (text, before) -> UndoBar(text) { GardenStore.undoCare(listOf(before)); undo = null } }
            }
            AnimatedVisibility(saved && !unsaved, enter = fadeIn(), exit = fadeOut()) {
                Row(Modifier.fillMaxWidth().sketchBox(Ink.Mint, 4, 18f).heightIn(min = 56.dp).padding(horizontal = 18.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    DoodleIcon(Doodle.Check); Text("Changes saved", style = Type.Strong)
                }
            }
            if (unsaved) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SketchButton("Cancel", { waterEvery = plant.waterEvery; feedEvery = plant.feedEvery }, Modifier.weight(0.8f), Ink.Paper)
                SketchButton("Save", ::save, Modifier.weight(1.2f), icon = Doodle.Check)
            }
        }
    }

    leaveTo?.let { go ->
        AlertDialog({ leaveTo = null },
            title = { Text("Save your changes?") }, text = { Text("You changed how often ${plant.name} needs care.") },
            confirmButton = { TextButton({ leaveTo = null; save(); go() }) { Text("Save") } },
            dismissButton = { TextButton({ leaveTo = null; waterEvery = plant.waterEvery; feedEvery = plant.feedEvery; go() }) { Text("Don't save") } })
    }
    if (renaming) {
        var name by remember { mutableStateOf(plant.name) }
        AlertDialog({ renaming = false },
            title = { Text("A new name") }, text = { NameField(name, { name = it }) },
            confirmButton = { TextButton({ GardenStore.put(plant.copy(name = name.trim())); renaming = false; saved = true }, enabled = name.isNotBlank()) { Text("Save name") } },
            dismissButton = { TextButton({ renaming = false }) { Text("Cancel") } })
    }
    if (leaving) AlertDialog({ leaving = false },
        title = { Text("Remove ${plant.name}?") },
        text = { Text("${plant.name}'s card and care dates will be deleted. This can't be undone.") },
        confirmButton = { TextButton({ onBack(); GardenStore.remove(plant.id); plant.photo?.let { PhotoStore.delete(context, it) } }) { Text("Remove") } },
        dismissButton = { TextButton({ leaving = false }) { Text("Keep ${plant.name}") } })
}

@Composable
private fun CareBox(title: String, icon: Doodle, days: Int, every: Int, savedEvery: Int, doneToday: Boolean, doneText: String?, onEvery: (Int) -> Unit, onDone: () -> Unit) {
    var changing by remember(savedEvery) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().sketchBox(Ink.Paper, title.length, 24f).padding(18.dp), Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            DoodleIcon(icon)
            Text(title, Modifier.weight(1f), style = Type.Heading)
            Text(dueText(days), style = Type.Strong)
        }
        if (doneToday && days > 0) Row(Modifier.heightIn(min = 40.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            DoodleIcon(Doodle.Check); Text(doneText ?: "Up to date")
        } else {
            // Not due yet: still possible, but quieter, because too much is worse than too little.
            val verb = if (icon == Doodle.Drop) "Water" else "Feed"
            val fill = if (days > 0) Ink.Paper else if (icon == Doodle.Drop) Ink.Water else Ink.Mint
            SketchButton(if (days > 0) "$verb early" else "$verb now", onDone, Modifier.fillMaxWidth(), fill, icon)
        }
        if (changing) Stepper(every, onEvery)
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (every == 1) "Every day" else "Every $every days", Modifier.weight(1f), style = Type.Quiet)
            TextButton({ changing = true }, Modifier.heightIn(min = 48.dp)) { Text("Change", style = Type.Strong) }
        }
    }
}
