package com.ramadanplus.data.api

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult

/**
 * One call, in the server's own field names (§6f). Nothing here is computed on the phone: [state]
 * stays whatever the server said, and [durationSeconds] is the server's count.
 */
data class CallRecord(
    val id: String,
    val conversationId: String,
    val kind: String,
    val state: String,
    val direction: String,
    val peerUserId: String?,
    val peerName: String,
    val startedAt: String?,
    val answeredAt: String?,
    val endedAt: String?,
    val endedBy: String?,
    val endReason: String?,
    val durationSeconds: Long,
    val ringSeconds: Long,
)

/** What `POST /calls/{id}/relay` actually did, not what the client hoped it did. */
data class RelayRecord(
    val relayUsed: Boolean,
    val waitedMs: Long,
    val recordedAt: String?,
    val relayPath: String?,
    val note: String?,
)

/** `GET /calls` answers `{items, next_cursor}`. */
data class CallPageRecord(val items: List<CallRecord>, val nextCursor: String?)

/**
 * The call routes of §6f: start, answer, signal, decline, end, relay, one call, the history.
 *
 * The socket is not here. `GET /v1/ws?token=…` and `/relay/ws?token=…` have no client in this app
 * yet, so every route below is the HTTP half of a call, and a call that has to ring on the far side
 * needs the socket or a push - neither of which this interface pretends to have.
 *
 * Every method defaults to `not_configured`, so a wiring that forgets to pass a real implementation
 * fails out loud on the first tap instead of showing an empty call list that looks like "no calls".
 */
interface CallsApi {

    suspend fun start(conversationId: String, kind: String): DataResult<CallRecord> =
        notConfigured("POST /calls")

    suspend fun answer(callId: String): DataResult<CallRecord> =
        notConfigured("POST /calls/{id}/answer")

    suspend fun signal(callId: String, type: String, payload: String): DataResult<Unit> =
        notConfigured("POST /calls/{id}/signal")

    suspend fun decline(callId: String): DataResult<CallRecord> =
        notConfigured("POST /calls/{id}/decline")

    suspend fun end(callId: String): DataResult<CallRecord> =
        notConfigured("POST /calls/{id}/end")

    suspend fun relay(callId: String, reason: String, waitedMs: Long): DataResult<RelayRecord> =
        notConfigured("POST /calls/{id}/relay")

    suspend fun call(callId: String): DataResult<CallRecord> =
        notConfigured("GET /calls/{id}")

    suspend fun history(limit: Int = 50, cursor: String? = null): DataResult<CallPageRecord> =
        notConfigured("GET /calls")

    private fun notConfigured(operation: String) =
        DataResult.Failure(DataError.NotConfigured(operation))
}

/** The calls client of a build that has none. Every route refuses by name. */
object NoCallsApi : CallsApi
