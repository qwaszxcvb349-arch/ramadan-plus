package com.ramadanplus.ui.extras.status

/**
 * A status a person can set in one tap.
 *
 * [textAr] is what is written into the profile, so it is also what a friend reads: short, true of
 * a moment, and nothing that claims a state the app cannot know (it never says "صائم" on its own -
 * the person picks it).
 */
data class StatusPreset(val id: String, val textAr: String)

/** What [FriendStatus.validate] decides about the line the person typed or tapped. */
sealed interface StatusDraft {
    /** Clear the status: the profile's line goes back to empty. */
    data object Clear : StatusDraft

    /** Too long; [limit] is the cap. */
    data class TooLong(val limit: Int) : StatusDraft

    /** Write this text, already trimmed, with no line breaks. */
    data class Ready(val text: String) : StatusDraft
}

/** One row of the statuses list, with the fields the screen draws. */
data class StatusRow(
    val userId: String,
    val displayName: String,
    val username: String?,
    val status: String?,
)

/**
 * حالات الأصدقاء: what a status is, where it lives, and how the list is ordered.
 *
 * The status is the profile's own `bio` line, written with `PATCH /me` and read back from
 * `GET /friends`. That is deliberate: the backend has one free-text line per person and no
 * separate status endpoint, so inventing a second store would have made a status that only its
 * author could see. Using the bio means a friend really reads it, in the friends list, without a
 * new endpoint and without a second place for the same sentence.
 *
 * Plain Kotlin: no Android import, so the rules are covered by a JVM test.
 */
object FriendStatus {

    /**
     * The cap. The profile line is shared with the bio, and a status that fills a profile is not a
     * status; sixty characters is a sentence, which is what this is.
     */
    const val MAX_LENGTH = 60

    /** Any run of whitespace, so a returned line and a doubled space both land as one space. */
    private val WHITESPACE = Regex("[\\s\\u00A0]+")

    val presets: List<StatusPreset> = listOf(
        StatusPreset("fasting", "صائم"),
        StatusPreset("quran", "أقرأ القرآن"),
        StatusPreset("masjid", "في المسجد"),
        StatusPreset("dua", "أدعو"),
        StatusPreset("dhikr", "أذكر الله"),
        StatusPreset("sadaqah", "أتصدق"),
        StatusPreset("qiyam", "أقوم الليل"),
        StatusPreset("fine", "بخير"),
    )

    /**
     * What to do with the line the person submitted.
     *
     * A blank line is not an error: it is the way to clear a status, which is why the prompt calls
     * these statuses optional. Line breaks are flattened rather than refused, because the field is
     * one line and a keyboard's return key is not a mistake worth an error message.
     */
    fun validate(raw: String?): StatusDraft {
        val flattened = raw.orEmpty().replace(WHITESPACE, " ").trim()
        if (flattened.isEmpty()) return StatusDraft.Clear
        if (flattened.length > MAX_LENGTH) return StatusDraft.TooLong(MAX_LENGTH)
        return StatusDraft.Ready(flattened)
    }

    /** The status to draw for a stored profile line: null when there is nothing to say. */
    fun visible(bio: String?): String? {
        val trimmed = bio?.trim().orEmpty()
        return trimmed.ifEmpty { null }
    }

    /** How many friends have a status at all, for the line above the list. */
    fun withStatus(rows: List<StatusRow>): Int = rows.count { visible(it.status) != null }

    /**
     * Friends who have a status first, then the rest, each group by name.
     *
     * The list exists to show statuses, so a friend with nothing to say must not push one who has
     * something off the screen.
     */
    fun order(rows: List<StatusRow>): List<StatusRow> =
        rows.sortedWith(
            compareBy<StatusRow> { visible(it.status) == null }
                .thenBy { it.displayName },
        )
}
