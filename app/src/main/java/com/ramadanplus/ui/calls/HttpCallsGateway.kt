package com.ramadanplus.ui.calls

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.CallRecord
import com.ramadanplus.data.api.CallsApi
import com.ramadanplus.data.api.RelayRecord
import com.ramadanplus.data.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * [CallsGateway] over the real [CallsApi], which runs on the app's one `ApiClient`.
 *
 * The mapping is a straight rename: [CallInfo] and [CallRecord] carry the same fields because both
 * are the server's shape. Nothing is computed here either - no timer, no guessed state, no duration
 * arithmetic - so a screen that shows "missed" is showing what the server decided.
 *
 * [events] is `emptyFlow()` and that is the honest answer for this build: the socket
 * (`GET /v1/ws?token=…`) has no client, so a call can be dialled and answered over HTTP and a ring
 * cannot arrive while the app is open. The one place to change that is this function, and the
 * [CallEvent] types it would emit already exist.
 */
class HttpCallsGateway(private val api: CallsApi) : CallsGateway {

    override fun events(): Flow<CallEvent> = emptyFlow()

    override suspend fun start(conversationId: String, video: Boolean): DataResult<CallInfo> =
        api.start(conversationId, if (video) KIND_VIDEO else KIND_AUDIO).map { it.toInfo() }

    override suspend fun answer(callId: String): DataResult<CallInfo> = api.answer(callId).map { it.toInfo() }

    override suspend fun signal(callId: String, type: String, payload: String): DataResult<Unit> =
        api.signal(callId, type, payload)

    override suspend fun decline(callId: String): DataResult<CallInfo> = api.decline(callId).map { it.toInfo() }

    override suspend fun end(callId: String): DataResult<CallInfo> = api.end(callId).map { it.toInfo() }

    override suspend fun relay(callId: String, reason: String, waitedMs: Long): DataResult<RelayReceipt> =
        api.relay(callId, reason, waitedMs).map { it.toReceipt() }

    override suspend fun call(callId: String): DataResult<CallInfo> = api.call(callId).map { it.toInfo() }

    override suspend fun history(limit: Int, cursor: String?): DataResult<CallPage> =
        api.history(limit, cursor).map { page -> CallPage(page.items.map { it.toInfo() }, page.nextCursor) }

    private companion object {
        const val KIND_AUDIO = "audio"
        const val KIND_VIDEO = "video"
    }
}

private fun CallRecord.toInfo() = CallInfo(
    id = id,
    conversationId = conversationId,
    kind = kind,
    state = state,
    direction = direction,
    peerUserId = peerUserId,
    peerName = peerName,
    startedAt = startedAt,
    answeredAt = answeredAt,
    endedAt = endedAt,
    endedBy = endedBy,
    endReason = endReason,
    durationSeconds = durationSeconds,
    ringSeconds = ringSeconds,
)

private fun RelayRecord.toReceipt() = RelayReceipt(
    relayUsed = relayUsed,
    waitedMs = waitedMs,
    recordedAt = recordedAt,
    relayPath = relayPath,
    note = note,
)
