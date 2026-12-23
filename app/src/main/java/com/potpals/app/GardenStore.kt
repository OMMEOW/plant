package com.potpals.app

import android.app.Application
import android.content.Context
import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors

data class Garden(
    val plants: List<Plant> = emptyList(),
    val remindersOn: Boolean = false,
    val reminderHour: Int = 8,
    /** The last day the daily reminder was handled, so it is never missed or repeated. */
    val remindedOn: LocalDate? = null,
)

/** The whole garden is a handful of plants, so it lives in one small private JSON file. */
object GardenStore {
    private val state = MutableStateFlow(Garden())
    val garden: StateFlow<Garden> = state
    private val disk = Executors.newSingleThreadExecutor()
    private lateinit var file: AtomicFile

    fun load(context: Context) {
        val base = File(context.filesDir, "garden.json")
        file = AtomicFile(base)
        if (!base.exists()) return
        try {
            state.value = decode(String(file.readFully()))
        } catch (e: Exception) {
            Log.e("PotPals", "Could not read the garden; keeping a copy", e)
            base.copyTo(File(context.filesDir, "garden-unreadable.json"), overwrite = true)
        }
    }

    fun put(plant: Plant) = update { g ->
        val known = g.plants.any { it.id == plant.id }
        g.copy(plants = if (known) g.plants.map { if (it.id == plant.id) plant else it } else g.plants + plant)
    }

    /** Puts back earlier care dates, leaving any other change alone. */
    fun undoCare(before: List<Plant>) = update { g ->
        g.copy(plants = g.plants.map { p -> before.find { it.id == p.id }?.let { p.copy(lastWatered = it.lastWatered, lastFed = it.lastFed) } ?: p })
    }

    fun water(ids: Set<String>, today: LocalDate) = update { g ->
        g.copy(plants = g.plants.map { if (it.id in ids) it.copy(lastWatered = today) else it })
    }

    /** Sets exactly who belongs to [family]. Anyone left out goes back to being on their own. */
    fun setFamily(family: Family, members: Set<String>) = update { g ->
        g.copy(plants = g.plants.map {
            if (it.id in members) it.copy(family = family) else if (it.family?.id == family.id) it.copy(family = null) else it
        })
    }

    fun remove(id: String) = update { g -> g.copy(plants = g.plants.filterNot { it.id == id }) }

    @Synchronized
    fun update(change: (Garden) -> Garden) {
        val next = change(state.value).let { it.copy(plants = tidyFamilies(it.plants)) }
        state.value = next
        disk.execute {
            val out = file.startWrite()
            try {
                out.write(encode(next).toByteArray())
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                Log.e("PotPals", "Could not save the garden", e)
            }
        }
    }

    private fun encode(g: Garden): String = JSONObject()
        .put("version", 1)
        .put("remindersOn", g.remindersOn)
        .put("reminderHour", g.reminderHour)
        .put("remindedOn", g.remindedOn?.toString() ?: "")
        .put("plants", JSONArray(g.plants.map {
            JSONObject()
                .put("id", it.id).put("name", it.name)
                .put("species", it.species.name).put("personality", it.personality.name)
                .put("homeSince", it.homeSince.toString())
                .put("waterEvery", it.waterEvery).put("lastWatered", it.lastWatered.toString())
                .put("feedEvery", it.feedEvery).put("lastFed", it.lastFed.toString())
                .put("customKind", it.customKind ?: "").put("photo", it.photo ?: "")
                .put("familyId", it.family?.id ?: "").put("familyName", it.family?.name ?: "")
        })).toString()

    private fun decode(text: String): Garden {
        val o = JSONObject(text)
        val list = o.getJSONArray("plants")
        return Garden(
            plants = (0 until list.length()).map { i ->
                val p = list.getJSONObject(i)
                Plant(
                    id = p.getString("id"), name = p.getString("name"),
                    species = Species.valueOf(p.getString("species")),
                    personality = Personality.valueOf(p.getString("personality")),
                    homeSince = LocalDate.parse(p.getString("homeSince")),
                    waterEvery = p.getInt("waterEvery"), lastWatered = LocalDate.parse(p.getString("lastWatered")),
                    feedEvery = p.getInt("feedEvery"), lastFed = LocalDate.parse(p.getString("lastFed")),
                    customKind = p.optString("customKind").ifEmpty { null }, photo = p.optString("photo").ifEmpty { null },
                    family = p.optString("familyId").ifEmpty { null }?.let { Family(it, p.optString("familyName")) },
                )
            },
            remindersOn = o.getBoolean("remindersOn"),
            reminderHour = o.getInt("reminderHour"),
            remindedOn = o.optString("remindedOn").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
        )
    }
}

class PotPalsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        GardenStore.load(this)
        Reminders.schedule(this)
    }
}
