package com.ramadanplus.ui.calls

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.calls.CallLinkState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Which way a call went. §٢٥ C3 draws the three differently: missed in the warning colour. */
enum class CallDirection { Outgoing, Incoming, Missed }

/**
 * One call, in the exact shape the server sends it (API_SPECIFICATION.md §6f).
 *
 * Every field here is the server's. Nothing on this object is computed on the phone: [state] stays
 * `ringing` until the server says `missed`, [durationSeconds] is the server's own count, and
 * [answeredAt] is when the far side actually picked up - which is the only moment a timer may start.
 */
data class CallInfo(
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
) {
    val isRinging: Boolean get() = state == "ringing"
    val isAnswered: Boolean get() = state == "answered"
    val isOver: Boolean get() = state == "ended" || state == "declined" || state == "missed"
    val isVideo: Boolean get() = kind == "video"

    /** The row's word: a missed call is a missed call, whoever pressed what. */
    val directionWord: CallDirection
        get() = when {
            state == "missed" -> CallDirection.Missed
            direction == "incoming" -> CallDirection.Incoming
            else -> CallDirection.Outgoing
        }
}

/** `GET /calls` answers `{items, next_cursor}`. */
data class CallPage(val items: List<CallInfo>, val nextCursor: String?)

/** `POST /calls/{id}/relay` answers what the relay did, not what the client hoped. */
data class RelayReceipt(
    val relayUsed: Boolean,
    val waitedMs: Long,
    val recordedAt: String?,
    val relayPath: String?,
    val note: String?,
)

/**
 * The socket's events, mapped into the app.
 *
 * `GET /v1/ws?token=…` carries `call.ringing`, `call.answered`, `call.signal`, `call.declined`,
 * `call.ended`, `call.missed` and `call.relay`. There is no polling: a screen that polls is a screen
 * that misses a ring. The adapter that owns the socket pushes these into [CallsGateway.events].
 */
sealed class CallEvent {
    data class Ringing(val call: CallInfo) : CallEvent()
    data class Answered(val call: CallInfo) : CallEvent()
    data class Declined(val call: CallInfo) : CallEvent()
    data class Ended(val call: CallInfo) : CallEvent()
    data class Missed(val call: CallInfo) : CallEvent()
    data class Signalled(
        val callId: String,
        val conversationId: String,
        val from: String,
        val type: String,
        val payload: String,
    ) : CallEvent()
    data class Relayed(val callId: String, val receipt: RelayReceipt) : CallEvent()
}

/**
 * The call routes of API_SPECIFICATION.md §6f, and nothing else.
 *
 * It lives in `ui/calls` rather than `data/api` because that directory is not mine to edit and no
 * calls client exists there yet. One adapter class turns this into the real routes:
 *
 * | this | route |
 * | --- | --- |
 * | [start] | `POST /v1/calls {"conversation_id","kind"}` → 201 Call |
 * | [answer] | `POST /v1/calls/{id}/answer` |
 * | [signal] | `POST /v1/calls/{id}/signal {"type","payload"}` → 204 |
 * | [decline] | `POST /v1/calls/{id}/decline` |
 * | [end] | `POST /v1/calls/{id}/end` |
 * | [relay] | `POST /v1/calls/{id}/relay {"reason","waited_ms"}` |
 * | [call] | `GET /v1/calls/{id}` |
 * | [history] | `GET /v1/calls?limit=50` |
 * | [events] | `GET /v1/ws?token=…` |
 *
 * Two facts that shape the screens: a ring names a **conversation**, never a user, so the new-call
 * screen resolves a person to their direct conversation first; and there is no missed-call route -
 * the server turns a call still ringing at 45s into `missed`, so the client never decides that.
 */
interface CallsGateway {

    /** The socket, already mapped. Empty until an adapter owns a socket. */
    fun events(): Flow<CallEvent> = emptyFlow()

    /**
     * Whether the ringing channel is up, for the screens that must say when it is not.
     *
     * Empty for a gateway with no socket: no flow means "nothing to report", and the screens treat
     * an empty flow as unknown rather than as down, so a build without a socket does not print a
     * warning it cannot act on.
     */
    fun link(): Flow<CallLinkState> = emptyFlow()

    /**
     * Starts the socket again if it had stopped - after a background, a regained network, or a
     * sign-in. A no-op when it is already up.
     */
    fun resume() {}

    suspend fun start(conversationId: String, video: Boolean): DataResult<CallInfo>

    suspend fun answer(callId: String): DataResult<CallInfo>

    suspend fun signal(callId: String, type: String, payload: String): DataResult<Unit>

    suspend fun decline(callId: String): DataResult<CallInfo>

    suspend fun end(callId: String): DataResult<CallInfo>

    suspend fun relay(callId: String, reason: String, waitedMs: Long): DataResult<RelayReceipt>

    suspend fun call(callId: String): DataResult<CallInfo>

    suspend fun history(limit: Int = 50, cursor: String? = null): DataResult<CallPage>
}

/**
 * The gateway of a build with no calls client: every route fails the same way, in one sentence a
 * person can read, and no screen anywhere gets to show a connected call.
 */
internal object NotConnectedCalls : CallsGateway {

    private fun refused(operation: String) = DataResult.Failure(DataError.NotConfigured(operation))

    override suspend fun start(conversationId: String, video: Boolean): DataResult<CallInfo> =
        refused("POST /calls")

    override suspend fun answer(callId: String): DataResult<CallInfo> = refused("POST /calls/{id}/answer")

    override suspend fun signal(callId: String, type: String, payload: String): DataResult<Unit> =
        refused("POST /calls/{id}/signal")

    override suspend fun decline(callId: String): DataResult<CallInfo> = refused("POST /calls/{id}/decline")

    override suspend fun end(callId: String): DataResult<CallInfo> = refused("POST /calls/{id}/end")

    override suspend fun relay(callId: String, reason: String, waitedMs: Long): DataResult<RelayReceipt> =
        refused("POST /calls/{id}/relay")

    override suspend fun call(callId: String): DataResult<CallInfo> = refused("GET /calls/{id}")

    override suspend fun history(limit: Int, cursor: String?): DataResult<CallPage> = refused("GET /calls")
}
