package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.OtpSent
import com.ramadanplus.data.api.ContactMatch
import com.ramadanplus.data.api.PhoneAuthApi
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.jsonArray
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.string
import com.ramadanplus.data.model.ACCOUNT_KIND_EMAIL
import com.ramadanplus.data.model.ACCOUNT_KIND_GUEST
import com.ramadanplus.data.model.ACCOUNT_KIND_PHONE
import com.ramadanplus.data.model.AuthSession
import com.ramadanplus.data.net.ApiClient
import com.ramadanplus.data.net.TokenStore

/**
 * The phone routes over the app's one [ApiClient].
 *
 * Two things this class owns that the screens do not: a successful verify saves the session, so no
 * screen ever writes a token; and the number is validated as E.164 before it leaves the phone, so a
 * typo cannot become a request for a code to a number nobody owns.
 *
 * The answer shapes are read leniently, because the package names the routes but not their bodies:
 * a start answers either `{resend_after_seconds}` or `{retry_after_seconds}`, and a verify answers
 * the same session shape as every other sign-in (`AuthSession.read`), which is what the rest of the
 * app already knows how to read.
 */
class HttpPhoneAuthApi(
    private val client: ApiClient,
    private val tokens: TokenStore,
) : PhoneAuthApi {

    override suspend fun start(e164: String, deviceId: String, email: String?): DataResult<OtpSent> {
        badPhone(e164)?.let { return DataResult.Failure(it) }
        if (email != null && !looksLikeEmail(email)) {
            return DataResult.Failure(DataError.Validation("that is not an email address"))
        }
        // The email travels with the number: one account, and the code goes to the address. It is
        // left out entirely when there is none, rather than sent as null.
        val fields = mutableListOf<Pair<String, JsonValue?>>(
            "phone" to jsonString(e164),
            "device_id" to jsonString(deviceId),
        )
        if (email != null) fields.add("email" to jsonString(email))
        return client.post(
            "/auth/phone/start",
            jsonObject(*fields.toTypedArray()),
            auth = false,
        ) { json -> readSent(json) }
    }

    /** One @, something either side of it, and a dot after the @. Not a validator, a guard. */
    private fun looksLikeEmail(value: String): Boolean {
        val at = value.indexOf('@')
        if (at <= 0 || at == value.length - 1) return false
        val domain = value.substring(at + 1)
        return domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.') && !value.contains(' ')
    }

    override suspend fun verify(
        e164: String,
        code: String,
        deviceId: String,
    ): DataResult<AuthSession> {
        badPhone(e164)?.let { return DataResult.Failure(it) }
        badCode(code)?.let { return DataResult.Failure(it) }
        return session(
            "/auth/phone/verify",
            jsonObject(
                "phone" to jsonString(e164),
                "code" to jsonString(code),
                "device_id" to jsonString(deviceId),
            ),
        )
    }

    override suspend fun resend(e164: String, deviceId: String): DataResult<OtpSent> {
        badPhone(e164)?.let { return DataResult.Failure(it) }
        return client.post(
            "/auth/phone/resend",
            jsonObject("phone" to jsonString(e164), "device_id" to jsonString(deviceId)),
            auth = false,
        ) { json -> readSent(json) }
    }

    override suspend fun startChange(e164: String): DataResult<OtpSent> {
        badPhone(e164)?.let { return DataResult.Failure(it) }
        return client.post("/auth/phone/change/start", jsonObject("phone" to jsonString(e164))) { json ->
            readSent(json)
        }
    }

    override suspend fun verifyChange(e164: String, code: String): DataResult<Unit> {
        badPhone(e164)?.let { return DataResult.Failure(it) }
        badCode(code)?.let { return DataResult.Failure(it) }
        return client.post(
            "/auth/phone/change/verify",
            jsonObject("phone" to jsonString(e164), "code" to jsonString(code)),
        ) { Unit }
    }

    override suspend fun startRecovery(e164: String, deviceId: String): DataResult<OtpSent> {
        badPhone(e164)?.let { return DataResult.Failure(it) }
        return client.post(
            "/auth/recovery/start",
            jsonObject("phone" to jsonString(e164), "device_id" to jsonString(deviceId)),
            auth = false,
        ) { json -> readSent(json) }
    }

    override suspend fun verifyRecovery(
        e164: String,
        code: String,
        deviceId: String,
    ): DataResult<AuthSession> {
        badPhone(e164)?.let { return DataResult.Failure(it) }
        badCode(code)?.let { return DataResult.Failure(it) }
        return session(
            "/auth/recovery/verify",
            jsonObject(
                "phone" to jsonString(e164),
                "code" to jsonString(code),
                "device_id" to jsonString(deviceId),
            ),
        )
    }

    override suspend fun setAvatar(mediaId: String): DataResult<Unit> {
        val id = mediaId.trim()
        if (id.isEmpty()) return DataResult.Failure(DataError.Validation("a media id is required"))
        return client.post("/me/avatar", jsonObject("media_id" to jsonString(id))) { Unit }
    }

    override suspend fun matchContacts(phones: List<String>): DataResult<ContactMatch> {
        // One call for the whole address book: the route takes up to 300 numbers and six calls a
        // minute, and a loop would either hammer the limit or show a partial answer as the truth.
        val clean = phones.map { it.trim() }.filter { E164.matches(it) }.distinct()
        if (clean.isEmpty()) {
            return DataResult.Failure(DataError.Validation("a contact match needs at least one number"))
        }
        if (clean.size > 300) {
            return DataResult.Failure(DataError.Validation("the address book is over 300 numbers"))
        }
        return client.post(
            "/contacts/match",
            jsonObject("phones" to jsonArray(clean.map { jsonString(it) })),
        ) { json -> ContactMatch.read(json) }
    }

    /** The service's own rule: a plus, a non-zero leading digit, and 8 to 15 digits in all. */
    private object E164 {
        private val rule = Regex("^\\+[1-9]\\d{7,14}$")
        fun matches(value: String): Boolean = rule.matches(value)
    }

    private suspend fun session(path: String, body: JsonValue): DataResult<AuthSession> =
        when (val result = client.post(path, body, auth = false, deviceHeader = true) { json ->
            AuthSession.read(json)
        }) {
            is DataResult.Success -> {
                tokens.save(result.value.tokens.copy(accountKind = ACCOUNT_KIND_PHONE))
                result
            }
            is DataResult.Failure -> result
        }

    private fun readSent(json: JsonValue): OtpSent = OtpSent(
        resendAfterSeconds = json.int("resend_after_seconds", json.int("retry_after_seconds", 60)),
        // Only what the service actually returned: "code" or "test_code", nothing invented here.
        testCode = json.string("code") ?: json.string("test_code"),
    )

    /** E.164 and nothing else: a plus, a country code and digits. */
    private fun badPhone(e164: String): DataError? = when {
        e164.isBlank() -> DataError.Validation("a phone number is required")
        !e164.startsWith("+") -> DataError.Validation("a phone number must be in E.164 form")
        e164.length < 8 || e164.length > 16 -> DataError.Validation("that is not a phone number")
        e164.drop(1).any { !it.isDigit() } -> DataError.Validation("a phone number is digits only")
        else -> null
    }

    private fun badCode(code: String): DataError? = when {
        code.length != CODE_LENGTH -> DataError.Validation("a code is $CODE_LENGTH digits")
        code.any { !it.isDigit() } -> DataError.Validation("a code is digits only")
        else -> null
    }

    private companion object {
        const val CODE_LENGTH = 6
    }
}
