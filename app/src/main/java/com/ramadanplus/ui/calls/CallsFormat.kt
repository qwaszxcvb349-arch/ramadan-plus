package com.ramadanplus.ui.calls

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The words and the numbers on the call screens, as plain Kotlin.
 *
 * Two digit sets, on purpose, because the reference asks for two:
 *  - the live timer inside a call is latin digits and left-to-right (§٢٥ E2), so a countdown does not
 *    flip inside an Arabic layout;
 *  - durations and counts in the history and the details are Arabic-Indic, like every other number
 *    in this app.
 *
 * Everything here is a function of values handed to it, so a test can hold it still. Nothing reads a
 * clock by itself.
 */
internal object CallsFormat {

    private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"

    /** Arabic-Indic digits, so a number reads as a number in this app. */
    fun arabic(value: Int): String = value.toString().map { digit ->
        ARABIC_DIGITS[digit - '0']
    }.joinToString("")

    /**
     * The live timer: latin digits, `MM:SS` under an hour and `H:MM:SS` over it.
     *
     * §٢٥ E2 pins this one to latin digits with an explicit LTR direction, which is also what a
     * person expects of a stopwatch: the digits must not reorder when the app is in Arabic.
     */
    fun timer(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val rest = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, rest)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, rest)
        }
    }

    /** A finished call's length, in the app's own digits: «٤:٠٥» or «١٢:٣٠». */
    fun duration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val rest = safe % 60L
        val tail = arabic(rest.toInt()).padStart(2, '٠')
        return if (hours > 0L) {
            arabic(hours.toInt()) + ":" + arabic(minutes.toInt()).padStart(2, '٠') + ":" + tail
        } else {
            arabic(minutes.toInt()) + ":" + tail
        }
    }

    /** §٢٥ C3: the direction of a call, in one word. */
    fun directionWord(direction: CallDirection): String = when (direction) {
        CallDirection.Outgoing -> "صادرة"
        CallDirection.Incoming -> "واردة"
        CallDirection.Missed -> "فائتة"
    }

    /**
     * The line under the name inside a call, from the server's own `state`.
     *
     * Five states, five sentences, and no sixth: a call the server still calls `ringing` is still
     * ringing, even at minute five, because the server is the one that decides when a ring became a
     * missed call.
     */
    fun stateWord(call: CallInfo): String = when (call.state) {
        "ringing" -> "بيرن…"
        "answered" -> "متصل"
        "declined" -> "رفض المكالمة"
        "missed" -> "مردش"
        "ended" -> if (call.endReason == "hangup") "انتهت المكالمة" else "خلصت"
        else -> call.state
    }

    /** The clock time of a moment, in the phone's own zone, as «٦:٤٠ م». */
    fun clock(millis: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val calendar = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = millis }
        val hour = calendar.get(Calendar.HOUR)
        val minute = calendar.get(Calendar.MINUTE)
        val isMorning = calendar.get(Calendar.AM_PM) == Calendar.AM
        val shown = if (hour == 0) 12 else hour
        return arabic(shown) + ":" + arabic(minute).padStart(2, '٠') + " " + if (isMorning) "ص" else "م"
    }

    /** «النهاردة» or «امبارح» or the date, from a moment in the phone's zone. */
    fun dayWord(millis: Long, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val then = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = millis }
        val today = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = nowMillis }
        val sameDay = then.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            then.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
        if (sameDay) return "النهاردة"
        today.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = then.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            then.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
        if (yesterday) return "امبارح"
        return arabic(then.get(Calendar.DAY_OF_MONTH)) + "/" + arabic(then.get(Calendar.MONTH) + 1)
    }

    /**
     * §٢٥ C3's second line: the direction and when it happened.
     *
     * A missed call also carries how long it rang, because "rang for 45 seconds and stopped" is a
     * different fact from "they saw it and declined".
     */
    fun historyLine(call: CallInfo, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val started = isoMillis(call.startedAt)
        val when_ = if (started == null) {
            ""
        } else {
            dayWord(started, nowMillis, zone) + " " + clock(started, zone)
        }
        val head = directionWord(call.directionWord)
        val tail = when {
            call.directionWord == CallDirection.Missed -> when_
            call.durationSeconds <= 0L -> when_
            else -> when_ + " · " + duration(call.durationSeconds)
        }
        return if (tail.isBlank()) head else "$head · $tail"
    }

    /** §٣٥ S3: «٣ مختارين من ٨». */
    fun selectionCounter(selected: Int, total: Int): String =
        arabic(selected) + " مختارين من " + arabic(total)

    /** §٣٨ D4: the section header over the participant list. */
    fun participantsTitle(count: Int): String = when (count) {
        0 -> "مفيش مشاركين"
        1 -> "مشارك واحد"
        2 -> "مشاركين"
        else -> arabic(count) + " مشاركين"
    }

    /** §٣٨ D2: the kind of call and how long it lasted, under the name. */
    fun detailsLine(call: CallInfo): String {
        val kind = if (call.isVideo) "مكالمة فيديو" else "مكالمة صوتية"
        val state = stateWord(call)
        return if (call.durationSeconds > 0L) {
            "$kind · " + duration(call.durationSeconds) + " · " + state
        } else {
            "$kind · " + state
        }
    }

    /** The letter a contact is filed under, for the alphabetical list. */
    fun sectionLetter(name: String): String {
        val first = name.trim().firstOrNull() ?: return "#"
        return if (first.isLetter()) first.uppercaseChar().toString() else "#"
    }

    /** An ISO 8601 instant as milliseconds, or null when it cannot be read. */
    fun isoMillis(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        var cleaned = value.trim().removeSuffix("Z").substringBefore('.')
        if (cleaned.length == 16) cleaned += ":00"
        return try {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            format.timeZone = TimeZone.getTimeZone("UTC")
            format.parse(cleaned)?.time
        } catch (failure: Exception) {
            null
        }
    }

    /** A moment as the ISO shape the rest of the app passes around, for tests and for logs. */
    fun isoOf(millis: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date(millis))
    }
}
