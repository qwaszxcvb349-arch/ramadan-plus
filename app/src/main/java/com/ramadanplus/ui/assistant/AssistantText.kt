package com.ramadanplus.ui.assistant

import com.ramadanplus.data.model.AssistantCredit
import com.ramadanplus.data.model.AssistantSource

/**
 * The small text decisions the assistant screen makes, kept out of the composable so they can be
 * checked on the JVM: how the server's answer becomes paragraphs, what the confidence means in
 * Arabic, and whether a server message is Arabic enough to show as it was sent.
 */

/**
 * The answer split into paragraphs on blank lines, with the emphasis markers the model writes
 * removed. Nothing else is touched: every word, every newline inside a paragraph and every
 * diacritic stays exactly as the server sent it.
 */
fun assistantParagraphs(answer: String): List<String> =
    answer.split("\n\n")
        .map { paragraph -> tidyNestedQuotes(stripEmphasis(paragraph.trim())) }
        .filter { it.isNotEmpty() }

/**
 * A hadith that itself contains a quoted saying, placed inside the answer's own quotation, arrives
 * with two levels of `«...»` and reads on screen like a mistake.
 *
 * The fix is display only: the outer pair stays, and an inner pair is drawn with `‹...›`. Not one
 * character of the text is removed, reordered or normalised - the words and their diacritics are the
 * proof that the quote came from the corpus, and the server substituted it precisely so they would
 * arrive exactly as the source published them.
 */
fun tidyNestedQuotes(text: String): String {
    if (!text.contains('«') && !text.contains('»')) return text
    val out = StringBuilder(text.length)
    var depth = 0
    for (character in text) {
        when (character) {
            '«' -> {
                depth++
                out.append(if (depth > 1) '\u2039' else '«')
            }
            '»' -> {
                out.append(if (depth > 1) '\u203A' else '»')
                if (depth > 0) depth--
            }
            else -> out.append(character)
        }
    }
    return out.toString()
}

/**
 * Removes the paired `**` emphasis markers the model wraps around a phrase, because a raw pair of
 * asterisks on screen reads as a typo. A lone asterisk is left alone: it may be part of the text.
 */
internal fun stripEmphasis(text: String): String {
    if (!text.contains("**")) return text
    val out = StringBuilder(text.length)
    var index = 0
    while (index < text.length) {
        if (index + 1 < text.length && text[index] == '*' && text[index + 1] == '*') {
            index += 2
            continue
        }
        out.append(text[index])
        index++
    }
    return out.toString().trim()
}

/**
 * What a source with no credit says. The server fails its own build if a source ever arrives
 * without one, so this should never be drawn - and the test asserts the fallback exists rather
 * than that it never happens, because the day it does happen a person should see an honest "we do
 * not know where this came from", not a verse silently stripped of its attribution.
 */
const val MISSING_CREDIT_AR = "المصدر غير معروف"

/**
 * The line a person reads to know which verse or hadith this is.
 *
 * [AssistantSource.referenceAr] is that line. When the server sends none, the source's own text
 * stands in rather than a blank row, and when there is neither the source draws nothing at all.
 */
fun sourceReferenceAr(source: AssistantSource): String? {
    val reference = source.referenceAr.trim()
    if (reference.isNotEmpty()) return reference
    return source.text.trim().ifEmpty { null }
}

/** A source's credit label, or the honest fallback when it carries none. */
fun creditLabelAr(source: AssistantSource): String {
    val label = source.credit?.label?.trim().orEmpty()
    return label.ifEmpty { MISSING_CREDIT_AR }
}

/**
 * The address a credit opens, or null when there is nothing safe to open. Only http(s) is a link:
 * anything else - a bare string, a javascript: or file: URL - is never handed to the system.
 */
fun sourceLinkOrNull(credit: AssistantCredit?): String? {
    val url = credit?.url?.trim().orEmpty()
    val lower = url.lowercase()
    return url.takeIf { lower.startsWith("https://") || lower.startsWith("http://") }
}

/**
 * The one footer line under an answer, built from the answer's own distinct credits.
 *
 * The answer carries the credits once so the screen does not repeat them under every source: a
 * verse and a hadith in the same answer read "المصادر: مشروع تنزيل، حديث إنك" at the bottom, not
 * the same two labels twice in the list. Null when the server sent no labelled credit at all.
 */
fun creditsFooterAr(credits: List<AssistantCredit>): String? {
    val labels = credits.mapNotNull { it.label.trim().ifEmpty { null } }.distinct()
    return if (labels.isEmpty()) null else "المصادر: " + labels.joinToString("، ")
}

/**
 * The confidence the server sent, in Arabic, or null when it sent something this screen does not
 * know how to label. A missing label is better than a wrong one.
 */
fun confidenceLabelAr(confidence: String?): String? = when (confidence?.trim()?.lowercase()) {
    "high" -> "ثقة عالية"
    "limited" -> "ثقة محدودة"
    "low" -> "ثقة ضعيفة"
    else -> null
}

/**
 * The server's own message, when it is Arabic. The backend writes user-facing copy in Arabic for
 * the assistant states; anything else it sends (an English diagnostic, a bare HTTP status) is not
 * UI text, so the screen falls back to its own copy instead of showing half-translated English.
 */
fun serverArabicOrNull(message: String): String? {
    val text = message.trim()
    if (text.isEmpty()) return null
    return if (text.any { it.isArabicLetter() }) text else null
}

internal fun Char.isArabicLetter(): Boolean =
    this in '\u0600'..'\u06FF' ||
        this in '\u0750'..'\u077F' ||
        this in '\u08A0'..'\u08FF' ||
        this in '\uFB50'..'\uFDFF' ||
        this in '\uFE70'..'\uFEFF'
