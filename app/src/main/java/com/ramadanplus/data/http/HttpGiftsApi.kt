package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.GiftsApi
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.model.GiftOffer
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.UserGift
import com.ramadanplus.data.net.ApiClient

/** The contract's gift endpoints (section 6). */
class HttpGiftsApi(private val client: ApiClient) : GiftsApi {

    override suspend fun catalogue(): DataResult<List<GiftOffer>> =
        client.get("/gifts/catalog") { json -> json.array("items").map { GiftOffer.read(it) } }

    override suspend fun send(
        toUserId: String,
        giftId: String,
        message: String?,
        conversationId: String?,
    ): DataResult<UserGift> {
        badPathId(toUserId, "recipient id")?.let { return DataResult.Failure(it) }
        if (giftId.isBlank()) return DataResult.Failure(DataError.Validation("a gift id is required"))
        return client.post(
            "/gifts",
            jsonObject(
                "to_user_id" to jsonString(toUserId),
                "gift_id" to jsonString(giftId),
                "message" to jsonString(message),
                "conversation_id" to jsonString(conversationId),
            ),
        ) { json -> UserGift.read(json) }
    }

    override suspend fun received(cursor: String?): DataResult<Page<UserGift>> =
        client.get("/gifts/received", mapOf("cursor" to cursor)) { json ->
            Page.read(json) { UserGift.read(it) }
        }

    override suspend fun sent(cursor: String?): DataResult<Page<UserGift>> =
        client.get("/gifts/sent", mapOf("cursor" to cursor)) { json ->
            Page.read(json) { UserGift.read(it) }
        }

    override suspend fun thank(giftId: String): DataResult<Unit> {
        badPathId(giftId, "gift id")?.let { return DataResult.Failure(it) }
        return client.post("/gifts/$giftId/thank") { Unit }
    }
}
