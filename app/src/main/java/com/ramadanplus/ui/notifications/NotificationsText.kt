package com.ramadanplus.ui.notifications

import com.ramadanplus.core.design.ArabicText
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * §34: the app ships Arabic first and an English mirror. A screen picks its words by this, and
 * Arabic is what anything that is not explicitly English gets - the doc's own default.
 */
enum class NoticeLang {
    Arabic,
    English,
    ;

    companion object {
        fun of(languageTag: String?): NoticeLang =
            if (languageTag?.lowercase(Locale.US)?.startsWith("en") == true) English else Arabic
    }
}

/**
 * Every word and every number the in-app notification screen prints (skin reference §19, §30, §34).
 *
 * The copy is here rather than inside the composable so a plain JVM test can read it: what the
 * screen says when the server refuses, and how a count is written, are claims worth asserting.
 *
 * §34b: the digits follow the interface language - Arabic-Indic in Arabic, Latin in English. §34's
 * letter-spacing rule is not in here because it is a property of a text style, not of a string; the
 * card applies it, and it is zero for Arabic.
 */
object NotificationsText {

    /** The brand row on the card (§19 N3) and the screen's own heading (§19 N1). */
    fun appName(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "رمضان بلس"
        NoticeLang.English -> "RAMADAN+"
    }

    // --- the header's two controls (§19 N1) --------------------------------------------------

    fun showLess(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "إظهار أقل"
        NoticeLang.English -> "Show less"
    }

    fun showAll(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "إظهار الكل"
        NoticeLang.English -> "Show all"
    }

    // --- states ------------------------------------------------------------------------------

    fun loading(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "بنجهّز الإشعارات..."
        NoticeLang.English -> "Loading notifications…"
    }

    fun emptyTitle(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "مفيش إشعارات"
        NoticeLang.English -> "No notifications"
    }

    fun emptyBody(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "أول ما تيجي رسالة جديدة هتلاقيها هنا، فوق خلفية محادثتك."
        NoticeLang.English -> "A new message shows up here, over your own chat wallpaper."
    }

    fun failedTitle(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "مش قادرين نجيب الإشعارات"
        NoticeLang.English -> "Couldn't load notifications"
    }

    /**
     * The English line under a failure. Arabic uses the app's own [com.ramadanplus.ui.chat.ChatFormat.loadErrorLabel],
     * which already names the reason; there is no English twin of that table yet, so English says
     * the one thing that is always true.
     */
    fun failedBody(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "حاول تاني بعد شوية."
        NoticeLang.English -> "Check your connection and try again."
    }

    fun retry(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "حاول تاني"
        NoticeLang.English -> "Try again"
    }

    /** Under a collapsed stack: how many cards the "show less" pill is holding back. */
    fun moreHidden(count: Int, lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> when (count) {
            1 -> "وإشعار كمان"
            2 -> "وإشعارين كمان"
            in 3..10 -> "و" + compact(count, lang) + " إشعارات كمان"
            else -> "و" + compact(count, lang) + " إشعار كمان"
        }
        NoticeLang.English -> "and " + compact(count, lang) + " more"
    }

    /** §19 N5: the list is the newest page of conversations, and the rest is in the chat tab. */
    fun olderHint(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "الإشعارات الأحدث بس. المحادثات الأقدم في تاب المحادثات."
        NoticeLang.English -> "Newest only. Older conversations are in the Chats tab."
    }

    // --- the header's count (§19 N1: the app name with a count under it) ----------------------

    /**
     * "٥ إشعارات · ٢ جديدة".
     *
     * Arabic counts by the noun's own rules: one, two, then the plural up to ten, then the singular
     * again - the same reason the app writes «٤ أعضاء» and not «٤ عضو».
     */
    fun countLine(total: Int, unread: Int, lang: NoticeLang): String {
        val head = when (lang) {
            NoticeLang.Arabic -> when {
                total <= 0 -> "مفيش إشعارات"
                total == 1 -> "إشعار واحد"
                total == 2 -> "إشعارين"
                total in 3..10 -> compact(total, lang) + " إشعارات"
                else -> compact(total, lang) + " إشعار"
            }
            NoticeLang.English -> when (total) {
                1 -> "1 notification"
                else -> compact(total, lang) + " notifications"
            }
        }
        if (unread <= 0) return head
        val tail = when (lang) {
            NoticeLang.Arabic -> when (unread) {
                1 -> "واحد جديد"
                2 -> "اتنين جداد"
                in 3..10 -> compact(unread, lang) + " جداد"
                else -> compact(unread, lang) + " جديد"
            }
            NoticeLang.English -> compact(unread, lang) + " new"
        }
        return head + " · " + tail
    }

    // --- the relative time on the card (§19 N3: 11.5dp) --------------------------------------

    fun now(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "الآن"
        NoticeLang.English -> "now"
    }

    fun yesterday(lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> "أمس"
        NoticeLang.English -> "Yesterday"
    }

    fun minutesShort(minutes: Int, lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> compact(minutes, lang) + " د"
        NoticeLang.English -> compact(minutes, lang) + "m"
    }

    fun hoursShort(hours: Int, lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> compact(hours, lang) + " س"
        NoticeLang.English -> compact(hours, lang) + "h"
    }

    /**
     * How long ago [millis] was, in the shortest form that is still true.
     *
     * A moment in the future reads "now" rather than a negative number, and an unreadable one
     * (0) reads nothing at all: a card with a wrong hour on it is worse than a card with none.
     */
    fun relative(millis: Long, nowMillis: Long, zone: TimeZone, lang: NoticeLang): String {
        if (millis <= 0L) return ""
        val diff = nowMillis - millis
        if (diff < MINUTE_MILLIS) return now(lang)
        val then = Calendar.getInstance(zone).apply { timeInMillis = millis }
        val current = Calendar.getInstance(zone).apply { timeInMillis = nowMillis }
        if (sameDay(then, current)) {
            val minutes = (diff / MINUTE_MILLIS).toInt()
            if (minutes < 60) return minutesShort(minutes, lang)
            return hoursShort(minutes / 60, lang)
        }
        val yesterdayCal = Calendar.getInstance(zone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        if (sameDay(then, yesterdayCal)) return yesterday(lang)
        return dateLabel(then, current, lang)
    }

    // --- numbers (§30 rule, §34b digits) -----------------------------------------------------

    /** §30: a count of a thousand and more is written short, one decimal at most. */
    fun compact(value: Int, lang: NoticeLang): String {
        if (value < 1_000) return digits(value, lang)
        val whole = value / 1_000
        val rest = value % 1_000
        val text = if (rest == 0) {
            whole.toString()
        } else {
            // One decimal, rounded down: 1_999 is «١.٩ ألف», never «٢ ألف» for a number that is not.
            String.format(Locale.US, "%d.%d", whole, rest / 100)
        }
        return when (lang) {
            NoticeLang.Arabic -> arabicDigits(text) + " ألف"
            NoticeLang.English -> text + "k"
        }
    }

    /** §34b: Arabic-Indic digits in Arabic, Latin in English. */
    fun digits(value: Int, lang: NoticeLang): String = when (lang) {
        NoticeLang.Arabic -> ArabicText.digits(value)
        NoticeLang.English -> value.toString()
    }

    /** The same rule for a string that already holds digits, such as a date. */
    fun arabicDigits(text: String): String = text.map { character ->
        if (character in '0'..'9') ARABIC_INDIC_ZERO + (character - '0') else character
    }.joinToString("")

    private const val ARABIC_INDIC_ZERO = '\u0660'
    private const val MINUTE_MILLIS = 60_000L

    private fun sameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    /** "١٢/١٢", and the year too once the card is from another one. */
    private fun dateLabel(then: Calendar, current: Calendar, lang: NoticeLang): String {
        val day = then.get(Calendar.DAY_OF_MONTH)
        val month = then.get(Calendar.MONTH) + 1
        val parts = if (then.get(Calendar.YEAR) == current.get(Calendar.YEAR)) {
            listOf(day, month)
        } else {
            listOf(day, month, then.get(Calendar.YEAR))
        }
        val text = parts.joinToString("/") { part -> part.toString().padStart(2, '0') }
        return when (lang) {
            NoticeLang.Arabic -> arabicDigits(text)
            NoticeLang.English -> text
        }
    }
}
