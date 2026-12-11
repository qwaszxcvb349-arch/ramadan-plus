package com.ramadanplus.notifications

import com.ramadanplus.core.prayer.PrayerSchedule
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three meal reminders: the times they count from, the day they land on, and the minutes the
 * person is allowed to choose.
 *
 * The alarm itself is Android's, but everything that decides when it rings is here, so this is the
 * part that can be wrong in a way the person would notice - a suhoor reminder for a meal that
 * already happened, or one that never comes back tomorrow.
 */
class MealReminderPlanTest {

    private val cairo: TimeZone = TimeZone.getTimeZone("Africa/Cairo")

    private fun at(hour: Int, minute: Int, dayOfMonth: Int = 11): Long {
        val calendar = Calendar.getInstance(cairo)
        calendar.clear()
        calendar.set(2026, Calendar.DECEMBER, dayOfMonth, hour, minute, 0)
        return calendar.timeInMillis
    }

    private fun day(dayOfMonth: Int = 11): PrayerSchedule = PrayerSchedule(
        fajr = at(5, 10, dayOfMonth),
        sunrise = at(6, 35, dayOfMonth),
        dhuhr = at(11, 50, dayOfMonth),
        asr = at(14, 40, dayOfMonth),
        maghrib = at(16, 58, dayOfMonth),
        isha = at(18, 20, dayOfMonth),
    )

    private val today = day(11)
    private val tomorrow = day(12)
    private val offset = cairo.getOffset(at(12, 0))

    @Test
    fun `the shipped minutes are the ones the reminder defaults already name`() {
        val suhoor = ReminderDefaults.of(NotificationKind.Suhoor)!!
        val imsak = ReminderDefaults.of(NotificationKind.Imsak)!!
        val iftar = ReminderDefaults.of(NotificationKind.Iftar)!!

        assertEquals("suhoor default", -suhoor.offsetMinutes, MealTimes.DEFAULT.suhoorMinutesBeforeFajr)
        assertEquals("imsak default", -imsak.offsetMinutes, MealTimes.DEFAULT.imsakMinutesBeforeFajr)
        assertEquals("iftar default", iftar.offsetMinutes, MealTimes.DEFAULT.iftarMinutesAfterMaghrib)
    }

    @Test
    fun `each reminder counts from its own prayer`() {
        val suhoor = MealReminderPlan.scheduleFor(NotificationKind.Suhoor, MealTimes.DEFAULT)!!
        assertEquals(ReminderAnchor.Fajr, suhoor.anchor)
        assertEquals(-60, suhoor.offsetMinutes)

        val imsak = MealReminderPlan.scheduleFor(NotificationKind.Imsak, MealTimes.DEFAULT)!!
        assertEquals(ReminderAnchor.Fajr, imsak.anchor)
        assertEquals(-10, imsak.offsetMinutes)

        val iftar = MealReminderPlan.scheduleFor(NotificationKind.Iftar, MealTimes.DEFAULT)!!
        assertEquals(ReminderAnchor.Maghrib, iftar.anchor)
        assertEquals(0, iftar.offsetMinutes)

        assertNull("a non-meal kind has no meal schedule", MealReminderPlan.scheduleFor(NotificationKind.Wird, MealTimes.DEFAULT))
    }

    @Test
    fun `suhoor and iftar land on today while they are still ahead`() {
        val earlyMorning = at(2, 0)
        assertEquals(
            "suhoor is an hour before today's Fajr",
            at(4, 10),
            MealReminderPlan.nextFire(NotificationKind.Suhoor, MealTimes.DEFAULT, today, tomorrow, earlyMorning, offset),
        )
        assertEquals(
            "iftar is today's Maghrib",
            at(16, 58),
            MealReminderPlan.nextFire(NotificationKind.Iftar, MealTimes.DEFAULT, today, tomorrow, at(12, 0), offset),
        )
    }

    @Test
    fun `a reminder whose moment has gone comes back tomorrow rather than never`() {
        // Noon: suhoor was at 04:10 this morning.
        assertEquals(
            "tomorrow's suhoor, not today's",
            at(4, 10, dayOfMonth = 12),
            MealReminderPlan.nextFire(NotificationKind.Suhoor, MealTimes.DEFAULT, today, tomorrow, at(12, 0), offset),
        )
        // Nine at night: iftar has gone too, so the next one is tomorrow's Maghrib.
        assertEquals(
            at(16, 58, dayOfMonth = 12),
            MealReminderPlan.nextFire(NotificationKind.Iftar, MealTimes.DEFAULT, today, tomorrow, at(21, 0), offset),
        )
    }

    @Test
    fun `edited minutes move the same reminder`() {
        val earlyMorning = at(2, 0)
        val later = MealTimes.DEFAULT.with(NotificationKind.Suhoor, 120)
        assertEquals(
            at(3, 10),
            MealReminderPlan.nextFire(NotificationKind.Suhoor, later, today, tomorrow, earlyMorning, offset),
        )
        val iftarLater = MealTimes.DEFAULT.with(NotificationKind.Iftar, 15)
        assertEquals(
            at(17, 13),
            MealReminderPlan.nextFire(NotificationKind.Iftar, iftarLater, today, tomorrow, at(12, 0), offset),
        )
    }

    @Test
    fun `the minutes a person can choose are bounded per kind`() {
        val times = MealTimes.DEFAULT
        assertEquals("suhoor cannot be five minutes before Fajr", 15, times.with(NotificationKind.Suhoor, 5).suhoorMinutesBeforeFajr)
        assertEquals("suhoor cannot be three hours early", 180, times.with(NotificationKind.Suhoor, 600).suhoorMinutesBeforeFajr)
        assertEquals("imsak cannot pass Fajr", 0, times.with(NotificationKind.Imsak, -20).imsakMinutesBeforeFajr)
        assertEquals("imsak stays inside the hour", 60, times.with(NotificationKind.Imsak, 90).imsakMinutesBeforeFajr)
        assertEquals("iftar cannot be delayed an hour", 30, times.with(NotificationKind.Iftar, 60).iftarMinutesAfterMaghrib)

        // One kind's change leaves the other two exactly as they were.
        val changed = times.with(NotificationKind.Imsak, 25)
        assertEquals(MealTimes.DEFAULT_SUHOOR, changed.suhoorMinutesBeforeFajr)
        assertEquals(MealTimes.DEFAULT_IFTAR, changed.iftarMinutesAfterMaghrib)
        assertEquals(25, changed.imsakMinutesBeforeFajr)
    }

    @Test
    fun `the store keeps each kind and clamps a value an older build left behind`() {
        val prefs = FakeMealPrefs()
        val store = MealReminderSettingsStore(prefs)

        assertEquals("an empty store is the defaults", MealTimes.DEFAULT, store.load())

        store.set(NotificationKind.Suhoor, 90)
        store.set(NotificationKind.Iftar, 10)
        val loaded = store.load()
        assertEquals(90, loaded.suhoorMinutesBeforeFajr)
        assertEquals(10, loaded.iftarMinutesAfterMaghrib)
        assertEquals("the kind that was not touched keeps its default", MealTimes.DEFAULT_IMSAK, loaded.imsakMinutesBeforeFajr)

        prefs.values["minutes_imsak"] = 500
        assertEquals("a stored value outside the range is clamped on the way out", 60, store.load().imsakMinutesBeforeFajr)
    }

    @Test
    fun `saving a whole plan writes every kind`() {
        val prefs = FakeMealPrefs()
        val store = MealReminderSettingsStore(prefs)
        store.save(MealTimes(suhoorMinutesBeforeFajr = 75, imsakMinutesBeforeFajr = 15, iftarMinutesAfterMaghrib = 5))

        assertEquals(75, prefs.values["minutes_suhoor"])
        assertEquals(15, prefs.values["minutes_imsak"])
        assertEquals(5, prefs.values["minutes_iftar"])
        assertTrue("nothing else is written", prefs.values.keys.all { it.startsWith("minutes_") })
    }

    private class FakeMealPrefs : MealReminderPrefs {
        val values = mutableMapOf<String, Int>()

        override fun getInt(key: String, fallback: Int): Int = values[key] ?: fallback

        override fun setInt(key: String, value: Int) {
            values[key] = value
        }
    }
}
