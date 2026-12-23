package com.potpals.app

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID
import kotlin.math.sin

/** A few small questions: which plant, what is it called, when did it last drink. Other kinds add a photo. */
@Composable
fun AddPlantScreen(today: LocalDate, existing: List<Plant>, onCancel: () -> Unit, onDone: (Plant) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(1) }
    var species by rememberSaveable { mutableStateOf(Species.Other) }
    var name by rememberSaveable { mutableStateOf("") }
    var homeSince by rememberSaveable { mutableStateOf(today) }
    var lastDrink by rememberSaveable { mutableIntStateOf(0) }
    var waterEvery by rememberSaveable { mutableIntStateOf(0) }
    var kind by rememberSaveable { mutableStateOf("") }
    var cartoon by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val custom = species == Species.Other
    // Steps: 1 which plant, 2 type and photo (other kinds only), 3 name and age, 4 watering.
    val back: () -> Unit = { when { step == 1 -> onCancel(); step == 3 && !custom -> step = 1; else -> step -= 1 } }
    BackHandler(step > 1) { back() }

    Column(Modifier.fillMaxSize().background(Ink.Page).systemBarsPadding().imePadding().padding(horizontal = 20.dp)) {
        TopRow(if (step == 1) "Add a plant" else if (custom) "Step $step of 4" else "Step ${step - 1} of 3", back)
        AnimatedContent(step, Modifier.weight(1f), label = "step", transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            (slideInHorizontally { dir * it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -dir * it / 4 } + fadeOut(tween(120)))
        }) { at ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp), Arrangement.spacedBy(14.dp)) {
                when (at) {
                    1 -> {
                        Text("Which plant is it?", style = Type.Title)
                        Text("They're all asleep. Tap one to wake it up.", style = Type.Quiet)
                        SpeciesGrid { species = it; name = ""; kind = ""; cartoon = null; waterEvery = it.waterEvery; step = if (it == Species.Other) 2 else 3 }
                    }
                    2 -> CustomStep(kind, { kind = it }, cartoon, { cartoon = it }) { step = 3 }
                    3 -> NameStep(species, name, { name = it }, homeSince, { homeSince = it }, today) { step = 4 }
                    else -> {
                        Text("When did $name last have water?", style = Type.Title)
                        SketchChoice("Today", lastDrink == 0, { lastDrink = 0 })
                        SketchChoice("Yesterday", lastDrink == 1, { lastDrink = 1 })
                        SketchChoice("I'm not sure", lastDrink == -1, { lastDrink = -1 })
                        Text("How often should we water?", Modifier.padding(top = 14.dp), style = Type.Heading)
                        Stepper(waterEvery) { waterEvery = it }
                        Text(species.tip, style = Type.Quiet)
                        SketchButton("Wake up $name!", {
                            cartoon?.let { PhotoStore.keep(context, it) }
                            onDone(Plant(
                                id = UUID.randomUUID().toString(), name = name.trim(), species = species,
                                personality = Personality.next(existing), homeSince = homeSince,
                                waterEvery = waterEvery,
                                lastWatered = today.minusDays(if (lastDrink < 0) waterEvery.toLong() else lastDrink.toLong()),
                                feedEvery = species.feedEvery, lastFed = today,
                                customKind = kind.trim().ifEmpty { null }, photo = cartoon,
                            ))
                        }, Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeciesGrid(onPick: (Species) -> Unit) {
    BoxWithConstraints {
        val across = (maxWidth / 165.dp).toInt().coerceIn(2, 5)
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Species.entries.chunked(across).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(16.dp)) {
                    row.forEach { s ->
                        val who = Personality.entries[(s.ordinal * 3 + 1) % 8]
                        Column(
                            Modifier.weight(1f).fillMaxHeight().sketchTap(who.tint, s.ordinal, 24f) { onPick(s) }.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PlantCharacter(who, s, Mood.Happy, Modifier.size(120.dp, 150.dp), asleep = true, lively = false)
                            Text(s.label, Modifier.padding(top = 6.dp), style = Type.Strong, textAlign = TextAlign.Center)
                        }
                    }
                    repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameStep(
    species: Species, name: String, onName: (String) -> Unit,
    homeSince: LocalDate, onHome: (LocalDate) -> Unit, today: LocalDate, onNext: () -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Text("What shall we call it?", style = Type.Title)
    NameField(name, onName)
    Text("Or borrow one of these", style = Type.Quiet)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        species.names.forEach { n ->
            Box(
                Modifier.sketchTap(if (n == name) Ink.Mint else Ink.Lilac, n.length, 18f) { focus.clearFocus(); onName(n) }.heightIn(min = 52.dp).padding(horizontal = 18.dp),
                Alignment.Center,
            ) { Text(n, style = Type.Strong) }
        }
    }
    Text("How old is it?", Modifier.padding(top = 14.dp), style = Type.Heading)
    val guesses = listOf(
        "Brand new" to today, "About a month" to today.minusMonths(1),
        "About six months" to today.minusMonths(6), "About a year" to today.minusYears(1),
    )
    guesses.forEach { (label, date) -> SketchChoice(label, homeSince == date, { onHome(date) }) }
    val exact = guesses.none { it.second == homeSince }
    SketchChoice(
        if (exact) "Since ${homeSince.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))}" else "I know the date",
        exact, { picking = true })
    SketchButton("Next", onNext, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = name.isNotBlank())
    if (name.isBlank()) Text("Give it a name to carry on.", Modifier.fillMaxWidth(), style = Type.Quiet, textAlign = TextAlign.Center)
    if (picking) PickDate(homeSince, today, { picking = false }) { onHome(it); picking = false }
}

@Composable
fun NameField(name: String, onName: (String) -> Unit, label: String = "Name", longest: Int = 18) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        name, { onName(it.take(longest)) }, Modifier.fillMaxWidth(),
        textStyle = Type.Heading, singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Ink.Paper, unfocusedContainerColor = Ink.Paper,
            focusedBorderColor = Ink.Line, unfocusedBorderColor = Ink.Line),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickDate(start: LocalDate, today: LocalDate, onClose: () -> Unit, onPick: (LocalDate) -> Unit) {
    fun millis(d: LocalDate) = d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = millis(start), yearRange = 1990..today.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= millis(today)
        },
    )
    DatePickerDialog(onClose, confirmButton = {
        TextButton({ state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } }) { Text("Use this date") }
    }, dismissButton = { TextButton(onClose) { Text("Cancel") } }) { DatePicker(state, showModeToggle = false) }
}

@Composable
fun Stepper(days: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        @Composable
        fun nudge(sign: String, label: String, by: Int) = Box(
            Modifier.size(60.dp).sketchTap(Ink.Butter, by + 3, 18f) { if (days + by in 1..90) onChange(days + by) }
                .semantics { contentDescription = label },
            Alignment.Center,
        ) { Text(sign, style = Type.Title) }
        nudge("–", "Fewer days", -1)
        Text(if (days == 1) "Every day" else "Every $days days", Modifier.weight(1f), style = Type.Heading, textAlign = TextAlign.Center)
        nudge("+", "More days", 1)
    }
}

/** The big moment: the pot lands, leaves pop out, eyes open, and we learn who moved in. */
@Composable
fun MeetScreen(plant: Plant, relatives: List<Plant>, remindersOn: Boolean, onDone: () -> Unit, onFamily: () -> Unit) {
    val who = plant.personality
    val moving = motionOn()
    var known by rememberSaveable { mutableStateOf(false) }
    val firstTime = remember { !known }
    LaunchedEffect(Unit) { if (moving && !known) delay(2700); known = true }
    var offer by rememberSaveable { mutableStateOf(!remindersOn) }
    val context = LocalContext.current
    val finish = { ok: Boolean ->
        if (ok) { GardenStore.update { it.copy(remindersOn = true) }; Reminders.schedule(context) }
        if (relatives.isEmpty()) onDone() else offer = false
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), finish)

    Box(Modifier.fillMaxSize().background(who.tint)) {
        if (known && moving && firstTime) Petals()
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
        ) {
            // Pinned to the top so the pot stays put when its introduction appears.
            Spacer(Modifier.height(36.dp))
            PlantCharacter(plant, Mood.Happy, Modifier.width(230.dp), arriving = firstTime && moving, asleep = false)
            AnimatedVisibility(known, enter = fadeIn(tween(400)) + slideInVertically(spring(0.6f, 260f)) { it / 3 }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Meet ${plant.name}!", style = Type.Title.copy(textAlign = TextAlign.Center))
                    Text(who.title, style = Type.Heading)
                    Text(who.trait, style = Type.Text, textAlign = TextAlign.Center)
                    Text("“${who.hello}”", Modifier.padding(vertical = 10.dp).sketchBox(Ink.Paper, 2, 22f).padding(horizontal = 20.dp, vertical = 14.dp), textAlign = TextAlign.Center)
                    if (offer) {
                        Text("Shall we remind you when ${plant.name} is thirsty?", Modifier.padding(vertical = 6.dp), textAlign = TextAlign.Center)
                        SketchButton("Yes, remind me", {
                            if (Build.VERSION.SDK_INT >= 33 && !Reminders.allowed(context)) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else finish(true)
                        }, Modifier.fillMaxWidth(), icon = Doodle.Bell)
                        Spacer(Modifier.height(4.dp))
                        SketchButton("Not now", { finish(false) }, Modifier.fillMaxWidth(), Ink.Paper)
                    } else if (relatives.isNotEmpty()) {
                        Text("${plant.name} and ${joinNames(relatives.map { it.name })} are the same kind. Make them a family?", Modifier.padding(vertical = 6.dp), textAlign = TextAlign.Center)
                        SketchButton("Make a family", onFamily, Modifier.fillMaxWidth(), icon = Doodle.Family)
                        Spacer(Modifier.height(4.dp))
                        SketchButton("Not now", onDone, Modifier.fillMaxWidth(), Ink.Paper)
                    } else SketchButton("See my garden", onDone, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Petals() {
    val fall = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fall.animateTo(1f, tween(4200, easing = LinearEasing)) }
    val colours = listOf(Ink.Blush, Ink.Butter, Ink.Water, Ink.Mint, Color(0xFFC3B0F0))
    Canvas(Modifier.fillMaxSize()) {
        val u = 1.dp.toPx()
        if (fall.value < 1f) for (k in 0 until 44) {
            val f = fall.value * (1.1f + (k * 13 % 7) / 10f) - (k * 7 % 11) / 28f
            val x = size.width * ((k * 37 % 100) / 100f) + 22 * u * sin(f * 8f + k)
            rotate(k * 40f + f * 420f, Offset(x, f * size.height * 1.1f)) {
                val at = Offset(x - 5 * u, f * size.height * 1.1f - 8 * u)
                drawOval(colours[k % 5], at, Size(10 * u, 16 * u))
                drawOval(Ink.Line, at, Size(10 * u, 16 * u), style = Stroke(1.6f * u))
            }
        }
    }
}
