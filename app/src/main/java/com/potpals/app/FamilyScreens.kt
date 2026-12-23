package com.potpals.app

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.UUID

/** Choose who belongs together. Used both to start a family and to change one. */
@Composable
fun GatherScreen(plant: Plant, relatives: List<Plant>, onBack: () -> Unit, onDone: (String) -> Unit) {
    val everyone = listOf(plant) + relatives
    val current = plant.family
    var name by rememberSaveable { mutableStateOf(current?.name ?: plant.name) }
    // Start with everyone who is free to join; plants already in another family stay there unless ticked.
    var members by remember { mutableStateOf(everyone.filter { it.family?.id == current?.id }.map { it.id }.toSet()) }
    Column(
        Modifier.fillMaxSize().background(Ink.Page).systemBarsPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 24.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        TopRow(if (current == null) "New family" else "Change family", onBack)
        Text("Who's in the family?", style = Type.Title)
        Text("They'll share one card, and you can water them together.", style = Type.Quiet)
        everyone.forEach { p ->
            val picked = p.id in members
            Row(
                Modifier.fillMaxWidth().sketchBox(if (picked) Ink.Mint else Ink.Paper, p.name.length, 20f)
                    .toggleable(picked, remember { MutableInteractionSource() }, null, role = Role.Checkbox) { members = if (it) members + p.id else members - p.id }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
            ) {
                PlantCharacter(p, Mood.Happy, Modifier.size(60.dp, 75.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = Type.Button)
                    if (p.family != null && p.family.id != current?.id) Text("In the ${p.family.name} family", style = Type.Quiet)
                }
                if (picked) DoodleIcon(Doodle.Check)
            }
        }
        Text("Family name", Modifier.padding(top = 8.dp), style = Type.Heading)
        NameField(name, { name = it })
        val ready = members.size >= 2 && name.isNotBlank()
        SketchButton(if (current == null) "Make a family" else "Save family", {
            val family = Family(current?.id ?: UUID.randomUUID().toString(), name.trim())
            GardenStore.setFamily(family, members)
            onDone(family.id)
        }, Modifier.fillMaxWidth(), icon = Doodle.Family, enabled = ready)
        if (!ready) Text(if (members.size < 2) "Pick at least two plants." else "Give the family a name.", Modifier.fillMaxWidth(), style = Type.Quiet, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamilyScreen(members: List<Plant>, today: LocalDate, onBack: () -> Unit, onOpen: (Plant) -> Unit, onChange: () -> Unit) {
    val family = members.first().family ?: return
    val thirsty = members.filter { it.daysToWater(today) <= 0 }
    val touch = LocalHapticFeedback.current
    var act by remember { mutableStateOf<Act?>(null) }
    var watered by remember { mutableStateOf(emptySet<String>()) }
    var undo by remember { mutableStateOf<List<Plant>?>(null) }
    LaunchedEffect(undo) { if (undo != null) { delay(9000); undo = null } }

    Box(Modifier.fillMaxSize().background(members.first().personality.tint)) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 90.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
        ) {
            TopRow("", onBack, "My garden")
            Text("The ${family.name} family", style = Type.Title, textAlign = TextAlign.Center)
            Text("${members.first().kind}, ${members.size} together", textAlign = TextAlign.Center)
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), Arrangement.spacedBy(14.dp), maxItemsInEachRow = 2) {
                members.forEach { p ->
                    Column(
                        Modifier.weight(1f).sketchTap(Ink.Paper, p.name.length, 22f, "Open ${p.name}") { onOpen(p) }.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PlantCharacter(p, p.mood(today), Modifier.size(104.dp, 130.dp), act.takeIf { p.id in watered })
                        Text(p.name, style = Type.Button, textAlign = TextAlign.Center)
                        Text(p.daysToWater(today).let { if (it <= 0) dueText(it) else "Water ${dueText(it).lowercase()}" }, style = Type.Quiet, textAlign = TextAlign.Center)
                    }
                }
            }
            if (thirsty.isEmpty()) Text("Everyone here is happy.", Modifier.padding(vertical = 8.dp), style = Type.Strong)
            else SketchButton(if (thirsty.size == members.size) "Water the family" else "Water ${joinNames(thirsty.map { it.name })}", {
                touch.performHapticFeedback(HapticFeedbackType.LongPress)
                watered = thirsty.map { it.id }.toSet()
                act = Act(ActKind.Water)
                undo = thirsty
                GardenStore.water(watered, today)
            }, Modifier.fillMaxWidth().padding(top = 8.dp), Ink.Water, Doodle.Drop)
            SketchButton("Change family", onChange, Modifier.fillMaxWidth().padding(top = 4.dp), Ink.Paper, Doodle.Family)
            TextButton({ onBack(); GardenStore.setFamily(family, emptySet()) }, Modifier.heightIn(min = 52.dp)) { Text("Split the family up", style = Type.Strong) }
            Text("Splitting keeps every plant and its care dates.", style = Type.Quiet, textAlign = TextAlign.Center)
        }
        AnimatedVisibility(undo != null, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp), enter = fadeIn(), exit = fadeOut()) {
            val last = remember { mutableStateOf(undo) }
            undo?.let { last.value = it }
            last.value?.let { before -> UndoBar("${joinNames(before.map { it.name })} ${if (before.size == 1) "is" else "are"} watered") { GardenStore.undoCare(before); undo = null } }
        }
    }
}
