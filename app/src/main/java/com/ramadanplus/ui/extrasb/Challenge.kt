package com.ramadanplus.ui.extrasb

/**
 * تحدي العائلة - the family challenge.
 *
 * A challenge is a group's shared goal: a target, a window of days, and each participant's
 * progress. The prompt lists it among the extras, and the deployed service already keeps it under
 * a group, so "family" here means the group the family made - the app does not invent a second
 * kind of membership.
 *
 * The rules below are the server's own (`POST /groups/:id/challenges`): a title of 2 to 80
 * characters, a target type from four, a positive target value, and a window with an end after its
 * start. Checking them here means the screen refuses a draft the server would reject anyway, in
 * Arabic, before a round trip.
 */
enum class ChallengeTarget(val key: String, val labelAr: String, val unitAr: String) {
    QuranPages("quran_pages", "صفحات القرآن", "صفحة"),
    FajrDays("fajr_days", "أيام الفجر", "يوم"),
    Deeds("deeds", "أعمال اليوم", "عمل"),
    Adhkar("adhkar", "الأذكار", "ذكر"),
    ;

    companion object {
        fun fromKey(key: String?): ChallengeTarget? = entries.firstOrNull { it.key == key }
    }
}

/** A challenge as the person is filling it in, before it goes to the server. */
data class ChallengeDraft(
    val title: String = "",
    val description: String = "",
    val target: ChallengeTarget = ChallengeTarget.QuranPages,
    val targetValue: Int = 30,
    val startsAt: String = "",
    val endsAt: String = "",
) {
    val titleLength: Int get() = title.trim().length

    val descriptionLength: Int get() = description.trim().length
}

object ChallengeRules {

    const val MIN_TITLE = 2
    const val MAX_TITLE = 80
    const val MAX_DESCRIPTION = 300
    const val MIN_TARGET = 1
    const val MAX_TARGET = 100_000

    sealed interface Verdict {
        data object Ok : Verdict
        data class Problem(val messageAr: String) : Verdict
    }

    /**
     * Every rule the server enforces on a new challenge, in the order a person meets them.
     *
     * The dates are compared as the ISO-8601 UTC strings the server stores: same shape, same
     * zone, so the later instant sorts later as text. A malformed date is refused rather than
     * guessed at.
     */
    fun check(draft: ChallengeDraft): Verdict {
        if (draft.titleLength < MIN_TITLE) return Verdict.Problem("اسم التحدي قصير جدًا.")
        if (draft.titleLength > MAX_TITLE) {
            return Verdict.Problem("اسم التحدي أطول من " + ExtrasBNumbers.digits(MAX_TITLE) + " حرف.")
        }
        if (draft.descriptionLength > MAX_DESCRIPTION) {
            return Verdict.Problem("الوصف أطول من " + ExtrasBNumbers.digits(MAX_DESCRIPTION) + " حرف.")
        }
        if (draft.targetValue < MIN_TARGET) return Verdict.Problem("حدّد هدفًا أكبر من صفر.")
        if (draft.targetValue > MAX_TARGET) return Verdict.Problem("الهدف أكبر من الحد المسموح.")
        if (IsoDates.dayNumber(draft.startsAt) == null) return Verdict.Problem("تاريخ البداية غير صحيح.")
        if (IsoDates.dayNumber(draft.endsAt) == null) return Verdict.Problem("تاريخ النهاية غير صحيح.")
        if (draft.endsAt <= draft.startsAt) return Verdict.Problem("النهاية يجب أن تكون بعد البداية.")
        return Verdict.Ok
    }
}

/** The numbers a challenge draws: how far the group got, and how long is left. */
object ChallengeMath {

    /** The target reached, as a whole percent, never above 100. */
    fun percent(progress: Int, target: Int): Int {
        if (target <= 0) return 0
        val reached = (progress.coerceAtLeast(0).toLong() * 100L) / target.toLong()
        return reached.coerceAtMost(100L).toInt()
    }

    /** The days from [todayIso] to [endsAtIso]; negative once the window has closed. */
    fun daysLeft(endsAtIso: String, todayIso: String): Int? {
        val end = IsoDates.dayNumber(endsAtIso) ?: return null
        val today = IsoDates.dayNumber(todayIso) ?: return null
        return end - today
    }

    /** "١٥ من ٣٠ صفحة" - the progress line, in the target's own unit. */
    fun progressAr(progress: Int, target: Int, targetType: String): String {
        val unit = ChallengeTarget.fromKey(targetType)?.unitAr ?: ""
        val read = ExtrasBNumbers.digits(progress.coerceAtLeast(0))
        val goal = ExtrasBNumbers.digits(target.coerceAtLeast(0))
        return read + " من " + goal + " " + unit
    }

    /** The line under a challenge: the window, said in words a person would use. */
    fun windowAr(daysLeft: Int?): String = when {
        daysLeft == null -> "المدة غير معروفة."
        daysLeft > 1 -> "باقي " + ExtrasBNumbers.digits(daysLeft) + " يومًا."
        daysLeft == 1 -> "باقي يوم واحد."
        daysLeft == 0 -> "آخر يوم."
        else -> "انتهى التحدي."
    }

    /** The participant at the top, or null for a challenge nobody has joined. */
    fun leader(participants: List<ChallengeParticipant>): ChallengeParticipant? =
        participants.maxByOrNull { it.progress }
}

/**
 * Calendar days from an ISO-8601 string, without `java.time`.
 *
 * `minSdk` is 24 with no core library desugaring, so `java.time` is not available on every device
 * the app supports. What the extras need is a day count, not a date library: the civil-from-days
 * algorithm turns a year, month and day into a day number, and the difference between two day
 * numbers is the number of days between them.
 */
object IsoDates {

    /** The day number of the `yyyy-MM-dd` at the front of [iso], or null if it is not that shape. */
    fun dayNumber(iso: String): Int? {
        val text = iso.trim()
        if (text.length < 10) return null
        if (text[4] != '-' || text[7] != '-') return null
        val year = text.substring(0, 4).toIntOrNull() ?: return null
        val month = text.substring(5, 7).toIntOrNull() ?: return null
        val day = text.substring(8, 10).toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        return civilToDayNumber(year, month, day)
    }

    /** Today as `yyyy-MM-dd`, from a millisecond clock and a zone offset, so tests can fix it. */
    fun isoDay(epochMillis: Long, zoneOffsetMillis: Int): String {
        val day = Math.floorDiv(epochMillis + zoneOffsetMillis, DAY_MILLIS)
        return isoDayOf(day.toInt())
    }

    /** [iso] moved by [days] calendar days, as `yyyy-MM-dd`; the same text when it cannot be read. */
    fun plusDays(iso: String, days: Int): String {
        val day = dayNumber(iso) ?: return iso
        return isoDayOf(day + days)
    }

    /** The `yyyy-MM-dd` of a day number. */
    fun isoDayOf(dayNumber: Int): String {
        val (year, month, dayOfMonth) = dayNumberToCivil(dayNumber)
        return pad(year, 4) + "-" + pad(month, 2) + "-" + pad(dayOfMonth, 2)
    }

    /** The first instant of [iso] as a millisecond clock value in the given zone, or null. */
    fun startOfDayMillis(iso: String, zoneOffsetMillis: Int): Long? {
        val day = dayNumber(iso) ?: return null
        return day.toLong() * DAY_MILLIS - zoneOffsetMillis
    }

    private fun pad(value: Int, width: Int): String {
        val text = value.toString()
        return if (text.length >= width) text else "0".repeat(width - text.length) + text
    }

    // Howard Hinnant's civil-from-days, the version every standard library uses.
    private fun civilToDayNumber(year: Int, month: Int, day: Int): Int {
        val y = if (month <= 2) year - 1 else year
        val era = (if (y >= 0) y else y - 399) / 400
        val yearOfEra = y - era * 400
        val monthShift = if (month > 2) month - 3 else month + 9
        val dayOfYear = (153 * monthShift + 2) / 5 + day - 1
        val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
        return era * 146_097 + dayOfEra - 719_468
    }

    private fun dayNumberToCivil(dayNumber: Int): Triple<Int, Int, Int> {
        val z = dayNumber + 719_468
        val era = (if (z >= 0) z else z - 146_096) / 146_097
        val dayOfEra = z - era * 146_097
        val yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365
        val year = yearOfEra + era * 400
        val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
        val monthShift = (5 * dayOfYear + 2) / 153
        val day = dayOfYear - (153 * monthShift + 2) / 5 + 1
        val month = if (monthShift < 10) monthShift + 3 else monthShift - 9
        return Triple(if (month <= 2) year + 1 else year, month, day)
    }

    private const val DAY_MILLIS = 86_400_000L
}
