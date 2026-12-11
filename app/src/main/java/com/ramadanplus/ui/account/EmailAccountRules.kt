package com.ramadanplus.ui.account

/**
 * What the email screen checks before it asks the server, and what it says when it refuses.
 *
 * The server is the authority and its refusal is shown to the person, so these are the conservative
 * checks that save a round trip: an address with no @ or no dot after it, a password shorter than
 * the client's own minimum, a display name that is blank.
 *
 * Pure, so the rules are tested without a device.
 */
object EmailAccountRules {

    const val MIN_PASSWORD_LENGTH = 8

    /** The address as the server should receive it: trimmed and lowercased, never as typed. */
    fun normalise(email: String): String = email.trim().lowercase()

    /** What is wrong with the address, or null when it can be sent. */
    fun emailProblem(input: String): String? {
        val email = normalise(input)
        if (email.isEmpty()) return "اكتب بريدك الإلكتروني"
        val at = email.indexOf('@')
        if (at <= 0) return "البريد لازم يحتوي على @"
        val domain = email.substring(at + 1)
        if (domain.isEmpty() || !domain.contains('.')) return "البريد لازم يحتوي على نقطة بعد @"
        if (domain.startsWith('.') || domain.endsWith('.')) return "البريد فيه نقطة في غير مكانها"
        if (email.any { it.isWhitespace() }) return "البريد ما فيهوش مسافات"
        return null
    }

    /** What is wrong with the password, or null when it can be sent. */
    fun passwordProblem(input: String): String? = when {
        input.isEmpty() -> "اكتب كلمة السر"
        input.length < MIN_PASSWORD_LENGTH -> "كلمة السر لازم تكون $MIN_PASSWORD_LENGTH حروف على الأقل"
        else -> null
    }

    /** What is wrong with the name shown to other people, or null when it can be sent. */
    fun displayNameProblem(input: String): String? = when {
        input.isBlank() -> "اكتب الاسم اللي يظهر للناس"
        input.trim().length > 40 -> "الاسم طويل، خليه ٤٠ حرف على الأكثر"
        else -> null
    }
}
