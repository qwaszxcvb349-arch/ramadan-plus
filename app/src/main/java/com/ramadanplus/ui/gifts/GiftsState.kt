package com.ramadanplus.ui.gifts

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.GiftOffer
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.UserGift
import java.util.TimeZone

/** The two lists the screen shows. There is no third: a gift is either received or sent. */
enum class GiftsTab(val labelAr: String) {
    Received("وصلتني"),
    Sent("أرسلتها"),
}

/**
 * One gift as a row.
 *
 * [counterpartId] is the server id of the other person, kept so the row can offer "أهدِ هدية"
 * back through the screen's own callback. It is never shown: a route takes a server id, a screen
 * shows a name, and the row shows none when the payload carries none.
 */
data class GiftRow(
    val id: String,
    val emoji: String,
    val nameAr: String,
    val counterpartId: String,
    val counterpartAr: String?,
    val lineAr: String?,
    val dateAr: String?,
    val thanked: Boolean,
) {
    /** Only a received gift is thanked, and only when the server told us who sent it. */
    val canThank: Boolean get() = !thanked

    /** Sending a gift back needs a real server id for the other person. */
    val canGiftBack: Boolean get() = counterpartId.isNotBlank()
}

/**
 * Everything the gifts list draws.
 *
 * It holds both lists at once so switching tabs is instant and never shows a stale count, and it
 * carries no price, balance or cost: a gift here is symbolic, so there is nothing of that kind to
 * show. `GiftsNoMoneyTest` fails if a string ever grows one.
 */
data class GiftsState(
    val loading: Boolean = true,
    val tab: GiftsTab = GiftsTab.Received,
    val receivedRows: List<GiftRow> = emptyList(),
    val sentRows: List<GiftRow> = emptyList(),
    val receivedErrorAr: String? = null,
    val sentErrorAr: String? = null,
    val noticeAr: String? = null,
    val actionErrorAr: String? = null,
) {
    val rows: List<GiftRow> get() = if (tab == GiftsTab.Received) receivedRows else sentRows

    val errorAr: String? get() = if (tab == GiftsTab.Received) receivedErrorAr else sentErrorAr

    val countAr: String get() = GiftsFormat.giftCount(rows.size)

    /** Why the tab is empty, when it is empty for a reason other than "nothing yet". */
    val emptyAr: String? get() = when {
        loading || errorAr != null || rows.isNotEmpty() -> null
        tab == GiftsTab.Received -> "لم تصلك هدايا بعد."
        else -> "لم ترسل هدايا بعد."
    }
}

/** The send screen's state: the catalogue, the pick, the optional line, and the outcome. */
data class GiftSendState(
    val loading: Boolean = true,
    val catalogue: List<GiftOffer> = emptyList(),
    val catalogueErrorAr: String? = null,
    val selectedGiftId: String? = null,
    val message: String = "",
    val sending: Boolean = false,
    val sendErrorAr: String? = null,
    val sent: Boolean = false,
) {
    val canSend: Boolean get() = selectedGiftId != null && !sending && !sent
}

/**
 * Turns the server's answers into the two screen states. Pure: no Android, no clock of its own,
 * so ordering, copy and the thank flags can be asserted directly.
 */
object GiftsStateBuilder {

    /**
     * The Arabic line for a failed call. A server message never becomes UI text: the contract's
     * code decides the words, so this is a table over [DataError] and not a passthrough.
     */
    fun errorCopyAr(error: DataError): String = when (error) {
        is DataError.NotConfigured ->
            "الهدايا تحتاج الخادم، ولم يُضبط عنوانه بعد على هذا الإصدار."
        is DataError.Unauthorized, is DataError.TokenExpired ->
            "سجّل الدخول أولًا لتصل الهدايا."
        is DataError.Forbidden ->
            "الهدايا بين الأصدقاء فقط."
        is DataError.NotFound ->
            "لم نجد هذه الهدية."
        is DataError.RateLimited ->
            "محاولات كثيرة في وقت قصير. انتظر قليلًا ثم أعد المحاولة."
        is DataError.Conflict ->
            "تمت العملية من قبل."
        is DataError.Validation ->
            "لم يُقبل الطلب. راجع البيانات."
        is DataError.Transport ->
            "لا اتصال بالشبكة الآن."
        is DataError.Malformed ->
            "وصل رد غير مفهوم من الخادم."
        is DataError.Server ->
            "الخادم لم يستجب كما ينبغي."
        is DataError.AssistantUnavailable ->
            "الخدمة غير متاحة الآن."
    }

    /** Newest first, and never the same gift twice, whatever the pages did. */
    fun ordered(items: List<UserGift>): List<UserGift> =
        items.distinctBy { it.id }
            .sortedByDescending { GiftsFormat.parseIso(it.createdAt) ?: Long.MIN_VALUE }

    fun rows(
        tab: GiftsTab,
        page: DataResult<Page<UserGift>>,
        catalogue: List<GiftOffer>,
        thankedIds: Set<String>,
        zone: TimeZone,
    ): List<GiftRow> {
        val items = (page as? DataResult.Success)?.value?.items ?: return emptyList()
        val byId = catalogue.associateBy { it.id }
        return ordered(items).map { gift ->
            val counterpartId = if (tab == GiftsTab.Received) gift.fromUserId else gift.toUserId
            GiftRow(
                id = gift.id,
                emoji = gift.giftEmoji?.trim().orEmpty(),
                nameAr = GiftsFormat.giftNameOf(gift),
                counterpartId = counterpartId,
                counterpartAr = if (tab == GiftsTab.Received) GiftsFormat.counterpartNameAr(gift) else null,
                lineAr = GiftsFormat.lineFor(gift, byId[gift.giftId]),
                dateAr = GiftsFormat.dateAr(gift.createdAt, zone),
                thanked = tab == GiftsTab.Received && gift.id in thankedIds,
            )
        }
    }

    fun build(
        tab: GiftsTab,
        catalogue: DataResult<List<GiftOffer>>,
        received: DataResult<Page<UserGift>>,
        sent: DataResult<Page<UserGift>>,
        thankedIds: Set<String> = emptySet(),
        zone: TimeZone = TimeZone.getDefault(),
        previous: GiftsState = GiftsState(),
    ): GiftsState {
        val catalogueValue = (catalogue as? DataResult.Success)?.value.orEmpty()
        return previous.copy(
            loading = false,
            tab = tab,
            receivedRows = rows(GiftsTab.Received, received, catalogueValue, thankedIds, zone),
            receivedErrorAr = (received as? DataResult.Failure)?.let { errorCopyAr(it.error) },
            sentRows = rows(GiftsTab.Sent, sent, catalogueValue, thankedIds, zone),
            sentErrorAr = (sent as? DataResult.Failure)?.let { errorCopyAr(it.error) },
        )
    }

    fun sendState(catalogue: DataResult<List<GiftOffer>>, previous: GiftSendState = GiftSendState()): GiftSendState =
        previous.copy(
            loading = false,
            catalogue = (catalogue as? DataResult.Success)?.value.orEmpty(),
            catalogueErrorAr = (catalogue as? DataResult.Failure)?.let { errorCopyAr(it.error) },
        )
}
