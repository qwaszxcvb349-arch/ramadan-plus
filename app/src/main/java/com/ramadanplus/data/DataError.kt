package com.ramadanplus.data

/**
 * Why a call failed, in the terms the backend contract uses.
 *
 * [code] is the wire code from the contract's error table (`validation_failed`, `unauthorized`,
 * `rate_limited`, ...) or a local code for a failure that never reached the server (`transport`,
 * `malformed`, `not_configured`). [message] is a diagnostic for logs and reports and is English
 * on purpose: screens pick their own Arabic copy from [code], so a server message never becomes
 * UI text and a log line never becomes half-translated copy.
 *
 * Nothing here carries a token, a password or a message body.
 */
sealed class DataError(val code: String, val message: String) {

    /** 400: the body or query failed validation; [fields] maps a field name to the reason. */
    data class Validation(val reason: String, val fields: Map<String, String> = emptyMap()) :
        DataError("validation_failed", reason)

    /** 401: no session, or the server rejected it. */
    data class Unauthorized(val reason: String) : DataError("unauthorized", reason)

    /** 401 `token_expired`: the access token is stale; the client refreshes and retries once. */
    data class TokenExpired(val reason: String) : DataError("token_expired", reason)

    /** 403: authenticated but not allowed (not a friend, not a member, blocked). */
    data class Forbidden(val reason: String) : DataError("forbidden", reason)

    /**
     * 404. The contract makes "does not exist" and "you may not see it" deliberately
     * indistinguishable, so the UI must not guess which one it was.
     */
    data class NotFound(val reason: String) : DataError("not_found", reason)

    /** 409: username taken, request already pending, already a member. */
    data class Conflict(val reason: String) : DataError("conflict", reason)

    /** 429: wait [retryAfterSeconds] before trying the same bucket again. */
    data class RateLimited(val retryAfterSeconds: Int, val reason: String) :
        DataError("rate_limited", reason)

    /** 503 `assistant_unavailable`: the model provider failed; safe to retry once. */
    data class AssistantUnavailable(val reason: String) : DataError("assistant_unavailable", reason)

    /** Any other HTTP error, including 413, 415 and 500. */
    data class Server(val statusCode: Int, val serverCode: String, val reason: String) :
        DataError(serverCode, reason)

    /** The request never got an answer: no network, DNS failure, timeout, TLS failure. */
    data class Transport(val reason: String, val cause: String? = null) :
        DataError("transport", reason)

    /** The server answered with something this client cannot read. */
    data class Malformed(val reason: String) : DataError("malformed", reason)

    /**
     * No base URL yet, so the call was not attempted. This is the honest state until the
     * deployed host is announced; it never pretends to be an empty result.
     */
    data class NotConfigured(val operation: String) :
        DataError("not_configured", "no backend base URL is configured; $operation was not attempted")
}
