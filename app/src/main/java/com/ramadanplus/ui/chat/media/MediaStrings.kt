package com.ramadanplus.ui.chat.media

import com.ramadanplus.core.design.ArabicText

/**
 * The app draws Arabic by default and English as its mirror (skin §34). The media rows take the
 * language as a parameter instead of reading a global switch, because the app-wide switch does not
 * exist yet: when it lands, its value is passed in here and nothing in this package changes.
 */
enum class MediaLanguage { Arabic, English }

/**
 * The words section 13 draws, in both languages.
 *
 * Two rows of the doc are written out exactly as it writes them, because they are the ones a
 * person reads to know whether a photo can still be opened: M9's "صورة عرض مرة واحدة" and M11's
 * "صورة عرض مرة واحدة، اتفتحت". The rest are ordinary labels.
 */
object MediaStrings {

    fun kindName(kind: MediaKind, language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> when (kind) {
            MediaKind.Image -> "صورة"
            MediaKind.Video -> "فيديو"
            MediaKind.Sticker -> "ملصق"
        }

        MediaLanguage.English -> when (kind) {
            MediaKind.Image -> "Photo"
            MediaKind.Video -> "Video"
            MediaKind.Sticker -> "Sticker"
        }
    }

    /** M9: what the caption slot says before the recipient opens it. */
    fun sealedViewOnce(kind: MediaKind, language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> kindName(kind, language) + " عرض مرة واحدة"
        MediaLanguage.English -> kindName(kind, language) + " · view once"
    }

    /** M11, corrected by the view-once report: the row after the recipient opened it. */
    fun openedViewOnce(kind: MediaKind, language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> sealedViewOnce(kind, language) + "، اتفتحت"
        MediaLanguage.English -> sealedViewOnce(kind, language) + " · opened"
    }

    /** The same row after fourteen days without an open. */
    fun expiredViewOnce(kind: MediaKind, language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> sealedViewOnce(kind, language) + "، منتهية"
        MediaLanguage.English -> sealedViewOnce(kind, language) + " · expired"
    }

    /** M12 and the M13 correction: the one word the sender sees once the other side opened it. */
    fun senderOpened(language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> "اتفتحت"
        MediaLanguage.English -> "Opened"
    }

    fun loading(language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> "جارٍ التحميل"
        MediaLanguage.English -> "Loading"
    }

    fun failed(language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> "تعذّر التحميل، اضغط للمحاولة"
        MediaLanguage.English -> "Couldn't load, tap to retry"
    }

    /**
     * M10 with nothing to open: the message arrived sealed and the server sent no file with it, so
     * the row says that instead of offering a tap that could only fail.
     */
    fun sealedNoFile(language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> "الملف لسه مجاش من السيرفر"
        MediaLanguage.English -> "the file hasn't arrived from the server"
    }

    /** A refusal the server will repeat: there is nothing to retry, so the row does not offer one. */
    fun unavailable(language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> "الملف مش متاح"
        MediaLanguage.English -> "Not available"
    }

    /** M13: the label on the "١" control that turns the chosen file into a view-once one. */
    fun onceToggle(language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> "عرض مرة واحدة"
        MediaLanguage.English -> "View once"
    }

    fun cancel(language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> "إلغاء"
        MediaLanguage.English -> "Cancel"
    }

    /** M14: the sheet's own title. */
    fun stickerSheet(language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> "الملصقات"
        MediaLanguage.English -> "Stickers"
    }

    fun close(language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> "إغلاق"
        MediaLanguage.English -> "Close"
    }

    /** M10: what tapping a sealed view-once bubble does, for the screen reader. */
    fun openOnce(kind: MediaKind, language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> "افتح " + kindName(kind, language) + " عرض مرة واحدة"
        MediaLanguage.English -> "Open " + kindName(kind, language) + ", view once"
    }

    /** M5: a video's length, "٠:٤٢" in Arabic and "0:42" in English (§34b). */
    fun duration(millis: Long?, language: MediaLanguage): String {
        val seconds = (millis ?: 0L).coerceAtLeast(0L) / 1000L
        val minutes = (seconds / 60L).toInt()
        val rest = (seconds % 60L).toInt()
        val tail = if (rest < 10) {
            digits(0, language) + digits(rest, language)
        } else {
            digits(rest, language)
        }
        return digits(minutes, language) + ":" + tail
    }

    /** §34b: Arabic-Indic digits in Arabic, Latin digits in English. */
    fun digits(number: Int, language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> ArabicText.digits(number)
        MediaLanguage.English -> number.toString()
    }
}
