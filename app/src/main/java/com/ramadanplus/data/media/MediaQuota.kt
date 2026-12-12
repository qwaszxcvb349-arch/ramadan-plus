package com.ramadanplus.data.media

import com.ramadanplus.data.DataError

/**
 * What to say when the account's storage is full.
 *
 * The service answers 413 and, when it writes a sentence at all, writes it in Arabic with the number
 * that was hit. That sentence is worth more than anything this app could compose, so it is used when
 * it is there; when it is not - a bare 413 through a proxy - the limits are stated instead of a
 * generic "something went wrong", because "delete a picture" is an action and "try again" is not.
 */
object MediaQuota {

    const val MAX_FILES: Int = 200
    const val MAX_ACCOUNT_BYTES: Long = 20L * 1024 * 1024

    fun arabicFor(error: DataError): String? {
        val server = error as? DataError.Server ?: return null
        if (server.statusCode != 413) return null
        val spoken = server.reason.trim().takeIf { it.isNotBlank() && it.hasArabic() }
        if (spoken != null) return spoken
        return "مساحة الصور عندك اكتملت: الحد $MAX_FILES ملف و${MAX_ACCOUNT_BYTES / (1024 * 1024)} " +
            "ميجابايت للحساب. امسح صورة قديمة وجرّب تاني."
    }

    private fun String.hasArabic(): Boolean = any { it in '\u0600'..'\u06FF' }
}
