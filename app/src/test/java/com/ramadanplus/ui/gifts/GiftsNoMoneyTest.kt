package com.ramadanplus.ui.gifts

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.GiftOffer
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.UserGift
import java.util.TimeZone
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rule the product owner is firmest about: a gift must never look like money.
 *
 * This is a guard, not a sample. It builds the fullest state the screens can draw - both lists
 * with names, messages and dates, every failure line, the send screen with the whole catalogue -
 * and fails if any string it would put on screen contains a currency, a price, a balance or a
 * points figure. If someone later adds a price field to the API and renders it, this test is what
 * stops it reaching the owner's screen.
 */
class GiftsNoMoneyTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")

    private val banned = listOf(
        // currencies and their symbols
        "ريال", "جنيه", "دولار", "يورو", "درهم", "دينار", "﷼", "$", "€", "£", "USD", "EGP", "SAR",
        // price, cost, payment, balance
        "سعر", "ثمن", "تكلفة", "رصيد", "فاتورة", "محفظة", "بطاقة", "كارت", "دفع", "ادفع",
        "شراء", "اشتري", "خصم", "مجان", "اشتراك",
        // points, because a gift costs none and must not imply a ledger
        "نقاط", "نقطة",
    )

    private fun offer(id: String, name: String, description: String) =
        GiftOffer(id = id, nameAr = name, emoji = "🎁", descriptionAr = description, category = "classic")

    private fun gift(id: String, giftId: String, from: String, to: String, message: String?) = UserGift(
        id = id,
        giftId = giftId,
        giftNameAr = "فانوس رمضان",
        giftEmoji = "🏮",
        fromUserId = from,
        toUserId = to,
        message = message,
        conversationId = null,
        createdAt = "2026-12-10T21:49:45.598Z",
    )

    private fun page(vararg items: UserGift): DataResult<Page<UserGift>> =
        DataResult.Success(Page(items.toList(), nextCursor = null))

    private val catalogue = listOf(
        offer("gift_lantern", "فانوس رمضان", "فانوس يضيء المحادثة."),
        offer("gift_dates", "تمر الإفطار", "طبق تمر للإفطار."),
    )

    /** Every string the two screens can put in front of a person, gathered in one place. */
    private fun renderedStrings(): List<String> {
        val strings = mutableListOf<String>()

        for (tab in GiftsTab.entries) {
            strings += tab.labelAr
            val full = GiftsStateBuilder.build(
                tab = tab,
                catalogue = DataResult.Success(catalogue),
                received = page(gift("in-1", "gift_lantern", "user-a", "user-b", "رمضان كريم")),
                sent = page(gift("out-1", "gift_dates", "user-b", "user-a", null)),
                thankedIds = setOf("in-1"),
                zone = cairo,
            )
            strings += full.countAr
            full.emptyAr?.let { strings += it }
            full.errorAr?.let { strings += it }
            full.rows.forEach { row ->
                strings += row.nameAr
                strings += row.emoji
                row.counterpartAr?.let { strings += it }
                row.lineAr?.let { strings += it }
                row.dateAr?.let { strings += it }
            }
            // the empty state, which has its own copy
            val empty = GiftsStateBuilder.build(
                tab = tab,
                catalogue = DataResult.Success(catalogue),
                received = page(),
                sent = page(),
                zone = cairo,
            )
            empty.emptyAr?.let { strings += it }
        }

        // every failure line, in both tabs and on the send screen
        val errors = listOf(
            DataError.NotConfigured("op"),
            DataError.Unauthorized("x"),
            DataError.TokenExpired("x"),
            DataError.Forbidden("x"),
            DataError.NotFound("x"),
            DataError.RateLimited(5, "x"),
            DataError.Conflict("x"),
            DataError.Validation("x"),
            DataError.Transport("x"),
            DataError.Malformed("x"),
            DataError.Server(500, "internal", "x"),
            DataError.AssistantUnavailable("x"),
        )
        errors.forEach { strings += GiftsStateBuilder.errorCopyAr(it) }

        val sendReady = GiftsStateBuilder.sendState(DataResult.Success(catalogue))
        sendReady.catalogue.forEach { strings += it.nameAr; it.descriptionAr?.let { d -> strings += d } }
        sendReady.catalogueErrorAr?.let { strings += it }

        // the fixed copy on the two screens
        strings += listOf(
            "الهدايا",
            "هدايا رمزية بين الأصدقاء، بلا مقابل.",
            "أهدِ هدية",
            "هدية رمزية، بلا مقابل.",
            "شكر",
            "أرسلنا شكرك.",
            "أرسل",
            "جارٍ الإرسال…",
            "جارٍ التحميل…",
            "أعد المحاولة",
            "اختر هدية من القائمة",
            "رسالة مع الهدية (اختياري)",
            "لا هدايا في القائمة الآن.",
            "هدية",
        )
        return strings
    }

    @Test
    fun `no string on the gift screens mentions money, a price or points`() {
        val offences = mutableListOf<String>()
        for (text in renderedStrings()) {
            for (word in banned) {
                if (text.contains(word, ignoreCase = true)) {
                    offences += "\"$text\" contains \"$word\""
                }
            }
        }
        assertTrue(
            "a gift must never read as a purchase: " + offences.joinToString("; "),
            offences.isEmpty(),
        )
    }

    @Test
    fun `the guard itself would catch a price`() {
        // Proves the check above is not vacuous: a price field rendered into a row must fail it.
        val withPrice = GiftRow(
            id = "x",
            emoji = "🏮",
            nameAr = "فانوس رمضان — ٥ ريال",
            counterpartId = "",
            counterpartAr = null,
            lineAr = null,
            dateAr = null,
            thanked = false,
        )
        assertTrue(
            "the banned list must catch a price",
            banned.any { withPrice.nameAr.contains(it) },
        )
    }

    @Test
    fun `the screens carry no price, balance or cost field at all`() {
        // A structural check: the state types are what the screens draw from, so a money field
        // would have to appear here first.
        val names = GiftsState::class.java.declaredFields.map { it.name.lowercase() } +
            GiftRow::class.java.declaredFields.map { it.name.lowercase() } +
            GiftSendState::class.java.declaredFields.map { it.name.lowercase() }

        val moneyFields = names.filter { name ->
            listOf("price", "cost", "currency", "balance", "points", "paid", "amount").any { it in name }
        }
        assertTrue("no money field may exist on a gift state: $moneyFields", moneyFields.isEmpty())
    }
}
