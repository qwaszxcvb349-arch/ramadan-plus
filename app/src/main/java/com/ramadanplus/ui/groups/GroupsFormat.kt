package com.ramadanplus.ui.groups

import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.GroupMember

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

    fun roleLabel(role: String): String = when (role) {
        "owner" -> "المالك"
        "admin" -> "مشرف"
        "member" -> "عضو"
        else -> role
    }

    /** The owner first, then admins, then members, each by name, so the list reads the same twice. */
    fun sortMembers(members: List<GroupMember>): List<GroupMember> =
        members.sortedWith(compareBy({ roleRank(it.role) }, { it.displayName }))

    private fun roleRank(role: String): Int = when (role) {
        "owner" -> 0
        "admin" -> 1
        else -> 2
    }

    /** What a share sheet carries: which group, the code, and what to do with it. */
    fun shareText(groupName: String, code: String): String =
        "انضم لمجموعة «$groupName» على رمضان بلس. كود الانضمام: ${formatJoinCode(code)}"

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
