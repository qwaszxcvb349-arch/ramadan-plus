package com.ramadanplus.ui.extras.organiser

import com.ramadanplus.core.prayer.PrayerCalculator
import com.ramadanplus.core.prayer.PrayerSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * The organiser's plan, its day arithmetic and the two times it shows.
 *
 * The day keys are checked on the device's own clock, because that is the clock the person reads:
 * a day key that came from a UTC day number would roll the checklist over at 02:00 in Cairo.
 */
class RamadanOrganiserTest {

    private val cairo: TimeZone = TimeZone.getTimeZone("Africa/Cairo")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 10): Long =
        Calendar.getInstance(cairo).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    @Test
    fun `the plan is seven items with unique ids`() {
        assertEquals(7, RamadanOrganiser.items.size)
        assertEquals(7, RamadanOrganiser.total())
        assertEquals(RamadanOrganiser.items.size, RamadanOrganiser.items.map { it.id }.toSet().size)
        RamadanOrganiser.items.forEach { item ->
            assertTrue("${item.id} has no title", item.titleAr.isNotBlank())
            assertTrue("${item.id} has no hint", item.hintAr.isNotBlank())
        }
        assertTrue(
            "the two timed items must be in the plan",
            RamadanOrganiser.items.map { it.id }.containsAll(
                listOf(RamadanOrganiser.SUHOOR_ITEM, RamadanOrganiser.IFTAR_ITEM),
            ),
        )
    }

    @Test
    fun `the day key is the local calendar day, not a UTC one`() {
        assertEquals("2026-03-01", RamadanOrganiser.dayKey(millis(2026, 3, 1), cairo))
        // 23:30 in Cairo is still the same day locally, while UTC has already rolled over.
        assertEquals("2026-03-01", RamadanOrganiser.dayKey(millis(2026, 3, 1, hour = 23), cairo))
        assertEquals(
            "the same instant is a different local day in another zone",
            "2026-03-01",
            RamadanOrganiser.dayKey(millis(2026, 3, 1, hour = 23), TimeZone.getTimeZone("UTC")),
        )
    }

    @Test
    fun `a new day starts empty, and yesterday's ticks are not carried over`() {
        val yesterday = OrganiserDay("2026-03-01", setOf("wird", "fajr"))
        val today = RamadanOrganiser.forDay("2026-03-02", yesterday)
        assertEquals("2026-03-02", today.dateKey)
        assertTrue("a new day must start empty", today.done.isEmpty())
        assertEquals(0, RamadanOrganiser.doneCount(today))
    }

    @Test
    fun `the same day keeps its ticks, and an item that no longer exists is dropped`() {
        val stored = OrganiserDay("2026-03-02", setOf("wird", "an-item-that-was-removed"))
        val today = RamadanOrganiser.forDay("2026-03-02", stored)
        assertEquals(setOf("wird"), today.done)
    }

    @Test
    fun `ticking an item toggles it, and an unknown id changes nothing`() {
        var day = OrganiserDay("2026-03-02")
        day = RamadanOrganiser.toggle(day, "wird")
        assertEquals(setOf("wird"), day.done)
        day = RamadanOrganiser.toggle(day, "wird")
        assertTrue(day.done.isEmpty())
        assertEquals(day, RamadanOrganiser.toggle(day, "not-an-item"))
    }

    @Test
    fun `the day is complete only when all seven are ticked`() {
        var day = OrganiserDay("2026-03-02")
        RamadanOrganiser.items.dropLast(1).forEach { day = RamadanOrganiser.toggle(day, it.id) }
        assertFalse(RamadanOrganiser.isComplete(day))
        assertEquals(6, RamadanOrganiser.doneCount(day))
        day = RamadanOrganiser.toggle(day, RamadanOrganiser.items.last().id)
        assertTrue(RamadanOrganiser.isComplete(day))
        assertEquals(7, RamadanOrganiser.doneCount(day))
    }

    @Test
    fun `an unfinished today does not break the run it is still holding`() {
        val done = setOf("2026-03-01", "2026-03-02")
        assertEquals(
            "yesterday and the day before count while today is still open",
            2,
            RamadanOrganiser.streakDays(done, "2026-03-03", cairo),
        )
        assertEquals(
            "a finished today adds itself",
            3,
            RamadanOrganiser.streakDays(done + "2026-03-03", "2026-03-03", cairo),
        )
        assertEquals(
            "a missed day breaks the run",
            1,
            RamadanOrganiser.streakDays(setOf("2026-03-01", "2026-03-03"), "2026-03-03", cairo),
        )
        assertEquals(0, RamadanOrganiser.streakDays(emptySet(), "2026-03-03", cairo))
    }

    @Test
    fun `the previous day is a calendar step, across a month end and a DST change`() {
        assertEquals("2026-02-28", RamadanOrganiser.previousDay("2026-03-01", cairo))
        // Egypt's clocks move at the end of April; the day before is still the 23rd.
        assertEquals("2026-04-23", RamadanOrganiser.previousDay("2026-04-24", cairo))
        assertEquals("2026-04-30", RamadanOrganiser.previousDay("2026-05-01", cairo))
    }

    @Test
    fun `the suhoor and iftar times come from the same schedule the prayer screen uses`() {
        val schedule: PrayerSchedule = PrayerCalculator.forDate(30.0444, 31.2358, 2026, 3, 1)
        val suhoor = RamadanOrganiser.suhoorMillis(schedule)
        val iftar = RamadanOrganiser.iftarMillis(schedule)
        assertEquals(schedule.fajr - 30 * 60_000L, suhoor)
        assertEquals(schedule.maghrib, iftar)
        assertTrue("suhoor must end before iftar", suhoor < iftar)
        assertEquals(
            "a different lead moves the suhoor time, never the iftar",
            schedule.fajr - 10 * 60_000L,
            RamadanOrganiser.suhoorMillis(schedule, leadMinutes = 10),
        )
    }

    @Test
    fun `the stored day survives a round trip and refuses a broken key`() {
        val day = OrganiserDay("2026-03-02", setOf("wird", "iftar", "fajr"))
        val restored = RamadanOrganiser.decode(RamadanOrganiser.encode(day))
        assertEquals(day, restored)
        assertNull(RamadanOrganiser.decode("not-a-date|wird"))
        assertNull(RamadanOrganiser.decode(null))
        assertEquals("2026-03-02|", RamadanOrganiser.encode(OrganiserDay("2026-03-02")))
    }

    @Test
    fun `the finished days are stored and read back in order`() {
        val days = setOf("2026-03-02", "2026-03-01", "junk")
        assertEquals("2026-03-01,2026-03-02", RamadanOrganiser.encodeCompleteDays(days))
        assertEquals(setOf("2026-03-01", "2026-03-02"), RamadanOrganiser.decodeCompleteDays("2026-03-02,2026-03-01"))
        assertTrue(RamadanOrganiser.decodeCompleteDays(null).isEmpty())
    }
}
