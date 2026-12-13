package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.CallPageRecord
import com.ramadanplus.data.api.CallRecord
import com.ramadanplus.data.api.CallsApi
import com.ramadanplus.data.api.RelayRecord
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.jsonLong
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.long
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.requiredString
import com.ramadanplus.data.json.string
import com.ramadanplus.data.net.ApiClient

/**
 * The call routes of §6f, over the same [ApiClient] as the chat.
 *
 * That is the whole point of this class existing at all rather than the gateway building its own
 * client: `ApiClient` holds the one refresh lock, and two clients racing a refresh rotate a refresh
 * token twice and revoke the whole device session. One client, one session.
 *
 * Three shapes are read leniently, and said here rather than guessed silently:
 * - a single call comes back either as the object itself or under `{call:{...}}`;
 * - the history comes back either as `{items:[…], next_cursor}` or as a bare array, because both are
 *   one line apart in a handler and only one of them can be right;
 * - `relay` answers either the receipt itself or `{relay:{...}}`.
 */
class HttpCallsApi(private val client: ApiClient) : CallsApi {

    override suspend fun start(conversationId: String, kind: String): DataResult<CallRecord> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        if (kind != KIND_AUDIO && kind != KIND_VIDEO) {
            return DataResult.Failure(DataError.Validation("a call is either audio or video"))
        }
        return client.post(
            "/calls",
            jsonObject("conversation_id" to jsonString(conversationId), "kind" to jsonString(kind)),
        ) { json -> readCall(json) }
    }

    override suspend fun answer(callId: String): DataResult<CallRecord> = one(callId) {
        client.post("/calls/$callId/answer", jsonObject()) { json -> readCall(json) }
    }

    override suspend fun signal(callId: String, type: String, payload: String): DataResult<Unit> {
        badPathId(callId, "call id")?.let { return DataResult.Failure(it) }
        if (type.isBlank()) return DataResult.Failure(DataError.Validation("a signal needs a type"))
        return client.post(
            "/calls/$callId/signal",
            jsonObject("type" to jsonString(type), "payload" to jsonString(payload)),
        ) { Unit }
    }

    override suspend fun decline(callId: String): DataResult<CallRecord> = one(callId) {
        client.post("/calls/$callId/decline", jsonObject()) { json -> readCall(json) }
    }

    override suspend fun end(callId: String): DataResult<CallRecord> = one(callId) {
        client.post("/calls/$callId/end", jsonObject()) { json -> readCall(json) }
    }

    override suspend fun relay(callId: String, reason: String, waitedMs: Long): DataResult<RelayRecord> =
        one(callId) {
            client.post(
                "/calls/$callId/relay",
                jsonObject(
                    "reason" to jsonString(reason),
                    "waited_ms" to jsonLong(waitedMs),
                ),
            ) { json -> readRelay(json) }
        }

    override suspend fun call(callId: String): DataResult<CallRecord> = one(callId) {
        client.get("/calls/$callId") { json -> readCall(json) }
    }

    override suspend fun history(limit: Int, cursor: String?): DataResult<CallPageRecord> {
        val capped = limit.coerceIn(1, MAX_PAGE)
        return client.get(
            "/calls",
            query = mapOf("limit" to capped.toString(), "cursor" to cursor),
        ) { json ->
            val items = when (json) {
                is JsonValue.Arr -> json.items
                else -> json.array("items")
            }
            CallPageRecord(
                items = items.map { readCall(it) },
                nextCursor = json.string("next_cursor"),
            )
        }
    }

    /**
     * The id checks every route with an id in its path shares: an empty id would build `/calls//end`,
     * which the server answers with a 404 that reads like "this call is gone".
     */
    private suspend fun <T> one(
        callId: String,
        body: suspend () -> DataResult<T>,
    ): DataResult<T> {
        badPathId(callId, "call id")?.let { return DataResult.Failure(it) }
        return body()
    }

    private fun readCall(json: JsonValue): CallRecord {
        val call = json.objectOrNull("call") ?: json
        // §6f names the other person as `peer {user_id, display_name}`. A flat `peer_user_id` /
        // `peer_name` is accepted as a fallback, because the two shapes are one line apart in a
        // handler and a client that reads only one of them shows blank names in the call log.
        val peer = call.objectOrNull("peer")
        return CallRecord(
            id = call.requiredString("id"),
            conversationId = call.string("conversation_id") ?: "",
            kind = call.string("kind") ?: KIND_AUDIO,
            state = call.string("state") ?: STATE_RINGING,
            direction = call.string("direction") ?: "",
            peerUserId = peer?.string("user_id") ?: call.string("peer_user_id"),
            peerName = peer?.string("display_name") ?: call.string("peer_name") ?: "",
            startedAt = call.string("started_at"),
            answeredAt = call.string("answered_at"),
            endedAt = call.string("ended_at"),
            endedBy = call.string("ended_by"),
            endReason = call.string("end_reason"),
            durationSeconds = call.long("duration_seconds"),
            ringSeconds = call.long("ring_seconds"),
        )
    }

    private fun readRelay(json: JsonValue): RelayRecord {
        val relay = json.objectOrNull("relay") ?: json
        return RelayRecord(
            relayUsed = relay.boolean("relay_used"),
            waitedMs = relay.long("waited_ms"),
            recordedAt = relay.string("recorded_at"),
            relayPath = relay.string("relay_path"),
            note = relay.string("note"),
        )
    }

    private companion object {
        const val KIND_AUDIO = "audio"
        const val KIND_VIDEO = "video"
        const val STATE_RINGING = "ringing"

        /** The contract's own page size; repeated here so one screen cannot ask for a thousand. */
        const val MAX_PAGE = 50
    }
}
