package com.potpals.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** One friendly nudge a day, and only on days when something needs doing. */
object Reminders {
    const val DAILY = "com.potpals.app.DAILY"
    private const val CHANNEL = "care"

    fun allowed(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java).setAction(DAILY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val garden = GardenStore.garden.value
        if (!garden.remindersOn) return alarms.cancel(intent)
        val now = LocalDateTime.now()
        var at = now.toLocalDate().atTime(garden.reminderHour, 0)
        if (!at.isAfter(now)) at = at.plusDays(1)
        // Inexact on purpose: a few minutes either way is fine and needs no special permission.
        alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), intent)
    }

    fun owed(garden: Garden, now: LocalDateTime): Boolean =
        garden.remindersOn && now.hour >= garden.reminderHour && garden.remindedOn != now.toLocalDate()

    fun message(plants: List<Plant>, today: LocalDate): Pair<String, String>? {
        val thirsty = plants.filter { it.daysToWater(today) <= 0 }
        val hungry = plants.filter { it.daysToFeed(today) <= 0 }
        val food = if (hungry.isEmpty()) "" else "Plant food for ${joinNames(hungry.map { it.name })}."
        return when {
            thirsty.size == 1 -> "${thirsty[0].name} needs water" to
                listOf("“${thirsty[0].personality.thirsty}”", food).filter { it.isNotEmpty() }.joinToString(" ")
            thirsty.isNotEmpty() -> "${thirsty.size} plants need water" to
                listOf("${joinNames(thirsty.map { it.name })}.", food).filter { it.isNotEmpty() }.joinToString(" ")
            hungry.isNotEmpty() -> "Feeding day" to food
            else -> null
        }
    }

    fun notifyIfDue(context: Context) {
        message(GardenStore.garden.value.plants, LocalDate.now())?.let { (title, text) -> post(context, title, text) }
    }

    fun post(context: Context, title: String, text: String) {
        if (!allowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Plant care reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(1, NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(0xFF3F8A5B.toInt())
            .setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open).setAutoCancel(true).build())
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Runs for the daily alarm, but also after a restart or clock change, which may have swallowed it.
        val now = LocalDateTime.now()
        if (Reminders.owed(GardenStore.garden.value, now)) {
            Reminders.notifyIfDue(context)
            GardenStore.update { it.copy(remindedOn = now.toLocalDate()) }
        }
        Reminders.schedule(context)
    }
}
