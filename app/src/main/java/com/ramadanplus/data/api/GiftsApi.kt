package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.GiftOffer
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.UserGift

/**
 * Gifts: the server's catalogue, sending, the two inboxes and the thank-you card.
 * Contract: section 6 of `API_SPECIFICATION.md`.
 *
 * Gifts are symbolic, not currency: sending one costs no points, so no screen may show a price
 * next to a gift or a balance going down.
 */
interface GiftsApi {

    /** `GET /gifts/catalog`. The list, names and emoji are the server's, never hardcoded. */
    suspend fun catalogue(): DataResult<List<GiftOffer>>

    /**
     * `POST /gifts`. Friends only, 20 per day. With a [conversationId] the gift also lands in
     * that conversation as a `gift` message.
     */
    suspend fun send(
        toUserId: String,
        giftId: String,
        message: String? = null,
        conversationId: String? = null,
    ): DataResult<UserGift>

    /** `GET /gifts/received`. */
    suspend fun received(cursor: String? = null): DataResult<Page<UserGift>>

    /** `GET /gifts/sent`. */
    suspend fun sent(cursor: String? = null): DataResult<Page<UserGift>>

    /** `POST /gifts/{id}/thank`: sends a thank-you card back to the sender. */
    suspend fun thank(giftId: String): DataResult<Unit>
}
