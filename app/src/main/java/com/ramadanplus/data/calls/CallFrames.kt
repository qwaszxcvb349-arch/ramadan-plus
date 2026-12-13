package com.ramadanplus.data.calls

import com.ramadanplus.data.api.CallRecord
import com.ramadanplus.data.api.RelayRecord
import com.ramadanplus.data.json.Json
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.long
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.string
import com.ramadanplus.data.json.toJsonString

/**
 * One frame from `GET /v1/ws?token=…`, read into a type.
 *
 * The service sends six call events (API_SPECIFICATION §6f): `call.ringing`, `call.answered`,
 * `call.signal`, `call.declined`, `call.ended`, `call.missed`, plus `call.relay`. Every one of them
 * carries the full Call object except `call.signal` and `call.relay`, which carry a call id and
 * their own payload.
 *
 * Two tolerances, both because a socket frame is the least debuggable thing in the app: the call
 * object is accepted under `call`, under `data`, or at the top level, and an event whose name is not
 * one of the seven comes back as [Unknown] rather than being dropped silently - a client that
 * ignores what it cannot read cannot notice the day the server adds an event it needs.
 */
sealed class CallSocketEvent {
    data class Ringing(val call: CallRecord) : CallSocketEvent()
    data class Answered(val call: CallRecord) : CallSocketEvent()
    data class Declined(val call: CallRecord) : CallSocketEvent()
    data class Ended(val call: CallRecord) : CallSocketEvent()
    data class Missed(val call: CallRecord) : CallSocketEvent()

    /** SDP or ICE, on its way to the peer. [payload] is the object as the JSON text it arrived as. */
    data class Signalled(
        val callId: String,
        val conversationId: String?,
        val from: String?,
        val type: String,
        val payload: String,
    ) : CallSocketEvent()

    /** What the relay did, not what was hoped. */
    data class Relayed(val callId: String, val receipt: RelayRecord) : CallSocketEvent()

    /** An event this build does not know. Kept so a new server event is visible in a log. */
    data class Unknown(val event: String) : CallSocketEvent()
}

/** Reading the frames, and the Call object inside them, with the shapes the contract names. */
object CallFrames {

    /** Null when the frame is not JSON, has no event name, or carries a call it cannot read. */
    fun parse(text: String): CallSocketEvent? {
        val json = Json.parseOrNull(text) ?: return null
        val name = json.string("event") ?: json.string("type") ?: return null
        return when (name) {
            "call.ringing" -> callOf(json)?.let { CallSocketEvent.Ringing(it) }
            "call.answered" -> callOf(json)?.let { CallSocketEvent.Answered(it) }
            "call.declined" -> callOf(json)?.let { CallSocketEvent.Declined(it) }
            "call.ended" -> callOf(json)?.let { CallSocketEvent.Ended(it) }
            "call.missed" -> callOf(json)?.let { CallSocketEvent.Missed(it) }
            "call.signal" -> readSignal(json)
            "call.relay" -> readRelay(json)
            else -> CallSocketEvent.Unknown(name)
        }
    }

    /** The Call object of a frame, wherever this server put it. */
    fun callOf(json: JsonValue): CallRecord? =
        readCall(json.objectOrNull("call") ?: json.objectOrNull("data") ?: json)

    /**
     * The Call object, read leniently and never invented.
     *
     * `id` is the only field a call cannot do without: a frame with no id is not a call, so it comes
     * back null and the loop logs it rather than drawing a row that leads nowhere. `peer` is nested
     * as `{user_id, display_name}` in the contract, and a flat `peer_user_id`/`peer_name` is accepted
     * too because that is one line apart in a handler and the client should not have to know which.
     */
    fun readCall(json: JsonValue): CallRecord? {
        val id = json.string("id") ?: return null
        val peer = json.objectOrNull("peer")
        return CallRecord(
            id = id,
            conversationId = json.string("conversation_id") ?: "",
            kind = json.string("kind") ?: "audio",
            state = json.string("state") ?: "ringing",
            direction = json.string("direction") ?: "",
            peerUserId = peer?.string("user_id") ?: json.string("peer_user_id"),
            peerName = peer?.string("display_name") ?: json.string("peer_name") ?: "",
            startedAt = json.string("started_at"),
            answeredAt = json.string("answered_at"),
            endedAt = json.string("ended_at"),
            endedBy = json.string("ended_by"),
            endReason = json.string("end_reason"),
            durationSeconds = json.long("duration_seconds"),
            ringSeconds = json.long("ring_seconds"),
        )
    }

    private fun readSignal(json: JsonValue): CallSocketEvent.Signalled? {
        val callId = json.string("call_id") ?: return null
        // §6f puts the signal's own type in `type` (`offer`, `answer`, `candidate`). The same key is
        // also how a frame might name its event, so a value that looks like an event name is not a
        // signal type and is skipped rather than shown to a screen as "call.signal".
        val rawType = json.string("type")
        val type = rawType?.takeIf { !it.startsWith("call.") && it != "signal" }
            ?: json.string("signal_type")
            ?: json.string("type_signal")
            ?: json.string("kind")
            ?: "signal"
        val payload = json.objectOrNull("payload") ?: json.objectOrNull("data")
        return CallSocketEvent.Signalled(
            callId = callId,
            conversationId = json.string("conversation_id"),
            from = json.string("from"),
            type = type,
            payload = payload?.toJsonString() ?: json.string("payload") ?: "",
        )
    }

    private fun readRelay(json: JsonValue): CallSocketEvent.Relayed? {
        val callId = json.string("call_id") ?: return null
        val relay = json.objectOrNull("relay") ?: json
        return CallSocketEvent.Relayed(
            callId = callId,
            receipt = RelayRecord(
                relayUsed = relay.boolean("relay_used"),
                waitedMs = relay.long("waited_ms"),
                recordedAt = relay.string("recorded_at"),
                relayPath = relay.string("relay_path"),
                note = relay.string("note"),
            ),
        )
    }
}
