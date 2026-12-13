package com.ramadanplus.ui.groups

import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.GroupChallenge
import com.ramadanplus.data.model.GroupKhatma
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.GroupReminder
import com.ramadanplus.data.model.GroupStanding
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.core.design.isolated
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The small rules the groups screens need, kept out of the composables so they are tested on the
 * JVM instead of by looking at a screen.
 *
 * The join code is the piece that matters most: someone reads it off one phone and types it into
 * another. So it is normalised on the way in (Arabic-Indic digits from an Arabic keyboard, spaces,
 * dashes, lower case) and shown in groups of three, wrapped in left-to-right isolates so the
 * right-to-left paragraph around it cannot reorder it.
 */
object GroupsFormat {

    /**
     * The four timers the server accepts, with the words the row uses for each.
     *
     * They are hard-coded because the server takes exactly these and answers `400` for anything
     * else: a "custom" option would be a control that can only fail.
     */
    val DISAPPEARING_CHOICES: List<Pair<Int, String>> = listOf(
        0 to "مقفول",
        86_400 to "٢٤ ساعة",
        604_800 to "٧ أيام",
        7_776_000 to "٩٠ يوم",
    )

    /** What the group's timer is now, in the same words as the choices. */
    fun disappearingLabel(seconds: Int): String {
        val label = DISAPPEARING_CHOICES.firstOrNull { it.first == seconds }?.second
        return if (label == null || seconds == 0) {
            "الرسايل مش بتتمسح."
        } else {
            "الرسايل الجديدة بتتمسح بعد $label."
        }
    }

    private const val LRI = "\u2066"
    private const val PDI = "\u2069"

    /**
     * Characters that are easy to misread. The service's codes do not use them - the contract's
     * own example is `B4JN2M` and the fake draws from `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` - so a
     * code that contains one is worth copying rather than reading aloud.
     */
    private const val AMBIGUOUS = "IlO01"

    /** Upper-case Latin letters and digits only, with Arabic-Indic digits read as their value. */
    fun normalizeJoinCode(raw: String): String = buildString {
        for (character in raw) {
            val latin = when (character) {
                in '\u0660'..'\u0669' -> '0' + (character - '\u0660')
                in '\u06F0'..'\u06F9' -> '0' + (character - '\u06F0')
                else -> character
            }
            if (latin.isLetterOrDigit()) append(latin.uppercaseChar())
        }
    }

    /** The code in groups of three, for reading across a room: `B4JN2M` becomes `B4J N2M`. */
    fun formatJoinCode(code: String): String =
        normalizeJoinCode(code).chunked(3).filter { it.isNotEmpty() }.joinToString(" ")

    /** The same text inside left-to-right isolates, so RTL copy around it cannot reorder it. */
    fun isolatedJoinCode(code: String): String {
        val formatted = formatJoinCode(code)
        return if (formatted.isEmpty()) formatted else LRI + formatted + PDI
    }

    /** True when the code carries a character that is easy to misread. */
    fun hasAmbiguousCharacters(code: String): Boolean =
        normalizeJoinCode(code).any { it in AMBIGUOUS }

    /** What to say under the code field, or null when there is nothing to fix. */
    fun joinCodeProblem(raw: String): String? {
        val code = normalizeJoinCode(raw)
        return when {
            code.isEmpty() -> "اكتب كود المجموعة"
            code.length < 4 -> "الكود أقصر من أن يكون صحيحًا"
            else -> null
        }
    }

    /** "٣ أعضاء" and friends, with the count in Arabic-Indic figures like the rest of the app. */
    fun membersLine(count: Int): String = when {
        count <= 0 -> "لا أعضاء"
        count == 1 -> "عضو واحد"
        count == 2 -> "عضوان"
        count <= 10 -> "${ArabicText.digits(count)} أعضاء"
        else -> "${ArabicText.digits(count)} عضوًا"
    }

    /**
     * "مجموعة · ٤ أعضاء": the line under the group's own name (skin §27 G2).
     *
     * The word "مجموعة" is there because the same block draws a person elsewhere in the app, and a
     * name on its own does not say which of the two this is.
     */
    fun groupKindLine(count: Int): String = "مجموعة · " + membersLine(count)

    /**
     * The list row's second line (skin §20 G8): the member count, then the role.
     *
     * G8 is explicit that the role is written only when it is not "عضو": a row that says
     * "١٢ عضو · عضو" says the same thing twice.
     */
    fun groupRowMeta(count: Int, role: String): String {
        val members = membersLine(count)
        return if (role.isBlank() || role == "member") members else members + " · " + roleLabel(role)
    }

    /**
     * "٣ مختارين من ٨" (skin §35 S3), with the small counts in the words Arabic uses for them.
     *
     * The total is the number of people the picker is offering, so an empty picker reads as
     * "مفيش حد مختار من ٠", which is true and is why the picker draws its empty state instead.
     */
    fun selectionCounter(selected: Int, total: Int): String {
        val of = ArabicText.digits(total)
        return when (selected) {
            0 -> "مفيش حد مختار من $of"
            1 -> "واحد مختار من $of"
            2 -> "اتنين مختارين من $of"
            else -> ArabicText.digits(selected) + " مختارين من " + of
        }
    }

    /**
     * The list row's time (skin §20 G8): the clock for today, the day and month before that.
     *
     * A timestamp this app cannot read prints nothing rather than a plausible wrong hour, the same
     * rule the conversation list keeps. The date is wrapped in a left-to-right isolate because
     * "٣/١٢" inside an Arabic line is otherwise free to be reordered into "١٢/٣".
     */
    fun rowTime(
        iso: String?,
        nowMillis: Long = System.currentTimeMillis(),
        zone: TimeZone = TimeZone.getDefault(),
    ): String {
        val millis = parseIso(iso) ?: return ""
        val then = Calendar.getInstance(zone).apply { timeInMillis = millis }
        val now = Calendar.getInstance(zone).apply { timeInMillis = nowMillis }
        val sameDay = then.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            then.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
        if (!sameDay) {
            val day = ArabicText.digits(then.get(Calendar.DAY_OF_MONTH))
            val month = ArabicText.digits(then.get(Calendar.MONTH) + 1)
            return isolated(day + "/" + month)
        }
        val hour = then.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        val minute = then.get(Calendar.MINUTE)
        val suffix = if (then.get(Calendar.AM_PM) == Calendar.AM) "ص" else "م"
        return twoDigits(hour) + ":" + twoDigits(minute) + " " + suffix
    }

    /** A whole number of minutes or hours, always two Arabic-Indic digits. */
    private fun twoDigits(value: Int): String =
        ArabicText.digits(value / 10) + ArabicText.digits(value % 10)

    private val ISO_PATTERNS = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    )

    private fun parseIso(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        for (pattern in ISO_PATTERNS) {
            val format = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                if (!pattern.contains("XXX")) timeZone = TimeZone.getTimeZone("UTC")
            }
            try {
                format.parse(iso)?.let { return it.time }
            } catch (_: java.text.ParseException) {
                // Try the next shape; the server's format is fixed, but a stored value may be older.
            }
        }
        return null
    }

    /**
     * The people a picker offers, filtered by the search field the way [filterMembers] filters a
     * roster: by name only, and everyone while the field is empty.
     */
    fun filterPeople(people: List<PublicUser>, query: String): List<PublicUser> {
        val needle = query.trim()
        if (needle.isEmpty()) return people
        return people.filter { it.displayName.contains(needle, ignoreCase = true) }
    }

    fun roleLabel(role: String): String = when (role) {
        "owner" -> "المالك"
        "admin" -> "مشرف"
        "member" -> "عضو"
        else -> role
    }

    /** The owner first, then admins, then members, each by name, so the list reads the same twice. */
    fun sortMembers(members: List<GroupMember>): List<GroupMember> =
        members.sortedWith(compareBy({ roleRank(it.role) }, { it.displayName }))

    /**
     * The roster under the member search field. An empty or blank field shows everyone; anything
     * else keeps the members whose name contains it, case-folded so a Latin name matches either
     * way. Only the name is matched: the role label is on every row anyway, and matching it would
     * turn a search for one person into a search for a class of people.
     */
    fun filterMembers(members: List<GroupMember>, query: String): List<GroupMember> {
        val needle = query.trim()
        if (needle.isEmpty()) return members
        return members.filter { it.displayName.contains(needle, ignoreCase = true) }
    }

    private fun roleRank(role: String): Int = when (role) {
        "owner" -> 0
        "admin" -> 1
        else -> 2
    }

    /** What a share sheet carries: which group, the code, and what to do with it. */
    fun shareText(groupName: String, code: String): String =
        "انضم لمجموعة «$groupName» على رمضان بلس. كود الانضمام: ${formatJoinCode(code)}"

    // --- the shared board, challenges, the khatma and reminders -----------------------------

    /** A board row: the rank in Arabic-Indic figures, then the points. */
    fun standingLine(rank: Int, standing: GroupStanding): String =
        "${ArabicText.digits(rank)}. ${standing.displayName} · ${ArabicText.digits(standing.points)} نقطة"

    /** What a challenge is asking for, in the words of its target type. */
    fun challengeTargetLabel(targetType: String): String = when (targetType) {
        GroupChallenge.TARGET_QURAN_PAGES -> "صفحات قرآن"
        GroupChallenge.TARGET_FAJR_DAYS -> "أيام فجر"
        GroupChallenge.TARGET_DEEDS -> "أعمال اليوم"
        GroupChallenge.TARGET_ADHKAR -> "أذكار"
        else -> targetType
    }

    /** "١٠ صفحات قرآن" - the target with its unit. */
    fun challengeTargetLine(challenge: GroupChallenge): String =
        ArabicText.digits(challenge.targetValue) + " " + challengeTargetLabel(challenge.targetType)

    /** How many people joined, so a challenge card says something true before anyone opens it. */
    fun challengeParticipantsLine(challenge: GroupChallenge): String =
        when (challenge.participants.size) {
            0 -> "لسه محدش انضم"
            1 -> "عضو واحد انضم"
            2 -> "عضوان انضموا"
            else -> ArabicText.digits(challenge.participants.size) + " أعضاء انضموا"
        }

    /** The khatma's own progress: pages read of the 604 the server split. */
    fun khatmaProgressLine(khatma: GroupKhatma): String =
        ArabicText.digits(khatma.pagesRead) + " من " + ArabicText.digits(khatma.totalPages) + " صفحة"

    /** One member's share: "من صفحة ١ إلى ٧٦ · قرأ ١٢". */
    fun khatmaShareLine(fromPage: Int, toPage: Int, pagesRead: Int): String =
        "من صفحة ${ArabicText.digits(fromPage)} إلى ${ArabicText.digits(toPage)} · قرأ ${ArabicText.digits(pagesRead)}"

    /** A reminder row: its text and when it is for. */
    fun reminderLine(reminder: GroupReminder): String =
        reminder.text + " · " + if (reminder.repeat == GroupReminder.DAILY) "كل يوم" else "مرة واحدة"

    /**
     * Now, as the server wants it: ISO-8601 in UTC.
     *
     * `java.time` needs API 26 and this app supports 24, so the format is the one the in-memory
     * service already uses rather than a newer API behind a desugaring flag nobody enabled.
     */
    fun isoNow(now: Long = System.currentTimeMillis()): String = iso(now)

    fun isoInHours(hours: Int, now: Long = System.currentTimeMillis()): String =
        iso(now + hours.coerceAtLeast(0) * 60L * 60L * 1000L)

    fun isoInDays(days: Int, now: Long = System.currentTimeMillis()): String =
        iso(now + days.coerceAtLeast(0) * 24L * 60L * 60L * 1000L)

    private fun iso(millis: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date(millis))
    }

    /**
     * One Arabic line for a failed call. The server's own message is English on purpose and is
     * never shown; the screen picks its copy from the error type, so a server string can never
     * become half-translated UI text.
     */
    fun errorText(error: DataError): String = when (error) {
        is DataError.Validation -> "راجع البيانات المكتوبة"
        is DataError.Unauthorized -> "سجّل الدخول الأول عشان تشوف مجموعاتك"
        is DataError.TokenExpired -> "انتهت الجلسة، سجّل الدخول تاني"
        is DataError.Forbidden -> "مالكش صلاحية للخطوة دي"
        is DataError.NotFound -> "المجموعة أو الكود مش موجود"
        is DataError.Conflict -> "العملية مكررة أو مش مسموحة دلوقتي"
        is DataError.RateLimited -> "محاولات كتير، جرّب بعد شوية"
        is DataError.Transport -> "مفيش اتصال بالإنترنت"
        is DataError.Malformed -> "رد السيرفر مش مفهوم، جرّب تاني"
        is DataError.NotConfigured -> "السيرفر لسه مش متظبط في النسخة دي"
        is DataError.AssistantUnavailable -> "الخدمة مش متاحة دلوقتي، جرّب تاني"
        is DataError.Server -> "حصل خطأ في السيرفر، جرّب تاني"
    }
}
