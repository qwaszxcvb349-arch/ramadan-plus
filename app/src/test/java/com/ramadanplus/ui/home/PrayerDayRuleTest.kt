package com.ramadanplus.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The 24-hour rule's geometry, without a screen.
 *
 * The rule is the home screen's spine now, so where a dot lands and what counts as "elapsed" is a
 * fact a person reads as their day. Each case here is one of those readings.
 */
class PrayerDayRuleTest {

    private val day = listOf(
        "الفجر" to 5 * 60,
        "الظهر" to 11 * 60 + 45,
        "العصر" to 14 * 60 + 41,
        "المغرب" to 17 * 60,
        "العشاء" to 18 * 60 + 20,
    )

    @Test
    fun `midnight is the start of the rule and the next midnight is its end`() {
        val rule = PrayerDayRule.of(day, nowMinute = 0)
        assertEquals(0f, rule.fractionOf(0), 0.0001f)
        assertEquals(1f, rule.fractionOf(PrayerDayRule.MINUTES_IN_DAY), 0.0001f)
        assertEquals(0.5f, rule.fractionOf(12 * 60), 0.0001f)
    }

    @Test
    fun `the elapsed stretch starts at the first prayer, not at midnight`() {
        val beforeFajr = PrayerDayRule.of(day, nowMinute = 4 * 60)
        assertEquals("nothing has been lived yet", 0f, beforeFajr.elapsedFraction, 0.0001f)

        val afterFajr = PrayerDayRule.of(day, nowMinute = 6 * 60)
        val expected = (6 * 60 - 5 * 60) / PrayerDayRule.MINUTES_IN_DAY.toFloat()
        assertEquals(expected, afterFajr.elapsedFraction, 0.0001f)
    }

    @Test
    fun `the next prayer is the first one still ahead and the passed one is the last behind`() {
        val atNoon = PrayerDayRule.of(day, nowMinute = 12 * 60)
        assertEquals("العصر", atNoon.next?.name)
        assertEquals("الظهر", atNoon.lastPassed?.name)

        val beforeDawn = PrayerDayRule.of(day, nowMinute = 60)
        assertEquals("الفجر", beforeDawn.next?.name)
        assertNull("before the first prayer nothing has passed", beforeDawn.lastPassed)

        val afterIsha = PrayerDayRule.of(day, nowMinute = 23 * 60)
        assertNull("after العشاء there is no prayer left in the day", afterIsha.next)
        assertEquals("العشاء", afterIsha.lastPassed?.name)
    }

    @Test
    fun `the slots come out in time order however they arrive`() {
        val shuffled = listOf("العشاء" to 18 * 60 + 20, "الفجر" to 5 * 60, "المغرب" to 17 * 60)
        val rule = PrayerDayRule.of(shuffled, nowMinute = 0)
        assertEquals(listOf("الفجر", "المغرب", "العشاء"), rule.slots.map { it.name })
    }

    @Test
    fun `a prayer prints in the app's own digits`() {
        assertEquals("١١:٤٥", PrayerSlot("الظهر", 11 * 60 + 45).clockAr)
        assertEquals("٠٥:٠٠", PrayerSlot("الفجر", 5 * 60).clockAr)
    }

    @Test
    fun `a time outside the day is clamped rather than wrapped to the wrong end`() {
        val rule = PrayerDayRule.of(listOf("الفجر" to -30, "العشاء" to 25 * 60), nowMinute = 10 * 60)
        assertEquals(0, rule.slots.first().minuteOfDay)
        assertEquals(PrayerDayRule.MINUTES_IN_DAY, rule.slots.last().minuteOfDay)
    }
}
