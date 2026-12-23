package com.potpals.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable
fun RemindersScreen(garden: Garden, onBack: () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Reminders.allowed(context)) }
    LifecycleResumeEffect(Unit) { allowed = Reminders.allowed(context); onPauseOrDispose { } }
    fun save(change: (Garden) -> Garden) { GardenStore.update(change); Reminders.schedule(context) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = Reminders.allowed(context) }

    Column(
        Modifier.fillMaxSize().background(Ink.Page).systemBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        TopRow("Reminders", onBack)
        Row(
            Modifier.fillMaxWidth().sketchBox(Ink.Butter, 4)
                .toggleable(garden.remindersOn, remember { MutableInteractionSource() }, null, role = Role.Switch) { on ->
                    save { it.copy(remindersOn = on) }
                    if (on && !allowed && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                }.padding(18.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Remind me to water", style = Type.Button)
                Text("One message a day, only when a plant needs you.")
            }
            Switch(garden.remindersOn, null, colors = SwitchDefaults.colors(uncheckedTrackColor = Ink.Paper))
        }
        if (garden.remindersOn) {
            if (!allowed) {
                Text("Your phone is blocking messages from Pot Pals, so reminders can't reach you yet.")
                SketchButton("Open phone settings", {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }, Modifier.fillMaxWidth(), Ink.Blush)
            }
            Text("Best time for you", Modifier.padding(top = 6.dp), style = Type.Heading)
            for ((label, hour) in listOf("Morning, around 8" to 8, "Midday, around 12" to 12, "Evening, around 6" to 18))
                SketchChoice(label, garden.reminderHour == hour, { save { it.copy(reminderHour = hour) } })
            if (allowed) SketchButton("Send me a test", {
                Reminders.post(context, "Hello from your garden", "This is how a reminder will look.")
            }, Modifier.fillMaxWidth().padding(top = 8.dp), Ink.Paper, Doodle.Bell)
        }
    }
}
