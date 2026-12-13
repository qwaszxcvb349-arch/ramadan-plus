package com.ramadanplus.ui.onboarding

/**
 * The six-box code field: what it holds, what it refuses, and when the resend becomes possible.
 *
 * Kept as plain state with plain functions so the rules can be tested without a device: the screen
 * draws this and nothing else decides when a code is complete.
 */
data class OtpState(
    val digits: String = "",
    val secondsLeft: Int = RESEND_AFTER_SECONDS,
    val sending: Boolean = false,
    val verifying: Boolean = false,
    val error: OtpError? = null,
) {
    val isComplete: Boolean get() = digits.length == CODE_LENGTH
    val canConfirm: Boolean get() = isComplete && !verifying && !sending
    val canResend: Boolean get() = secondsLeft <= 0 && !sending

    /** The sentence under the boxes, or null when there is nothing wrong to say. */
    val errorText: String?
        get() = when (error) {
            OtpError.WrongCode -> OnboardingCopy.OTP_WRONG
            OtpError.Expired -> OnboardingCopy.OTP_EXPIRED
            OtpError.NotConfigured -> OnboardingCopy.OTP_NOT_CONFIGURED
            null -> null
        }

    companion object {
        const val CODE_LENGTH = 6

        /** The server's own resend window; the countdown is the client's copy of it. */
        const val RESEND_AFTER_SECONDS = 60
    }
}

/** Why the code was refused. Three causes, three sentences, no fourth. */
enum class OtpError { WrongCode, Expired, NotConfigured }

/**
 * What typing a digit does.
 *
 * Digits only, no more than six, and typing clears a refusal: a person who starts correcting the
 * code should not have to dismiss the old message to see the boxes they are editing.
 */
fun OtpState.withTyped(digit: Char): OtpState {
    if (!digit.isDigit()) return this
    if (digits.length >= OtpState.CODE_LENGTH) return this
    return copy(digits = digits + digit, error = null)
}

/** What the delete key does: one digit off the end, and the refusal stays until the next keystroke. */
fun OtpState.withBackspace(): OtpState =
    if (digits.isEmpty()) this else copy(digits = digits.dropLast(1))

/** One second of the countdown. It never goes below zero. */
fun OtpState.ticked(): OtpState =
    if (secondsLeft <= 0) this else copy(secondsLeft = secondsLeft - 1)

/** A resend: the countdown restarts and any refusal is cleared, because a new code is a new try. */
fun OtpState.resent(): OtpState =
    copy(digits = "", secondsLeft = OtpState.RESEND_AFTER_SECONDS, sending = true, error = null)

/** The server answered that a new code is on its way. */
fun OtpState.sent(): OtpState = copy(sending = false)

/**
 * The server refused the code.
 *
 * The mapping is by the contract's own error code and nothing else: guessing "wrong code" from a
 * timeout would tell a person their code is wrong when their network is.
 */
fun OtpState.refused(code: String?): OtpState = copy(
    verifying = false,
    sending = false,
    error = when (code) {
        "validation_failed", "invalid_code", "wrong_code" -> OtpError.WrongCode
        "expired", "code_expired", "gone" -> OtpError.Expired
        "not_configured", "assistant_unavailable", "service_unavailable" -> OtpError.NotConfigured
        else -> OtpError.WrongCode
    },
)

/**
 * The username rules, as the design package states them: 3 to 20 characters, lowercase English
 * letters, digits and the underscore.
 *
 * The rules are applied before a request is made, so the availability check is only ever asked about
 * a name that could be accepted. That matters because the check is a network call and a person
 * typing a capital letter should learn about it without waiting for one.
 */
object UsernameRules {

    const val MIN = 3
    const val MAX = 20

    private val allowed = Regex("^[a-z0-9_]+$")

    /** Why this name cannot be used as typed, or null when it could be. */
    fun problem(candidate: String): String? {
        val name = candidate.trim()
        if (name.length < MIN) return "من ٣ حروف على الأقل."
        if (name.length > MAX) return "الاسم أطول من ٢٠ حرف."
        if (!allowed.matches(name)) return OnboardingCopy.USERNAME_RULES
        return null
    }

    fun isWellFormed(candidate: String): Boolean = problem(candidate) == null

    /** The name as it would be sent: trimmed and lowercased, so "Ahmed_95" and "ahmed_95" are one. */
    fun normalise(candidate: String): String = candidate.trim().lowercase()
}

/** Where the username field stands, which is what its one line under the field says. */
enum class UsernameStatus { Empty, Invalid, Checking, Available, Taken }

fun usernameStatus(value: String, checking: Boolean, available: Boolean?): UsernameStatus = when {
    value.isBlank() -> UsernameStatus.Empty
    !UsernameRules.isWellFormed(value) -> UsernameStatus.Invalid
    checking -> UsernameStatus.Checking
    available == true -> UsernameStatus.Available
    available == false -> UsernameStatus.Taken
    else -> UsernameStatus.Empty
}
