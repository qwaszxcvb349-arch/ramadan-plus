package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.FriendAcceptance
import com.ramadanplus.data.model.FriendRequest
import com.ramadanplus.data.model.CreateReport
import com.ramadanplus.data.model.ReportReceipt
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.FriendsSharePayload
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser

/**
 * Friends: requests in both directions, accepting, removing.
 * Contract: section 4 of `API_SPECIFICATION.md`.
 *
 * Accepting a request is also what creates the direct conversation, so the app never has to
 * create one separately: the server returns its id in [FriendAcceptance.conversationId].
 */
interface FriendsApi {

    /**
     * `POST /friends/requests`. Exactly one identifier is expected: a username, a friend code
     * from `GET /me/friend-code`, or a user id from search. Anything else is `validation_failed`.
     */
    suspend fun request(
        username: String? = null,
        friendCode: String? = null,
        userId: String? = null,
        message: String? = null,
    ): DataResult<FriendRequest>

    /** `GET /friends/requests?direction=`; [incoming] true asks for the requests sent to me. */
    suspend fun requests(incoming: Boolean = true, cursor: String? = null): DataResult<Page<FriendRequest>>

    /** `POST /friends/requests/{id}/accept`: returns the friend and the new conversation id. */
    suspend fun accept(requestId: String): DataResult<FriendAcceptance>

    /** `POST /friends/requests/{id}/decline`. */
    suspend fun decline(requestId: String): DataResult<Unit>

    /** `GET /friends`. */
    suspend fun friends(cursor: String? = null): DataResult<Page<PublicUser>>

    /**
     * `DELETE /friends/{user_id}`. The conversation stays, but sending in it is blocked until
     * the two are friends again: the app must not promise the thread will keep working.
     */
    suspend fun remove(userId: String): DataResult<Unit>

    /** `POST /blocks`, removes friendship and pending requests as one server operation. */
    suspend fun block(userId: String): DataResult<Unit> =
        DataResult.Failure(com.ramadanplus.data.DataError.NotConfigured("POST /blocks"))

    /**
     * `GET /blocks`: who this account has blocked.
     *
     * Verified against the deployed service on 13 December 2026: it answers `200` with
     * `{"items": [...], "next_cursor": null}`. Blocking without this list is a trap, because a block
     * that cannot be seen cannot be undone.
     */
    suspend fun blocked(cursor: String? = null): DataResult<Page<PublicUser>> =
        DataResult.Failure(com.ramadanplus.data.DataError.NotConfigured("GET /blocks"))

    /** `DELETE /blocks/{user_id}`: lifts a block. Verified today: answers `204`. */
    suspend fun unblock(userId: String): DataResult<Unit> =
        DataResult.Failure(com.ramadanplus.data.DataError.NotConfigured("DELETE /blocks/{user_id}"))

    /** `POST /reports`; the server rate-limits reports and returns an opaque receipt. */
    suspend fun report(report: CreateReport): DataResult<ReportReceipt> =
        DataResult.Failure(com.ramadanplus.data.DataError.NotConfigured("POST /reports"))

    /** Existing conversations for an explicit recipient choice on the sharing screen. */
    suspend fun shareConversations(): DataResult<Page<Conversation>> =
        DataResult.Failure(com.ramadanplus.data.DataError.NotConfigured("GET /conversations"))

    /** Sends a typed achievement/khatma share to only the conversation chosen by the person. */
    suspend fun shareToConversation(conversationId: String, payload: FriendsSharePayload): DataResult<Message> =
        DataResult.Failure(com.ramadanplus.data.DataError.NotConfigured("POST /conversations/{id}/messages"))
}
