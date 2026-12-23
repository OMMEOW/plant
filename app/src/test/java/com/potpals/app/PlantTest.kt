package com.potpals.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PlantTest {
    private val today = LocalDate.of(2026, 3, 10)
    private fun plant(name: String = "Rosie", watered: Long = 0, fed: Long = 0, home: LocalDate = today,
                      who: Personality = Personality.Shy) =
        Plant(name, name, Species.Rose, who, home, 3, today.minusDays(watered), 14, today.minusDays(fed))

    @Test fun waterCountdownAndMood() {
        assertEquals(3, plant(watered = 0).daysToWater(today))
        assertEquals(Mood.Happy, plant(watered = 2).mood(today))
        assertEquals(Mood.Thirsty, plant(watered = 3).mood(today))
        assertEquals(Mood.Thirsty, plant(watered = 4).mood(today))
        assertEquals(Mood.Parched, plant(watered = 5).mood(today))
    }

    @Test fun ageReadsNaturally() {
        assertEquals("Brand new today", plant().age(today))
        assertEquals("1 day old", plant(home = today.minusDays(1)).age(today))
        assertEquals("2 months old", plant(home = LocalDate.of(2026, 1, 5)).age(today))
        assertEquals("1 year, 1 month old", plant(home = LocalDate.of(2025, 2, 1)).age(today))
        assertEquals("2 years old", plant(home = LocalDate.of(2024, 3, 10)).age(today))
    }

    @Test fun reminderOnlySpeaksWhenNeeded() {
        assertNull(Reminders.message(listOf(plant()), today))
        assertEquals("Rosie needs water", Reminders.message(listOf(plant(watered = 3)), today)!!.first)
        val two = Reminders.message(listOf(plant("A", watered = 3), plant("B", watered = 9, fed = 14)), today)!!
        assertEquals("2 plants need water", two.first)
        assertEquals("A and B. Plant food for B.", two.second)
    }

    @Test fun reminderIsOwedOnceADayEvenIfLate() {
        val g = Garden(remindersOn = true, reminderHour = 8)
        assertFalse(Reminders.owed(g, today.atTime(7, 59)))
        assertTrue(Reminders.owed(g, today.atTime(9, 30)))
        assertFalse(Reminders.owed(g.copy(remindedOn = today), today.atTime(9, 30)))
        assertTrue(Reminders.owed(g.copy(remindedOn = today), today.plusDays(1).atTime(8, 0)))
        assertFalse(Reminders.owed(g.copy(remindersOn = false), today.atTime(9, 0)))
    }

    @Test fun familiesShareACardAndNeedTwoMembers() {
        val fam = Family("f", "Rosie")
        val a = plant("A", watered = 1).copy(family = fam); val b = plant("B", watered = 5).copy(family = fam); val c = plant("C", watered = 3)
        val shown = cards(listOf(c, a, b), today)
        assertEquals(listOf("f", "C"), shown.map { it.cardId() })
        assertNull(tidyFamilies(listOf(a, c))[0].family)
        assertEquals(fam, tidyFamilies(listOf(a, b))[0].family)
    }

    @Test fun customPlantsMatchByTheirTypedKind() {
        fun other(kind: String) = plant().copy(species = Species.Other, customKind = kind)
        assertTrue(other("Jade plant").sameKind(other(" jade Plant")))
        assertFalse(other("Jade plant").sameKind(other("Fern")))
        assertFalse(other("Rose").sameKind(plant()))
        assertFalse(other("").sameKind(other("")))
    }

    @Test fun cartoonCutsLeavesOutOfAPlainWall() {
        val w = 200; val h = 160
        val leaf = { x: Int, y: Int -> (x - 90) * (x - 90) + (y - 90) * (y - 90) < 45 * 45 }
        val art = Cartoon.draw(IntArray(w * h) { if (leaf(it % w, it / w)) 0xFF3C7A35.toInt() else 0xFFE8E0D4.toInt() }, w, h)!!
        assertEquals(255, art[90 * w + 90] ushr 24)
        assertEquals(0, art[10 * w + 10] ushr 24)
        val cut = Cartoon.trim(art, w, h)
        assertTrue("${cut.width} x ${cut.height}", cut.width in 90..112 && cut.height in 90..112)
        assertNull(Cartoon.draw(IntArray(w * h) { 0xFFE8E0D4.toInt() }, w, h))
    }

    @Test fun sunAndMoonTakeTurns() {
        assertEquals(0f, Sky.sun(6f)!!, 0.001f)
        assertEquals(0.5f, Sky.sun(12.5f)!!, 0.001f)
        assertNull(Sky.sun(19f))
        assertEquals(0f, Sky.moon(19f)!!, 0.001f)
        assertEquals(5f / 11f, Sky.moon(0f)!!, 0.001f)
        assertNull(Sky.moon(12f))
        for (h in 0..23) assertTrue((Sky.sun(h.toFloat()) == null) != (Sky.moon(h.toFloat()) == null))
        assertTrue(Sky.isDark(22f)); assertFalse(Sky.isDark(12f)); assertFalse(Sky.isDark(18f))
    }

    @Test fun firstEightPlantsAllGetDifferentPersonalities() {
        val garden = mutableListOf<Plant>()
        repeat(8) { garden += plant("p$it", who = Personality.next(garden)) }
        assertEquals(8, garden.map { it.personality }.toSet().size)
    }
}
