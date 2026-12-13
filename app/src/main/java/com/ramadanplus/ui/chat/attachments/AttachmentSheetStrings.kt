package com.ramadanplus.ui.chat.attachments

import com.ramadanplus.ui.chat.media.MediaLanguage
import com.ramadanplus.ui.chat.media.MediaStrings

/**
 * The words the attachment sheet (skin §32, frames 222/223) prints, in both languages.
 *
 * §34 makes the app bilingual with Arabic as the default, and it takes the language as a parameter
 * rather than reading a switch that does not exist yet - the same rule [MediaStrings] follows, so
 * when the app-wide switch lands its value is passed in here and nothing in this package changes.
 *
 * Digits follow the interface language (§34b): Arabic-Indic in Arabic, Latin in English. The only
 * digit this sheet prints is the "1" on the view-once cell, and it comes from [MediaStrings.digits]
 * so it cannot disagree with the rest of the chat.
 */
object AttachmentsCopy {

    private fun pick(language: MediaLanguage, arabic: String, english: String): String =
        if (language == MediaLanguage.Arabic) arabic else english

    /** The sheet has no drawn title in A1, so this is what a screen reader announces for it. */
    fun title(language: MediaLanguage): String = pick(language, "المرفقات", "Attachments")

    fun close(language: MediaLanguage): String = pick(language, "إغلاق", "Close")

    /** A3: the label under each cell, at 11. */
    fun label(cell: AttachmentCell, language: MediaLanguage): String = when (cell) {
        AttachmentCell.Document -> pick(language, "مستند", "Document")
        AttachmentCell.Camera -> pick(language, "كاميرا", "Camera")
        AttachmentCell.Gallery -> pick(language, "المعرض", "Gallery")
        AttachmentCell.Audio -> pick(language, "صوت", "Audio")
        AttachmentCell.Location -> pick(language, "الموقع", "Location")
        AttachmentCell.Contact -> pick(language, "جهة اتصال", "Contact")
        AttachmentCell.Poll -> pick(language, "استطلاع", "Poll")
        AttachmentCell.Event -> pick(language, "حدث", "Event")
        AttachmentCell.ViewOnce -> pick(language, "مرة واحدة", "View once")
        AttachmentCell.Temporary -> pick(language, "مؤقتة", "Temporary")
        AttachmentCell.Stickers -> pick(language, "ملصقات", "Stickers")
        AttachmentCell.Gif -> pick(language, "GIF", "GIF")
    }

    /**
     * The one line under the grid.
     *
     * Ten of the twelve cells A2 draws have nothing behind them in this build, and the doc's own
     * rule is that a cell which cannot do anything must not be drawn as a control. So the grid keeps
     * the reference's shape with those cells dimmed and not tappable, and this line says in place
     * which two of them actually send something.
     */
    fun availableNote(language: MediaLanguage): String = pick(
        language,
        "المتاح دلوقتي: المعرض والملصقات. الباقي لسه مش متاح في النسخة دي.",
        "Available now: Gallery and Stickers. The rest isn't available in this build yet.",
    )

    /** The "1" inside the view-once cell, in the interface language's digits (§34b). */
    fun onceDigit(language: MediaLanguage): String = MediaStrings.digits(1, language)
}
