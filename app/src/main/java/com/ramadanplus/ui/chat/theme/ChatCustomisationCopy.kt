package com.ramadanplus.ui.chat.theme

import androidx.compose.runtime.Composable
import java.util.Locale

/**
 * Every word the appearance sheet says, in the app's two languages.
 *
 * §34 is the rule: Arabic is the default and English is a mirror, and the digits follow the
 * interface language - Arabic-Indic in Arabic, Latin in English. The class is chosen from the
 * phone's language once per screen; the app has no `values-en` yet, and a screen that waited for one
 * would ship in Arabic only.
 */
class ChatCustomisationCopy(val arabic: Boolean) {

    companion object {
        fun forLanguage(language: String): ChatCustomisationCopy =
            if (language.lowercase(Locale.US).startsWith("en")) ChatCustomisationCopy(false) else ChatCustomisationCopy(true)

        @Composable
        fun current(): ChatCustomisationCopy = forLanguage(Locale.getDefault().language)
    }

    val title: String get() = if (arabic) "المظهر" else "Appearance"
    val done: String get() = if (arabic) "تمام" else "Done"

    // ---- the theme (X1) -----------------------------------------------------
    val theme: String get() = if (arabic) "الثيم" else "Theme"
    val followSystem: String get() = if (arabic) "حسب النظام" else "Follow the system"
    val night: String get() = if (arabic) "ليلي" else "Night"
    val day: String get() = if (arabic) "نهاري" else "Day"

    // ---- the message theme (§1.2) ------------------------------------------
    val messageTheme: String get() = if (arabic) "ثيم الرسايل" else "Message theme"

    fun messageThemeName(theme: ChatMessageTheme): String = when (theme) {
        ChatMessageTheme.PARCHMENT -> if (arabic) "ورق المصحف" else "Parchment"
        ChatMessageTheme.NIGHT_VIGIL -> if (arabic) "ليلة القدر" else "Night Vigil"
        ChatMessageTheme.OLIVE -> if (arabic) "زيتون الأندلس" else "Andalusian Olive"
        ChatMessageTheme.INK -> if (arabic) "حبر الخطاط" else "Calligrapher's Ink"
    }

    // ---- the accent (X1, X4) ------------------------------------------------
    val accent: String get() = if (arabic) "لون الأكسنت" else "Accent colour"
    val accentHint: String
        get() = if (arabic) {
            "الأكسنت بيلوّن الأفعال: دايرة الإرسال، التاب النشط، وبادچ غير المقروء."
        } else {
            "The accent colours the live marks: the send circle, the active tab and the unread badge."
        }
    val defaultBubbleNote: String
        get() = if (arabic) {
            "الأكسنت الافتراضي بيسيب الفقاعة زي واتساب بالظبط."
        } else {
            "The default accent leaves the bubble exactly as WhatsApp draws it."
        }
    val derivedBubble: String
        get() = if (arabic) "الفقاعة المشتقة من الأكسنت" else "The bubble this accent derives"

    // ---- the bubble (X2) ----------------------------------------------------
    val bubbleShape: String get() = if (arabic) "شكل الفقاعة" else "Bubble shape"

    // ---- the wall paper (§18), reached from here rather than drawn twice ----
    val wallpaper: String get() = if (arabic) "خلفية المحادثة" else "Chat wallpaper"

    /** X5: the one thing a person should know about where this lives. */
    val localOnly: String
        get() = if (arabic) {
            "التخصيص على الجهاز بس، ومش بيتزامن بين الأجهزة."
        } else {
            "Customisation stays on this device and does not sync."
        }

    fun accentName(accent: ChatAccent): String = when (accent.id) {
        ChatAccent.GREEN -> if (arabic) "أخضر" else "Green"
        ChatAccent.BLUE -> if (arabic) "أزرق" else "Blue"
        ChatAccent.PURPLE -> if (arabic) "بنفسجي" else "Purple"
        ChatAccent.GOLD -> if (arabic) "ذهبي" else "Gold"
        ChatAccent.RED -> if (arabic) "أحمر" else "Red"
        else -> if (arabic) "مخصص" else "Custom"
    }

    fun bubbleName(style: ChatBubbleStyle): String = when (style) {
        ChatBubbleStyle.WHATSAPP -> if (arabic) "واتساب" else "WhatsApp"
        ChatBubbleStyle.LEDGER -> if (arabic) "بلا ذيل" else "No tail"
        ChatBubbleStyle.ROUND -> if (arabic) "مدوّر" else "Round"
        ChatBubbleStyle.SQUARE -> if (arabic) "مربع" else "Square"
    }

    /** `٥٫٥٣:١` in Arabic, `5.53:1` in English. */
    fun ratioLine(text: Double, mark: Double): String {
        val textPart = ratio(text)
        return if (arabic) {
            "تباين النص " + textPart + " والتيك " + ratio(mark)
        } else {
            "Text " + textPart + ", tick " + ratio(mark)
        }
    }

    private fun ratio(value: Double): String {
        val plain = ChatContrast.format(value)
        return if (arabic) digits(plain).replace('.', '\u066B') + ":\u0661" else plain + ":1"
    }

    private fun digits(text: String): String = text.map { character ->
        if (character in '0'..'9') '\u0660' + (character - '0') else character
    }.joinToString("")
}
