package com.ramadanplus.ui.contacts.directory

import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.ui.chat.media.MediaLanguage
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * The small pieces of text the contacts and media screens build, kept out of the composables so
 * they can be read, and tested, without a device.
 *
 * §34b: digits follow the interface language and a phone number never does. There are no phone
 * numbers on these screens - the server returns none - so every number here goes through
 * [number] and follows the language, like the rest of the app.
 */
object DirectoryFormat {

    /** One day of a date-grouped list, with the label its header carries. */
    data class MediaDayGroup(val key: String, val label: String, val items: List<SharedMediaItem>)

    private val MONTHS_AR = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )

    private val MONTHS_EN = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    /**
     * The shapes the server's timestamps arrive in, the same four `ChatFormat` reads.
     *
     * It is repeated here rather than shared because `ChatFormat.parseIso` is private to that file
     * and this package may not edit it. A timestamp that cannot be read returns null, and the row
     * prints no date rather than a plausible wrong one.
     */
    private val PATTERNS = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    )

    fun isoMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        for (pattern in PATTERNS) {
            val format = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                if (!pattern.contains("XXX")) timeZone = TimeZone.getTimeZone("UTC")
            }
            try {
                format.parse(iso)?.let { return it.time }
            } catch (_: ParseException) {
                // Try the next shape. The server's format is fixed, but a stored value may be older.
            }
        }
        return null
    }

    /** A whole number in the interface's digits. */
    fun number(value: Int, language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> ArabicText.digits(value)
        MediaLanguage.English -> value.toString()
    }

    /**
     * The header a date group carries: today, yesterday, or the date itself.
     *
     * [nowMillis] is passed in rather than read here so the same input always prints the same
     * label, which is what makes this testable.
     */
    fun dayLabel(
        iso: String?,
        nowMillis: Long,
        zone: TimeZone = TimeZone.getDefault(),
        language: MediaLanguage = MediaLanguage.Arabic,
    ): String {
        val millis = isoMillis(iso) ?: return ""
        val then = Calendar.getInstance(zone).apply { timeInMillis = millis }
        val now = Calendar.getInstance(zone).apply { timeInMillis = nowMillis }
        val sameYear = then.get(Calendar.YEAR) == now.get(Calendar.YEAR)
        val sameDay = sameYear && then.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
        if (sameDay) return if (language == MediaLanguage.Arabic) "اليوم" else "Today"
        val yesterday = Calendar.getInstance(zone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        if (sameYear && then.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR)) {
            return if (language == MediaLanguage.Arabic) "أمس" else "Yesterday"
        }
        val day = then.get(Calendar.DAY_OF_MONTH)
        val month = then.get(Calendar.MONTH)
        val months = if (language == MediaLanguage.Arabic) MONTHS_AR else MONTHS_EN
        val name = months.getOrElse(month) { "" }
        val dayText = number(day, language)
        return if (sameYear) {
            "$dayText $name"
        } else {
            "$dayText $name " + number(then.get(Calendar.YEAR), language)
        }
    }

    /** The day a moment belongs to, as a key two items can be grouped by. */
    fun dayKey(iso: String?, zone: TimeZone = TimeZone.getDefault()): String {
        val millis = isoMillis(iso) ?: return ""
        val calendar = Calendar.getInstance(zone).apply { timeInMillis = millis }
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        return year.toString() + "-" + pad(month) + "-" + pad(day)
    }

    /** "٩:٤١ ص" in Arabic, "9:41 am" in English. */
    fun clockLabel(
        iso: String?,
        zone: TimeZone = TimeZone.getDefault(),
        language: MediaLanguage = MediaLanguage.Arabic,
    ): String {
        val millis = isoMillis(iso) ?: return ""
        val calendar = Calendar.getInstance(zone).apply { timeInMillis = millis }
        val hour = calendar.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        val minute = calendar.get(Calendar.MINUTE)
        val afternoon = calendar.get(Calendar.AM_PM) == Calendar.PM
        val hourText = number(hour, language)
        val minuteText = pad(minute, language)
        return when (language) {
            MediaLanguage.Arabic -> "$hourText:$minuteText " + if (afternoon) "م" else "ص"
            MediaLanguage.English -> "$hourText:$minuteText " + if (afternoon) "pm" else "am"
        }
    }

    /** A voice note's length: "٠:٤٢", or nothing when the server did not send a duration. */
    fun duration(durationMs: Long?, language: MediaLanguage): String {
        if (durationMs == null || durationMs <= 0) return ""
        val totalSeconds = durationMs / 1000
        val minutes = (totalSeconds / 60).toInt()
        val seconds = (totalSeconds % 60).toInt()
        return number(minutes, language) + ":" + pad(seconds, language)
    }

    /**
     * The host of a link, which is what a link row leads with.
     *
     * The row is a link the conversation already contains, so this only strips the scheme and the
     * path; it never rewrites the address itself.
     */
    fun host(link: String): String {
        var rest = link.trim()
        rest = rest.removePrefix("https://").removePrefix("http://")
        rest = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        return rest.removePrefix("www.")
    }

    private fun pad(value: Int): String = if (value < 10) "0$value" else value.toString()

    private fun pad(value: Int, language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> ArabicText.digits(value / 10) + ArabicText.digits(value % 10)
        MediaLanguage.English -> pad(value)
    }

    /**
     * The rows of a list grouped under the day they were sent, newest day first.
     *
     * The order inside a group is the order the server gave, which is the conversation's own `seq`
     * order: a list sorted by a device clock would disagree with the thread.
     */
    fun mediaDayGroups(
        items: List<SharedMediaItem>,
        nowMillis: Long,
        zone: TimeZone = TimeZone.getDefault(),
        language: MediaLanguage = MediaLanguage.Arabic,
    ): List<MediaDayGroup> {
        val groups = LinkedHashMap<String, MutableList<SharedMediaItem>>()
        for (item in items) {
            val key = dayKey(item.sentAtIso, zone)
            groups.getOrPut(key) { mutableListOf() } += item
        }
        return groups.map { (key, groupItems) ->
            val first = groupItems.first()
            MediaDayGroup(
                key = key,
                label = dayLabel(first.sentAtIso, nowMillis, zone, language),
                items = groupItems,
            )
        }
    }
}
