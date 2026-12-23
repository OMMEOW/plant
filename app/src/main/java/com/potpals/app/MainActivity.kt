package com.potpals.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clear = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(clear, clear)
        setContent { PotPalsTheme { PotPals() } }
    }
}

private const val GARDEN = "garden"
private const val ADD = "add"
private const val REMINDERS = "reminders"
private const val PLANT = "plant:"
private const val MEET = "meet:"
private const val FAMILY = "family:"
private const val GATHER = "gather:"
private const val PHOTO = "photo:"

@Composable
private fun PotPals() {
    val garden by GardenStore.garden.collectAsState()
    var screen by rememberSaveable { mutableStateOf(GARDEN) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val today = now.toLocalDate()
    val hour = Sky.hour(now.toLocalTime())
    // People leave the app open overnight; "today" must catch up when they come back.
    LifecycleResumeEffect(Unit) { now = LocalDateTime.now(); onPauseOrDispose { } }
    LaunchedEffect(Unit) { while (true) { delay(20_000); now = LocalDateTime.now() } }
    var family by rememberSaveable { mutableStateOf<String?>(null) }
    val home = { screen = GARDEN; family = null }
    // A plant opened from its family goes back there, as long as the family still exists.
    val back = {
        val id = family
        if (!screen.startsWith(FAMILY) && id != null && garden.plants.any { it.family?.id == id }) screen = FAMILY + id else home()
    }
    BackHandler(screen != GARDEN) { if (screen.startsWith(PHOTO)) screen = PLANT + screen.removePrefix(PHOTO) else back() }
    fun relatives(p: Plant) = garden.plants.filter { it.id != p.id && it.sameKind(p) }
    fun openFamily(p: Plant) {
        family = p.family?.id
        screen = if (p.family != null) FAMILY + p.family.id else GATHER + p.id
    }

    CompositionLocalProvider(LocalNight provides Sky.isNight(hour)) { AnimatedContent(
        screen,
        Modifier.fillMaxSize().background(Ink.Page),
        transitionSpec = {
            (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 14 }) togetherWith fadeOut(tween(140))
        },
        label = "screen",
    ) { at ->
        when {
            at == ADD -> AddPlantScreen(today, garden.plants, home) { plant -> GardenStore.put(plant); screen = MEET + plant.id }
            at == REMINDERS -> RemindersScreen(garden, home)
            at.startsWith(MEET) -> garden.plants.find { it.id == at.removePrefix(MEET) }?.let { MeetScreen(it, relatives(it), garden.remindersOn, home) { openFamily(it) } }
            at.startsWith(PLANT) -> garden.plants.find { it.id == at.removePrefix(PLANT) }?.let { PlantScreen(it, relatives(it), today, if (family != null) "Family" else "My garden", back, { openFamily(it) }) { screen = PHOTO + it.id } }
            at.startsWith(PHOTO) -> garden.plants.find { it.id == at.removePrefix(PHOTO) }?.let { p -> EditCustomScreen(p) { screen = PLANT + p.id } }
            at.startsWith(GATHER) -> garden.plants.find { it.id == at.removePrefix(GATHER) }?.let { p ->
                GatherScreen(p, relatives(p), back) { made -> family = made; screen = FAMILY + made }
            }
            at.startsWith(FAMILY) -> garden.plants.filter { it.family?.id == at.removePrefix(FAMILY) }.takeIf { it.isNotEmpty() }?.let { members ->
                FamilyScreen(members, today, home, { screen = PLANT + it.id }, { screen = GATHER + members.first().id })
            }
            else -> GardenScreen(garden.plants, today, hour, { screen = ADD }, { screen = REMINDERS }) { card ->
                family = card.first().family?.id
                screen = if (card.size > 1) FAMILY + card.cardId() else PLANT + card.first().id
            }
        }
    } }
}
