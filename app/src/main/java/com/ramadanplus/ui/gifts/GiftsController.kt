package com.ramadanplus.ui.gifts

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.GiftsApi
import java.util.TimeZone

/** What happened when a gift was sent. */
sealed interface SendOutcome {
    data object Sent : SendOutcome
    data class Failed(val errorAr: String) : SendOutcome
}

/**
 * The gift calls, in the order a screen needs them, over the real [GiftsApi].
 *
 * It is not a ViewModel on purpose: it holds no Android type and no dispatcher, so a plain JVM
 * test can drive it against the in-memory backend through the same interface the app uses.
 *
 * Only the five gift endpoints are called (navigation contract, section 5): the two lists, the
 * catalogue, sending and thanking. Nothing here reads another feature's data, and nothing here
 * touches points, a balance or a price, because a gift is symbolic and costs nothing.
 */
class GiftsController(
    private val gifts: GiftsApi,
    private val zone: TimeZone = TimeZone.getDefault(),
) {

    /** Loads both lists and the catalogue, and builds the screen state in one pass. */
    suspend fun load(
        tab: GiftsTab,
        thankedIds: Set<String>,
        previous: GiftsState = GiftsState(),
    ): GiftsState = GiftsStateBuilder.build(
        tab = tab,
        catalogue = gifts.catalogue(),
        received = gifts.received(),
        sent = gifts.sent(),
        thankedIds = thankedIds,
        zone = zone,
        previous = previous,
    )

    /** Thanks the sender of a received gift. The contract has no field to remember it, so it lasts the session. */
    suspend fun thank(giftId: String, current: GiftsState): GiftsState =
        when (val result = gifts.thank(giftId)) {
            is DataResult.Success -> current.copy(
                noticeAr = "أرسلنا شكرك.",
                actionErrorAr = null,
                receivedRows = current.receivedRows.map { row ->
                    if (row.id == giftId) row.copy(thanked = true) else row
                },
            )
            is DataResult.Failure -> current.copy(
                noticeAr = null,
                actionErrorAr = GiftsStateBuilder.errorCopyAr(result.error),
            )
        }

    suspend fun loadCatalogue(previous: GiftSendState = GiftSendState()): GiftSendState =
        GiftsStateBuilder.sendState(gifts.catalogue(), previous)

    /**
     * Sends one gift to [toUserId]. The blank checks happen here so a screen cannot send a request
     * the server would only reject, and the message is trimmed so a line of spaces is not a message.
     */
    suspend fun send(toUserId: String, giftId: String, message: String?): SendOutcome {
        if (toUserId.isBlank()) return SendOutcome.Failed("لم نعرف من نرسل إليه.")
        if (giftId.isBlank()) return SendOutcome.Failed("اختر هدية أولًا.")
        val line = message?.trim()?.ifEmpty { null }
        return when (val result = gifts.send(toUserId = toUserId, giftId = giftId, message = line)) {
            is DataResult.Success -> SendOutcome.Sent
            is DataResult.Failure -> SendOutcome.Failed(GiftsStateBuilder.errorCopyAr(result.error))
        }
    }
}
