package com.ramadanplus.ui.worship

import java.util.TimeZone

/**
 * Which clock the times on the prayer screen are printed on, and what the screen says about it.
 *
 * The rule, and the reason this file exists:
 *
 *   The app computes absolute instants for the chosen city's coordinates. Every screen then prints
 *   those instants on the device's own clock - the same clock as the countdown and the status bar
 *   beside them. One line is never printed on one clock while another line is printed on a
 *   different one.
 *
 * That is the only arrangement where the numbers can be trusted together: a person reads
 * "الفجر ٠٥:٠٨" and can compare it with their own watch without doing arithmetic. It also means a
 * device set to a different zone shows the same instants on its own clock, which is correct for a
 * traveller and confusing for anyone else, so when the device's zone is not the city's the screen
 * says so in one line instead of leaving the person to discover a two-hour gap.
 *
 * The bug this rule was written after: a CI emulator runs on UTC. The screen printed Cairo's times
 * as UTC instants (Fajr ٠٣:٠٨ instead of ٠٥:٠٨), which is arithmetically right and reads as a wrong
 * timetable. Nothing was miscalculated; the clock the numbers were printed on was not the clock the
 * person would compare them with, and nothing on screen said so.
 */
object PrayerClock {

    /** Every city in the catalogue is in Egypt, so the city's own zone is this one. */
    val cityZone: TimeZone get() = TimeZone.getTimeZone("Africa/Cairo")

    /**
     * The line under the city name when the device is not on the city's clock, or null when it is.
     *
     * Null is the normal case for the person this app is for: a phone in Egypt is on Cairo time, so
     * there is nothing to explain and no line is drawn.
     */
    fun zoneNotice(deviceZone: TimeZone, atMillis: Long): String? {
        val city = offsetMinutes(cityZone, atMillis)
        val device = offsetMinutes(deviceZone, atMillis)
        if (city == device) return null
        return "المواقيت بتوقيت جهازك (${offsetText(device)}) · القاهرة (${offsetText(city)})"
    }

    /**
     * The same finding, said where it cannot be missed and with what to do about it.
     *
     * The small grey line under the city was the right information in the wrong place: a person
     * whose phone is on the wrong zone sees a timetable that looks correct and is an hour or two
     * out. What this check can honestly claim is narrow, and it is exactly what it says - the
     * device's UTC offset differs from the city's - so it cannot cry wolf about a clock that is a
     * few minutes wrong inside the right zone. That case has no reliable test from inside the app,
     * and a warning that fires on nothing would be worse than none.
     */
    fun zoneWarning(deviceZone: TimeZone, atMillis: Long): String? {
        val city = offsetMinutes(cityZone, atMillis)
        val device = offsetMinutes(deviceZone, atMillis)
        if (city == device) return null
        return "توقيت جهازك (${offsetText(device)}) مختلف عن توقيت مصر (${offsetText(city)}). " +
            "المواقيت اللي تحت صح بتوقيت مصر، فاضبط توقيت الجهاز عليه."
    }

    private fun offsetMinutes(zone: TimeZone, atMillis: Long): Int = zone.getOffset(atMillis) / 60_000

    /** "UTC+٢" or "UTC-٣", in Arabic-Indic digits like the rest of the screen. */
    fun offsetText(offsetMinutes: Int): String {
        val sign = if (offsetMinutes < 0) "-" else "+"
        val absolute = kotlin.math.abs(offsetMinutes)
        val hours = absolute / 60
        val minutes = absolute % 60
        val tail = if (minutes == 0) {
            arabicDigits(hours)
        } else {
            arabicDigits(hours) + ":" + arabicDigits(minutes).padStart(2, '٠')
        }
        return "UTC$sign$tail"
    }
}
