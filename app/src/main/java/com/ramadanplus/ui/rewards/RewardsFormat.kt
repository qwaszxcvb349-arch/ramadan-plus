package com.ramadanplus.ui.rewards

import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.RewardCertificate
import com.ramadanplus.data.model.RewardItem
import java.util.Calendar
import java.util.TimeZone

/**
 * The rewards screens' Arabic text, as pure functions.
 *
 * The rule text is built from the server's `rule_kind` and `rule_value`, never from a sentence the
 * server sends: the words are the app's, the numbers are the server's. A kind this build does not
 * know is drawn as "شرط غير معروف" instead of being guessed at, because a reward that claims the
 * wrong condition is worse than one that admits it cannot explain itself.
 *
 * No Android type is used here, so every string is pinned by a unit test.
 */
object RewardsFormat {

    private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"

    private val MONTHS_AR = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )

    fun digits(text: String): String = buildString(text.length) {
        text.forEach { character ->
            val index = character - '0'
            if (index in 0..9) append(ARABIC_DIGITS[index]) else append(character)
        }
    }

    fun number(value: Int): String = digits(value.toString())

    /** How a reward is earned, in the app's words, from the server's rule. */
    fun ruleAr(item: RewardItem): String = when (item.ruleKind) {
        "none" -> "متاح من البداية"
        "points" -> number(item.ruleValue) + " نقطة"
        "fajr_days" -> number(item.ruleValue) + " يومًا من رجال الفجر"
        "khatma_complete" -> "إتمام ختمة واحدة"
        "deed_days" -> number(item.ruleValue) + " يومًا من أعمال رمضان"
        else -> "شرط غير معروف"
    }

    /** "٣ من ٨" - what is held out of the whole catalogue. */
    fun countAr(earned: Int, total: Int): String = number(earned) + " من " + number(total)

    /** The state of one reward row. */
    fun stateAr(item: RewardItem): String = if (item.earned) "حصلت عليه" else "لم تحصل عليه بعد"

    /**
     * "١١ ديسمبر ٢٠٢٦" for an ISO timestamp, or null when there is no date to show.
     *
     * The server's timestamps are UTC; the person reads them in their own zone, which is why the
     * zone is a parameter instead of a hidden default.
     */
    fun dateAr(iso: String?, zone: TimeZone = TimeZone.getDefault()): String? {
        val millis = parseIso(iso) ?: return null
        val calendar = Calendar.getInstance(zone).apply { timeInMillis = millis }
        return number(calendar.get(Calendar.DAY_OF_MONTH)) + " " +
            MONTHS_AR[calendar.get(Calendar.MONTH)] + " " +
            number(calendar.get(Calendar.YEAR))
    }

    /** A certificate's line: its title, its serial and the day it was issued. */
    fun certificateLineAr(certificate: RewardCertificate, zone: TimeZone = TimeZone.getDefault()): String {
        val parts = mutableListOf(certificate.titleAr.ifBlank { "شهادة" })
        // The serial stays exactly as the server issued it: it is an identifier a person may have
        // to quote back, and rewriting its digits would make it a different string.
        if (certificate.serial.isNotBlank()) parts += "رقم " + certificate.serial
        dateAr(certificate.issuedAt, zone)?.let { parts += it }
        return parts.joinToString(" · ")
    }

    /** The Arabic name of a points-event kind, for the history rows. */
    fun kindAr(kind: String): String = when (kind) {
        "quran_page" -> "صفحة قرآن"
        "morning_adhkar" -> "أذكار الصباح"
        "evening_adhkar" -> "أذكار المساء"
        "daily_deed" -> "عمل اليوم"
        "wird_complete" -> "إكمال الورد"
        "fajr_record" -> "رجال الفجر"
        "khatma_complete" -> "إكمال الختمة"
        else -> "نقاط"
    }

    /**
     * "+٥" for a credit; the history never carries a deduction today, but a sign is not invented.
     *
     * The sign is preceded by a left-to-right mark (U+200E). Without it the sign is a neutral in an
     * Arabic paragraph and the bidi algorithm is free to move it to the other side of the number,
     * so the same row reads "+٥" in one line and "٥+" in another depending on what surrounds it.
     */
    fun amountAr(amount: Int): String = when {
        amount > 0 -> LRM + "+" + number(amount)
        amount < 0 -> LRM + "-" + number(-amount)
        else -> number(0)
    }

    /** The left-to-right mark: invisible, and the only thing that pins a sign to its number here. */
    private const val LRM = "\u200E"

    /**
     * Parses the contract's ISO-8601 timestamps. Returns null rather than a made-up time when the
     * string is not one, so a bad timestamp draws no date instead of a false one.
     */
    fun parseIso(iso: String?): Long? {
        val text = iso?.trim().orEmpty()
        if (text.length < 10) return null
        val year = text.substring(0, 4).toIntOrNull() ?: return null
        val month = text.substring(5, 7).toIntOrNull() ?: return null
        val day = text.substring(8, 10).toIntOrNull() ?: return null
        val hour = text.drop(11).take(2).toIntOrNull() ?: 0
        val minute = text.drop(14).take(2).toIntOrNull() ?: 0
        val second = text.drop(17).take(2).toIntOrNull() ?: 0
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, hour, minute, second)
        }
        return calendar.timeInMillis
    }
}

/**
 * The Arabic line for a failed call, over the contract's error codes.
 *
 * A server message never becomes UI text: the code decides the words, so this is a table and not
 * a passthrough.
 */
object RewardsCopy {

    fun errorAr(error: DataError): String = when (error) {
        is DataError.NotConfigured -> "المكافآت تحتاج الخادم، ولم يُضبط عنوانه بعد."
        is DataError.Unauthorized, is DataError.TokenExpired -> "سجّل الدخول أولًا لتظهر مكافآتك."
        is DataError.Forbidden -> "هذا اللقب أو الإطار لم تحصل عليه بعد."
        is DataError.NotFound -> "لم نجد هذا العنصر."
        is DataError.RateLimited -> "محاولات كثيرة في وقت قصير. انتظر قليلًا ثم أعد المحاولة."
        is DataError.Conflict -> "تمت العملية من قبل."
        is DataError.Validation -> "لم يُقبل الطلب. راجع البيانات."
        is DataError.Transport -> "لا اتصال بالشبكة الآن."
        is DataError.Malformed -> "وصل رد غير مفهوم من الخادم."
        is DataError.Server -> "الخادم لم يستجب كما ينبغي."
        is DataError.AssistantUnavailable -> "الخدمة غير متاحة الآن."
    }

    /** True when the only thing standing in the way is a session, which the screen can say plainly. */
    fun needsSession(error: DataError): Boolean =
        error is DataError.Unauthorized || error is DataError.TokenExpired
}
