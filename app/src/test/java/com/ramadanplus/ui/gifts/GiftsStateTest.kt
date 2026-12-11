package com.ramadanplus.ui.gifts

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.GiftOffer
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.UserGift
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two gift screens' states, built from the server's answers.
 *
 * The cases that matter are the ones a person would notice: the newest gift first, no gift twice,
 * a real reason when a list failed, and the difference between "nothing yet" and "we could not ask".
 */
class GiftsStateTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")

    private fun gift(
        id: String,
        giftId: String = "gift_lantern",
        name: String? = "فانوس رمضان",
        emoji: String? = "🏮",
        from: String = "user-ahmed",
        to: String = "user-sara",
        message: String? = null,
        createdAt: String? = "2026-12-10T21:49:45.598Z",
    ) = UserGift(
        id = id,
        giftId = giftId,
        giftNameAr = name,
        giftEmoji = emoji,
        fromUserId = from,
        toUserId = to,
        message = message,
        conversationId = null,
        createdAt = createdAt,
    )

    private fun page(vararg items: UserGift): DataResult<Page<UserGift>> =
        DataResult.Success(Page(items.toList(), nextCursor = null))

    private val catalogue = DataResult.Success(
        listOf(
            GiftOffer("gift_lantern", "فانوس رمضان", "🏮", "فانوس يضيء المحادثة.", "classic"),
            GiftOffer("gift_dates", "تمر الإفطار", "🌴", "طبق تمر للإفطار.", "iftar"),
        ),
    )

    @Test
    fun `the newest gift comes first`() {
        val state = GiftsStateBuilder.build(
            tab = GiftsTab.Received,
            catalogue = catalogue,
            received = page(
                gift("old", createdAt = "2026-12-01T10:00:00.000Z"),
                gift("new", createdAt = "2026-12-10T10:00:00.000Z"),
                gift("middle", createdAt = "2026-12-05T10:00:00.000Z"),
            ),
            sent = page(),
            zone = cairo,
        )

        assertEquals(listOf("new", "middle", "old"), state.receivedRows.map { it.id })
    }

    @Test
    fun `the same gift never appears twice`() {
        val state = GiftsStateBuilder.build(
            tab = GiftsTab.Received,
            catalogue = catalogue,
            received = page(gift("one"), gift("one")),
            sent = page(),
            zone = cairo,
        )

        assertEquals(1, state.receivedRows.size)
        assertEquals("هدية واحدة", state.countAr)
    }

    @Test
    fun `a gift with no timestamp sorts last instead of breaking the list`() {
        val state = GiftsStateBuilder.build(
            tab = GiftsTab.Received,
            catalogue = catalogue,
            received = page(gift("undated", createdAt = null), gift("dated")),
            sent = page(),
            zone = cairo,
        )

        assertEquals(listOf("dated", "undated"), state.receivedRows.map { it.id })
        assertNull(state.receivedRows.last().dateAr)
    }

    @Test
    fun `the message is shown when there is one and the gift's description when there is not`() {
        val state = GiftsStateBuilder.build(
            tab = GiftsTab.Received,
            catalogue = catalogue,
            received = page(
                gift("with-message", message = "رمضان كريم"),
                gift("without-message", giftId = "gift_dates"),
            ),
            sent = page(),
            zone = cairo,
        )

        val byId = state.receivedRows.associateBy { it.id }
        assertEquals("رمضان كريم", byId.getValue("with-message").lineAr)
        assertEquals("طبق تمر للإفطار.", byId.getValue("without-message").lineAr)
    }

    @Test
    fun `a gift the catalogue does not know still shows, with no line`() {
        val state = GiftsStateBuilder.build(
            tab = GiftsTab.Received,
            catalogue = catalogue,
            received = page(gift("unknown", giftId = "gift_retired", name = null, emoji = null)),
            sent = page(),
            zone = cairo,
        )

        val row = state.receivedRows.single()
        assertEquals("هدية", row.nameAr)
        assertNull(row.lineAr)
        assertEquals("", row.emoji)
    }

    @Test
    fun `a failed list shows the reason and is not mistaken for an empty one`() {
        val state = GiftsStateBuilder.build(
            tab = GiftsTab.Received,
            catalogue = catalogue,
            received = DataResult.Failure(DataError.Transport("no network")),
            sent = page(gift("sent-one")),
            zone = cairo,
        )

        assertEquals("لا اتصال بالشبكة الآن.", state.errorAr)
        assertNull("a failure is not an empty list", state.emptyAr)
        assertTrue(state.receivedRows.isEmpty())
        assertEquals("a failure in one tab does not empty the other", 1, state.sentRows.size)
    }

    @Test
    fun `not configured is said plainly instead of pretending`() {
        val state = GiftsStateBuilder.build(
            tab = GiftsTab.Sent,
            catalogue = DataResult.Failure(DataError.NotConfigured("GET /gifts/sent")),
            received = page(),
            sent = DataResult.Failure(DataError.NotConfigured("GET /gifts/sent")),
            zone = cairo,
        )

        assertEquals("الهدايا تحتاج الخادم، ولم يُضبط عنوانه بعد على هذا الإصدار.", state.errorAr)
    }

    @Test
    fun `an empty inbox says so in each direction`() {
        val received = GiftsStateBuilder.build(
            tab = GiftsTab.Received,
            catalogue = catalogue,
            received = page(),
            sent = page(),
            zone = cairo,
        )
        assertEquals("لم تصلك هدايا بعد.", received.emptyAr)
        assertEquals("لا هدايا", received.countAr)

        val sent = GiftsStateBuilder.build(
            tab = GiftsTab.Sent,
            catalogue = catalogue,
            received = page(),
            sent = page(),
            zone = cairo,
        )
        assertEquals("لم ترسل هدايا بعد.", sent.emptyAr)
    }

    @Test
    fun `the tab picks which list is on screen`() {
        val state = GiftsStateBuilder.build(
            tab = GiftsTab.Sent,
            catalogue = catalogue,
            received = page(gift("in", to = "user-ahmed")),
            sent = page(gift("out", from = "user-ahmed")),
            zone = cairo,
        )

        assertEquals(listOf("out"), state.rows.map { it.id })
        assertEquals(listOf("in"), state.receivedRows.map { it.id })
        assertEquals(GiftsTab.Sent, state.tab)
    }

    @Test
    fun `the counterpart id is the sender when received and the recipient when sent`() {
        val received = GiftsStateBuilder.build(
            tab = GiftsTab.Received,
            catalogue = catalogue,
            received = page(gift("in", from = "user-ahmed", to = "user-me")),
            sent = page(),
            zone = cairo,
        ).receivedRows.single()

        val sent = GiftsStateBuilder.build(
            tab = GiftsTab.Sent,
            catalogue = catalogue,
            received = page(),
            sent = page(gift("out", from = "user-me", to = "user-sara")),
            zone = cairo,
        ).sentRows.single()

        assertEquals("user-ahmed", received.counterpartId)
        assertEquals("user-sara", sent.counterpartId)
    }

    @Test
    fun `a gift with no sender id cannot be sent back to`() {
        val row = GiftsStateBuilder.build(
            tab = GiftsTab.Received,
            catalogue = catalogue,
            received = page(gift("anonymous", from = "")),
            sent = page(),
            zone = cairo,
        ).receivedRows.single()

        assertTrue("an empty id must not become a route", !row.canGiftBack)
    }

    @Test
    fun `only a received gift that was not thanked offers the thank action`() {
        val state = GiftsStateBuilder.build(
            tab = GiftsTab.Received,
            catalogue = catalogue,
            received = page(gift("one"), gift("two")),
            sent = page(gift("out")),
            thankedIds = setOf("one"),
            zone = cairo,
        )

        val byId = state.receivedRows.associateBy { it.id }
        assertTrue(byId.getValue("one").thanked)
        assertTrue(!byId.getValue("one").canThank)
        assertTrue(byId.getValue("two").canThank)
        assertTrue("a sent gift is never thanked", !state.sentRows.single().thanked)
    }

    @Test
    fun `the send state offers the catalogue and blocks sending until a gift is picked`() {
        val loading = GiftSendState()
        assertTrue(loading.loading)
        assertTrue(!loading.canSend)

        val ready = GiftsStateBuilder.sendState(catalogue)
        assertTrue(!ready.loading)
        assertEquals(2, ready.catalogue.size)
        assertTrue("nothing picked yet", !ready.canSend)

        assertTrue(ready.copy(selectedGiftId = "gift_lantern").canSend)
        assertTrue("sending in flight", !ready.copy(selectedGiftId = "gift_lantern", sending = true).canSend)
        assertTrue("already sent", !ready.copy(selectedGiftId = "gift_lantern", sent = true).canSend)
    }

    @Test
    fun `a catalogue that failed says why on the send screen`() {
        val state = GiftsStateBuilder.sendState(DataResult.Failure(DataError.Unauthorized("no session")))
        assertEquals("سجّل الدخول أولًا لتصل الهدايا.", state.catalogueErrorAr)
        assertTrue(state.catalogue.isEmpty())
        assertTrue(!state.canSend)
    }

    @Test
    fun `every failure code gets Arabic words, and the two auth codes share one`() {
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
        val lines = errors.map { GiftsStateBuilder.errorCopyAr(it) }

        assertTrue("every code must say something", lines.all { it.isNotBlank() })
        assertTrue(
            "no Latin text reaches the screen",
            lines.none { line -> line.any { it in 'a'..'z' || it in 'A'..'Z' } },
        )
        // unauthorized and token_expired are one story for a person: sign in again. The rest each
        // get their own words, so a failure never reads as the wrong failure.
        assertEquals("the two auth codes share one line", lines[1], lines[2])
        val others = lines.filterIndexed { index, _ -> index != 2 }
        assertEquals("every other code has its own words", others.size, others.toSet().size)
    }
}
