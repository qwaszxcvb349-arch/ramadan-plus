package com.ramadanplus.ui.calls

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.CallRecord
import com.ramadanplus.data.api.CallsApi
import com.ramadanplus.data.api.RelayRecord
import com.ramadanplus.data.calls.CallLinkState
import com.ramadanplus.data.calls.CallRealtime
import com.ramadanplus.data.calls.CallSocketEvent
import com.ramadanplus.data.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.mapNotNull

/**
 * [CallsGateway] over the real [CallsApi], which runs on the app's one `ApiClient`.
 *
 * The mapping is a straight rename: [CallInfo] and [CallRecord] carry the same fields because both
 * are the server's shape. Nothing is computed here either - no timer, no guessed state, no duration
 * arithmetic - so a screen that shows "missed" is showing what the server decided.
 *
 * [events] is the calls socket when one is running, and `emptyFlow()` when it is not. That is the
 * honest split this build has: the HTTP half of a call works without a socket (you can dial, answer,
 * hang up and read the log), and a call can only *arrive* while the socket is up. With no socket the
 * screens still work and a ring cannot arrive, and the patch notes say so rather than a screen
 * pretending to listen.
 */
class HttpCallsGateway(
    private val api: CallsApi,
    private val realtime: CallRealtime? = null,
) : CallsGateway {

    override fun events(): Flow<CallEvent> {
        val source = realtime ?: return emptyFlow()
        return source.events.mapNotNull { event -> event.toCallEvent() }
    }

    override fun link(): Flow<CallLinkState> = realtime?.link ?: emptyFlow()

    override fun resume() {
        realtime?.ensureRunning()
    }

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

/** The socket's event as the screens' event. Unknown events are dropped on purpose: no screen draws them. */
internal fun CallSocketEvent.toCallEvent(): CallEvent? = when (this) {
    is CallSocketEvent.Ringing -> CallEvent.Ringing(call.toInfo())
    is CallSocketEvent.Answered -> CallEvent.Answered(call.toInfo())
    is CallSocketEvent.Declined -> CallEvent.Declined(call.toInfo())
    is CallSocketEvent.Ended -> CallEvent.Ended(call.toInfo())
    is CallSocketEvent.Missed -> CallEvent.Missed(call.toInfo())
    is CallSocketEvent.Signalled -> CallEvent.Signalled(
        callId = callId,
        conversationId = conversationId.orEmpty(),
        from = from.orEmpty(),
        type = type,
        payload = payload,
    )
    is CallSocketEvent.Relayed -> CallEvent.Relayed(callId, receipt.toReceipt())
    is CallSocketEvent.Unknown -> null
}

internal fun CallRecord.toInfo() = CallInfo(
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

internal fun RelayRecord.toReceipt() = RelayReceipt(
    relayUsed = relayUsed,
    waitedMs = waitedMs,
    recordedAt = recordedAt,
    relayPath = relayPath,
    note = note,
)
