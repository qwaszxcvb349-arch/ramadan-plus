package com.ramadanplus.ui.communities

/**
 * The small rules the five screens need, kept out of the composables so they are checked on the JVM
 * instead of by looking at a screen.
 *
 * Nothing here knows a language: the words live in [CommunitiesCopy], and this file answers in
 * values - a bucket, a problem, a sort order - that the copy turns into a sentence.
 */
object CommunitiesFormat {

    /**
     * §36 M4: a community's name is at most 100 characters, which the inventory states outright.
     *
     * The channel's name has no printed limit; the same 100 is used for it, and that is a choice
     * rather than a measurement - a name longer than a community's has no reason to be allowed.
     */
    const val NAME_LIMIT = 100

    /** The two letters a row shows before a picture arrives: the first of the first two words. */
    fun initials(name: String): String {
        val words = name.trim().split(' ', '\u00A0').filter { it.isNotBlank() }
        if (words.isEmpty()) return ""
        return words.take(2).mapNotNull { it.firstOrNull() }.joinToString("").uppercase()
    }

    /**
     * §37's correction on the reaction bar: sorted by count, largest first, so the biggest number is
     * at the reading edge. Ties keep the reference's own order - the heart before the like - because
     * `sortedByDescending` is stable and the model lists the heart first.
     */
    fun sortReactions(reactions: List<ChannelReaction>): List<ChannelReaction> =
        reactions.sortedByDescending { it.count }

    /** What is wrong with a name, or null when nothing is. */
    fun nameProblem(name: String, limit: Int = NAME_LIMIT): NameProblem? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> NameProblem.Blank
            trimmed.length > limit -> NameProblem.TooLong
            else -> null
        }
    }

    /**
     * How long ago an update was posted, as a bucket rather than a string.
     *
     * A clock that is behind the server's - which a phone's clock regularly is - would otherwise
     * read as a negative age, so anything in the future is "now" rather than a negative number.
     */
    fun relativeBucket(nowMillis: Long, thenMillis: Long): TimeBucket {
        val delta = nowMillis - thenMillis
        return when {
            delta < 60_000L -> TimeBucket.JustNow
            delta < 3_600_000L -> TimeBucket.Minutes((delta / 60_000L).toInt())
            delta < 24L * 3_600_000L -> TimeBucket.Hours((delta / 3_600_000L).toInt())
            delta < 48L * 3_600_000L -> TimeBucket.Yesterday
            else -> {
                val calendar = java.util.Calendar.getInstance()
                calendar.timeInMillis = thenMillis
                TimeBucket.Older(
                    day = calendar.get(java.util.Calendar.DAY_OF_MONTH),
                    month = calendar.get(java.util.Calendar.MONTH) + 1,
                )
            }
        }
    }
}

/** Why a name field will not accept what is in it. */
enum class NameProblem { Blank, TooLong }

/** An age, coarse enough to be drawn on one line and precise enough to be useful. */
sealed interface TimeBucket {
    data object JustNow : TimeBucket
    data class Minutes(val value: Int) : TimeBucket
    data class Hours(val value: Int) : TimeBucket
    data object Yesterday : TimeBucket
    data class Older(val day: Int, val month: Int) : TimeBucket
}
