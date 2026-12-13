package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.model.FriendAcceptance
import com.ramadanplus.data.model.CreateReport
import com.ramadanplus.data.model.ReportReceipt
import com.ramadanplus.data.model.FriendsSharePayload
import com.ramadanplus.data.model.FriendRequest
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.net.ApiClient

/** The contract's friend endpoints (section 4). */
class HttpFriendsApi(private val client: ApiClient) : FriendsApi {

    private val social = HttpSocialFriends(client)

    override suspend fun block(userId: String) = social.block(userId)
    override suspend fun blocked(cursor: String?) = social.blocked()
    override suspend fun unblock(userId: String) = social.unblock(userId)
    override suspend fun report(report: CreateReport) = social.report(report)
    override suspend fun shareConversations() = social.shareConversations()
    override suspend fun shareToConversation(conversationId: String, payload: FriendsSharePayload) =
        social.shareToConversation(conversationId, payload)

    override suspend fun request(
        username: String?,
        friendCode: String?,
        userId: String?,
        message: String?,
    ): DataResult<FriendRequest> {
        val identifiers = listOfNotNull(
            username?.takeIf { it.isNotBlank() },
            friendCode?.takeIf { it.isNotBlank() },
            userId?.takeIf { it.isNotBlank() },
        )
        if (identifiers.size != 1) {
            return DataResult.Failure(
                DataError.Validation("a friend request needs exactly one of a username, a friend code or a user id"),
            )
        }
        val body = jsonObject(
            "username" to jsonString(username?.takeIf { it.isNotBlank() }),
            "friend_code" to jsonString(friendCode?.takeIf { it.isNotBlank() }),
            "user_id" to jsonString(userId?.takeIf { it.isNotBlank() }),
            "message" to jsonString(message),
        )
        return client.post("/friends/requests", body) { json -> FriendRequest.read(json) }
    }

    override suspend fun requests(incoming: Boolean, cursor: String?): DataResult<Page<FriendRequest>> =
        client.get(
            "/friends/requests",
            mapOf("direction" to if (incoming) "incoming" else "outgoing", "cursor" to cursor),
        ) { json -> Page.read(json) { FriendRequest.read(it) } }

    override suspend fun accept(requestId: String): DataResult<FriendAcceptance> {
        badPathId(requestId, "request id")?.let { return DataResult.Failure(it) }
        return client.post("/friends/requests/$requestId/accept") { json -> FriendAcceptance.read(json) }
    }

    override suspend fun decline(requestId: String): DataResult<Unit> {
        badPathId(requestId, "request id")?.let { return DataResult.Failure(it) }
        return client.post("/friends/requests/$requestId/decline") { Unit }
    }

    override suspend fun friends(cursor: String?): DataResult<Page<PublicUser>> =
        client.get("/friends", mapOf("cursor" to cursor)) { json ->
            Page.read(json) { PublicUser.read(it) }
        }

    override suspend fun remove(userId: String): DataResult<Unit> {
        badPathId(userId, "user id")?.let { return DataResult.Failure(it) }
        return client.delete("/friends/$userId")
    }
}
