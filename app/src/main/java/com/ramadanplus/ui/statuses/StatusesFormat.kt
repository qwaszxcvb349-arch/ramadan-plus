package com.ramadanplus.ui.statuses

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * The words and the numbers under a status, worked out from the server's own timestamps.
 *
 * Plain Kotlin, no Android and no Compose, so the arithmetic can be held still by a test instead of
 * being checked by eye on a phone: a countdown that reads "بتتشال بعد ٢٣ س" when the server said
 * something else is a lie about the only thing a status is - a thing that expires.
 *
 * The server's `expires_at` and `created_at` are ISO 8601 in UTC. The phone never computes expiry
 * itself (the server decides that on every read); it only says how long is left on the one it was
 * handed.
 */
internal object StatusesFormat {

    /** Arabic-Indic digits, so a number reads as a number in this app. */
    fun arabic(value: Int): String = value.toString().map { digit ->
        "٠١٢٣٤٥٦٧٨٩"[digit - '0']
    }.joinToString("")

    /**
     * An ISO timestamp as milliseconds, or null when it cannot be read.
     *
     * Tolerant on purpose: the server sends `2026-12-13T18:40:00.000Z` today, and a value without
     * the fraction or without the zone must not turn into "expired" on a screen.
     */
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

    /** How long a status still has, in the words the reference uses. Null when the time is unreadable. */
    fun leftText(expiresAt: String?, nowMillis: Long): String? {
        val end = isoMillis(expiresAt) ?: return null
        val minutes = (end - nowMillis) / 60_000L
        if (minutes <= 0L) return "خلصت"
        val hours = minutes / 60L
        val rest = minutes % 60L
        return when {
            hours >= 1L && rest == 0L -> "بتتشال بعد ${arabic(hours.toInt())} س"
            hours >= 1L -> "بتتشال بعد ${arabic(hours.toInt())} س ${arabic(rest.toInt())} د"
            else -> "بتتشال بعد ${arabic(minutes.toInt())} د"
        }
    }

    /** The clock time of a moment, in the phone's own zone, as «٦:٤٠ ص». */
    fun clock(value: String?, zone: TimeZone = TimeZone.getDefault()): String? {
        val millis = isoMillis(value) ?: return null
        val calendar = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = millis }
        val hour = calendar.get(Calendar.HOUR)
        val minute = calendar.get(Calendar.MINUTE)
        val isMorning = calendar.get(Calendar.AM_PM) == Calendar.AM
        val shown = if (hour == 0) 12 else hour
        return arabic(shown) + ":" + arabic(minute).padStart(2, '٠') + " " + if (isMorning) "ص" else "م"
    }

    /**
     * The line under my own status: when it went up and when it goes.
     *
     * «اتنشرت النهاردة ٦:٤٠ ص · بتتشال بعد ٢٤ ساعة» is the reference's example; the tail here is the
     * real time left rather than a fixed day, because a status read at hour twenty saying "24 hours"
     * would be the same lie in the other direction.
     */
    fun publishedLine(
        createdAt: String?,
        expiresAt: String?,
        nowMillis: Long,
        zone: TimeZone = TimeZone.getDefault(),
    ): String {
        val clock = clock(createdAt, zone)
        val day = dayWord(createdAt, nowMillis, zone)
        val published = when {
            clock == null -> "اتنشرت"
            day == null -> "اتنشرت $clock"
            else -> "اتنشرت $day $clock"
        }
        val left = leftText(expiresAt, nowMillis)
        return if (left == null) published else "$published · $left"
    }

    /** «النهاردة» or «امبارح» or the date, from the server's timestamp in the phone's zone. */
    fun dayWord(value: String?, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): String? {
        val millis = isoMillis(value) ?: return null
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
     * How long ago somebody looked, in the words a person uses: «دلوقتي», «من ٥ دقايق», «من ساعتين»,
     * «امبارح», or the date. Null when the timestamp cannot be read, so the caller can say
     * «من وقت قريب» rather than print a zero.
     */
    fun seenAgo(value: String?, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): String? {
        val millis = isoMillis(value) ?: return null
        val minutes = ((nowMillis - millis) / 60_000L).coerceAtLeast(0L)
        return when {
            minutes < 1 -> "دلوقتي"
            minutes < 60 -> "من ${arabic(minutes.toInt())} دقايق"
            minutes < 24 * 60 -> {
                val hours = (minutes / 60).toInt()
                if (hours == 1) "من ساعة" else "من ${arabic(hours)} ساعات"
            }
            else -> dayWord(value, nowMillis, zone) ?: "من وقت قريب"
        }
    }

    /** «شاهدها ٥» in the tray, or the bare count when the number is the only thing that fits. */
    fun viewersText(count: Int): String =
        if (count <= 0) "لسه محدش شافها" else "شاهدها ${arabic(count)}"
}
