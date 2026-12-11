package com.ramadanplus.ui.assistant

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
        .map { paragraph -> stripEmphasis(paragraph.trim()) }
        .filter { it.isNotEmpty() }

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
