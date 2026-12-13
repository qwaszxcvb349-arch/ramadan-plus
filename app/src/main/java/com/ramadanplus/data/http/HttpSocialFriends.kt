package com.ramadanplus.data.http

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.requiredString
import com.ramadanplus.data.model.CreateReport
import com.ramadanplus.data.model.ReportReceipt
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.FriendsSharePayload
import java.util.UUID

/** Block and report endpoints from backend API contract section 4 and explicitly selected conversation shares. */
internal class HttpSocialFriends(private val client: com.ramadanplus.data.net.ApiClient) {
    suspend fun block(userId: String): DataResult<Unit> {
        badPathId(userId, "user id")?.let { return DataResult.Failure(it) }
        return client.post("/blocks", jsonObject("user_id" to jsonString(userId))) { Unit }
    }

    suspend fun blocked(): DataResult<com.ramadanplus.data.model.Page<com.ramadanplus.data.model.PublicUser>> =
        client.get("/blocks") { json ->
            com.ramadanplus.data.model.Page.read(json) { com.ramadanplus.data.model.PublicUser.read(it) }
        }

    suspend fun unblock(userId: String): DataResult<Unit> {
        badPathId(userId, "user id")?.let { return DataResult.Failure(it) }
        return client.delete("/blocks/$userId")
    }

    suspend fun shareConversations() = client.get("/conversations") { json ->
        com.ramadanplus.data.model.Page.read(json) { Conversation.read(it) }
    }

    suspend fun shareToConversation(conversationId: String, payload: FriendsSharePayload): DataResult<Message> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        val body = jsonObject(
            "client_id" to jsonString(UUID.randomUUID().toString()),
            "type" to jsonString(payload.type.wire),
            "body" to jsonString(payload.body),
            "metadata" to JsonValue.Obj(payload.metadata),
        )
        return client.post("/conversations/$conversationId/messages", body) { Message.read(it) }
    }

    suspend fun report(report: CreateReport): DataResult<ReportReceipt> = client.post(
        "/reports",
        jsonObject(
            "target_user_id" to jsonString(report.targetUserId),
            "target_type" to jsonString(report.targetType.wire),
            "target_id" to jsonString(report.targetId),
            "reason" to jsonString(report.reason.wire),
            "note" to jsonString(report.note?.trim()?.takeIf(String::isNotEmpty)),
        ),
    ) { json -> ReportReceipt(json.requiredString("report_id")) }

}
