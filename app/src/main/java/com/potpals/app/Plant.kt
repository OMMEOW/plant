package com.potpals.app

import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

/** Kinds of plant. Intervals are gentle starting points; people can change them per plant. */
enum class Species(
    val label: String,
    val waterEvery: Int,
    val feedEvery: Int,
    val tip: String,
    val names: List<String>,
) {
    Basil("Basil or tulsi", 2, 14, "Loves a sunny sill. Pinch the tips and it grows bushier.", listOf("Pesto", "Minty", "Leafy Lou")),
    Pothos("Money plant", 7, 30, "Happy in bright shade. Let the top of the soil dry first.", listOf("Penny", "Goldie", "Trailblazer")),
    Aloe("Aloe vera", 14, 60, "Plenty of light, very little water.", listOf("Vera", "Spike", "Cool Al")),
    Snake("Snake plant", 14, 60, "Nearly any light will do. Too much water is its only enemy.", listOf("Slinky", "Monty", "Stripes")),
    Cactus("Cactus", 21, 60, "Sunniest spot you have. Water only when the soil is bone dry.", listOf("Prickles", "Hugsy", "Señor Spike")),
    Tomato("Tomato", 2, 14, "Six hours of sun. In hot weather it may want water daily.", listOf("Cherry", "Tommy", "Big Red")),
    Rose("Rose", 3, 14, "Morning sun, and water at the soil, not on the leaves.", listOf("Rosie", "Duchess", "Blush")),
    PeaceLily("Peace lily", 6, 45, "Soft light. It flops when thirsty and perks up fast.", listOf("Lily", "Serena", "Grace")),
    Other("Something else", 5, 30, "Touch the soil. If the top feels dry, it is time to water.", listOf("Sprout", "Mystery", "Bean")),
}

enum class Personality(
    val title: String,
    val trait: String,
    val hello: String,
    val chatter: List<String>,
    val thirsty: String,
    val thanks: String,
) {
    Cheerleader("The Cheerleader", "Claps for everything you do", "You picked me! Best day ever!",
        listOf("Go you! Go me! Go sunshine!", "I grew a tiny bit. Did you see?", "You are doing brilliantly!"),
        "Water break! Who's with me?", "Woohoo! That hit the spot!"),
    Dreamer("The Dreamer", "Mostly napping in the light", "Oh, hello. Is it nap time yet?",
        listOf("Five more minutes of sun…", "I dreamt I was a tree.", "Mmm. Cosy."),
        "I dreamt of rain. Is it real?", "Ahh. Sweet dreams now."),
    Star("The Star", "Born for the best window", "Your star has arrived, darling.",
        listOf("Do get my good side.", "The sun follows me, you know.", "No autographs before noon."),
        "Darling, I'm simply parched!", "Finally! My sparkling water!"),
    Shy("The Shy One", "Quiet, sweet, blushes easily", "Um… hi. I like it here.",
        listOf("You came to see me?", "I made a new leaf. It's small.", "You're nice."),
        "Sorry to ask… a little water?", "Thank you. Really."),
    Dancer("The Dancer", "Never quite stands still", "Turn it up! I'm home!",
        listOf("Feel that breeze? That's my song.", "Left leaf! Right leaf!", "Dance with me!"),
        "Can't boogie with dry roots!", "Splash! And two, three, four!"),
    Thinker("The Thinker", "Has read every seed packet", "Greetings. I approve of this spot.",
        listOf("I think, therefore I stem.", "Patience is just slow growing.", "Interesting light today."),
        "By my notes, it is watering day.", "Most satisfactory. Thank you."),
    Explorer("The Explorer", "Wants to see over the balcony", "Wow! What's that? And that?",
        listOf("Is that a bird? A real bird?", "One day I'll reach that shelf.", "What's outside today?"),
        "Expedition low on water!", "Supplies restocked! Onward!"),
    Joker("The Joker", "Full of terrible plant puns", "Lettuce be friends!",
        listOf("I'm rooting for you!", "Don't leaf me hanging.", "I'm a bit of a sap, really."),
        "Dry humour is all I've got left!", "Well, that was re-leaf!");

    companion object {
        /** Picks from the personalities used least so far, so neighbours feel different. */
        fun next(existing: List<Plant>): Personality {
            val used = existing.groupingBy { it.personality }.eachCount()
            val least = entries.minOf { used[it] ?: 0 }
            return entries.filter { (used[it] ?: 0) == least }.random()
        }
    }
}

/** Two or more plants of the same kind that are shown and watered together. */
data class Family(val id: String, val name: String)

enum class Mood { Happy, Thirsty, Parched }

data class Plant(
    val id: String,
    val name: String,
    val species: Species,
    val personality: Personality,
    val homeSince: LocalDate,
    val waterEvery: Int,
    val lastWatered: LocalDate,
    val feedEvery: Int,
    val lastFed: LocalDate,
    /** What the person called it, when it isn't one of the built-in kinds. */
    val customKind: String? = null,
    /** File name of a cartoon made from their photo. */
    val photo: String? = null,
    val family: Family? = null,
) {
    val kind: String get() = customKind ?: species.label

    /** Two unnamed "something else" plants could be anything, so they never match. */
    fun sameKind(other: Plant): Boolean = species == other.species &&
        (species != Species.Other || !customKind.isNullOrBlank()) &&
        customKind.orEmpty().trim().equals(other.customKind.orEmpty().trim(), ignoreCase = true)

    /** Zero or less means due. A moisture sensor would replace this one calculation. */
    fun daysToWater(today: LocalDate): Int =
        ChronoUnit.DAYS.between(today, lastWatered.plusDays(waterEvery.toLong())).toInt()

    fun daysToFeed(today: LocalDate): Int =
        ChronoUnit.DAYS.between(today, lastFed.plusDays(feedEvery.toLong())).toInt()

    fun mood(today: LocalDate): Mood = when {
        daysToWater(today) > 0 -> Mood.Happy
        daysToWater(today) > -2 -> Mood.Thirsty
        else -> Mood.Parched
    }

    /** One short line for the small dashboard cards. */
    fun shortAge(today: LocalDate): String = age(today).let { if (", " in it) it.substringBefore(", ") + " old" else it }

    fun age(today: LocalDate): String {
        val p = Period.between(homeSince, today)
        val days = ChronoUnit.DAYS.between(homeSince, today).toInt()
        return when {
            days <= 0 -> "Brand new today"
            p.years > 0 && p.months > 0 -> "${count(p.years, "year")}, ${count(p.months, "month")} old"
            p.years > 0 -> "${count(p.years, "year")} old"
            p.months > 0 -> "${count(p.months, "month")} old"
            else -> "${count(days, "day")} old"
        }
    }
}

/** A family needs at least two members, so the last one left goes back to being on its own. */
fun tidyFamilies(plants: List<Plant>): List<Plant> {
    val sizes = plants.mapNotNull { it.family?.id }.groupingBy { it }.eachCount()
    return plants.map { if (it.family != null && sizes[it.family.id]!! < 2) it.copy(family = null) else it }
}

/** Dashboard cards: each family together, everyone else alone, thirstiest first. */
fun cards(plants: List<Plant>, today: LocalDate): List<List<Plant>> =
    plants.groupBy { it.family?.id ?: it.id }.values.sortedBy { c -> c.minOf { it.daysToWater(today) } }

fun List<Plant>.cardId(): String = first().let { it.family?.id ?: it.id }

fun count(n: Int, unit: String) = if (n == 1) "1 $unit" else "$n ${unit}s"

fun dueText(days: Int): String = when {
    days < -1 -> "${-days} days late"
    days == -1 -> "Since yesterday"
    days == 0 -> "Today"
    days == 1 -> "Tomorrow"
    else -> "In $days days"
}

/** "Rosie", "Rosie and Penny", "Rosie, Penny and Vera". */
fun joinNames(names: List<String>): String =
    if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString(", ") + " and " + names.last()
