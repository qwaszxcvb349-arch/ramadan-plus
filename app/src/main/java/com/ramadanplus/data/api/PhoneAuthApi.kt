package com.ramadanplus.data.api

import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.string
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.AuthSession

/**
 * The phone-number account routes, as the onboarding package names them.
 *
 * The package's frame table gives the route each screen needs, and these are those routes and no
 * others:
 *
 * | screen | route |
 * | --- | --- |
 * | phone entry | `POST /v1/auth/phone/start` |
 * | the six-box code | `POST /v1/auth/phone/verify` |
 * | resend | `POST /v1/auth/phone/resend` |
 * | change number | `POST /v1/auth/phone/change/start`, `POST /v1/auth/phone/change/verify` |
 * | recovery | `POST /v1/auth/recovery/start`, `POST /v1/auth/recovery/verify` |
 * | photo | `POST /v1/me/avatar` |
 * | contacts permission | `POST /v1/contacts/match` |
 *
 * The code is sent by the service, and until the service is configured to send it the start route
 * answers 503. That is not a failure to hide: the screens say "not configured yet" and keep the
 * email door open, because a person who cannot get a code still needs a way in.
 *
 * Every method defaults to `not_configured`, so a wiring that forgets to pass the real client fails
 * out loud instead of pretending a code was sent.
 */
interface PhoneAuthApi {

    /**
     * Asks the service to send a code to [e164]. Answers how long until another may be asked for.
     *
     * 503 (`not_configured`) means the service cannot send codes yet - the WhatsApp sender is not
     * configured - and the screen shows exactly that rather than a spinner that never ends.
     */
    /**
     * Asks for a code for [e164], with [email] as the address the code is sent to.
     *
     * His design, at 09:18: the number is the account and the code arrives by email, so the email is
     * part of this call rather than a second signup. Null keeps the old shape for a build that has
     * not been given one.
     */
    suspend fun start(e164: String, deviceId: String, email: String? = null): DataResult<OtpSent> =
        DataResult.Failure(DataError.NotConfigured("POST /auth/phone/start"))

    /** Checks [code] for [e164]. A success is a session, saved by the client that made the call. */
    suspend fun verify(e164: String, code: String, deviceId: String): DataResult<AuthSession> =
        DataResult.Failure(DataError.NotConfigured("POST /auth/phone/verify"))

    /** Another code on the same number, inside the server's own window. */
    suspend fun resend(e164: String, deviceId: String): DataResult<OtpSent> =
        DataResult.Failure(DataError.NotConfigured("POST /auth/phone/resend"))

    /** The change-number flow: a code to the new number, while signed in. */
    suspend fun startChange(e164: String): DataResult<OtpSent> =
        DataResult.Failure(DataError.NotConfigured("POST /auth/phone/change/start"))

    suspend fun verifyChange(e164: String, code: String): DataResult<Unit> =
        DataResult.Failure(DataError.NotConfigured("POST /auth/phone/change/verify"))

    /** Recovery: the service sends a code to the number on the account. */
    suspend fun startRecovery(e164: String, deviceId: String): DataResult<OtpSent> =
        DataResult.Failure(DataError.NotConfigured("POST /auth/recovery/start"))

    suspend fun verifyRecovery(e164: String, code: String, deviceId: String): DataResult<AuthSession> =
        DataResult.Failure(DataError.NotConfigured("POST /auth/recovery/verify"))

    /** The profile photo. [mediaId] is an upload's id, not bytes. */
    suspend fun setAvatar(mediaId: String): DataResult<Unit> =
        DataResult.Failure(DataError.NotConfigured("POST /me/avatar"))

    /**
     * Which of these numbers are on the service: `POST /contacts/match`, one call for the whole
     * address book.
     *
     * Plain E.164 numbers, not hashes (main, 14 December: an E.164 hash is reversible by
     * enumeration and the phone holds the plain number anyway). Bounds: 300 numbers per call, six
     * calls a minute, and more than 300 or an empty list is a 400 for the whole call - so the caller
     * normalises and de-duplicates first and sends one call, never a loop.
     *
     * A number nobody owns is simply absent from [ContactMatch.matches], and so is a blocked pair and
     * a suspended account: absence is the only answer, never an error and never null. A malformed
     * entry comes back in [ContactMatch.rejected] by its index in the submitted array and the rest of
     * the call still answers.
     */
    suspend fun matchContacts(phones: List<String>): DataResult<ContactMatch> =
        DataResult.Failure(DataError.NotConfigured("POST /contacts/match"))
}

/** `POST /auth/phone/start` answers when the next code may be asked for, and nothing else. */
data class OtpSent(
    val resendAfterSeconds: Int,
    /**
     * The code itself, when the service has no WhatsApp number to send it from and returns it
     * instead. His instruction: a real account now, and the code shown on screen labelled as a test
     * code until a delivery transport exists. Null means the service sent it and nothing is shown.
     */
    val testCode: String? = null,
)

/** The phone client of a build that has none. */
object NoPhoneAuthApi : PhoneAuthApi

/**
 * `POST /contacts/match` as it answers, pinned to the live shape (backend commit c7cf3b7).
 *
 * `matches` follows the order of the request and echoes each number exactly, so a caller maps back
 * by phone rather than by position. `checked` counts distinct valid numbers; `rejected` names the
 * entries that were not E.164 by their index in the submitted array.
 */
data class ContactMatch(
    val checked: Int,
    val matches: List<MatchedContact>,
    val rejected: List<RejectedNumber>,
) {
    companion object {
        fun read(json: com.ramadanplus.data.json.JsonValue): ContactMatch {
            val items = json.array("matches").mapNotNull { item ->
                val phone = item.string("phone") ?: return@mapNotNull null
                val userId = item.string("user_id") ?: return@mapNotNull null
                MatchedContact(
                    phone = phone,
                    userId = userId,
                    displayName = item.string("display_name"),
                    isSelf = item.boolean("is_self"),
                    isFriend = item.boolean("is_friend"),
                )
            }
            val rejected = json.array("rejected").map { item ->
                RejectedNumber(
                    index = item.int("index"),
                    reason = item.string("reason") ?: "",
                )
            }
            return ContactMatch(
                checked = json.int("checked", items.size),
                matches = items,
                rejected = rejected,
            )
        }
    }
}

/** One number that is on the service, with the id the conversation route needs. */
data class MatchedContact(
    val phone: String,
    val userId: String,
    val displayName: String?,
    val isSelf: Boolean,
    val isFriend: Boolean,
)

/** One entry the service would not check, by its index in the submitted array. */
data class RejectedNumber(val index: Int, val reason: String)
