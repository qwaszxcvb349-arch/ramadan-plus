package com.ramadanplus.ui.gifts

import com.ramadanplus.data.fake.InMemoryBackend
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The gift calls, driven against the in-memory backend through the same [com.ramadanplus.data.api.GiftsApi]
 * interface the app uses. The fake is the test double; the controller under test talks to the
 * real interface, so nothing here depends on the fake's implementation details beyond the contract.
 */
class GiftsControllerTest {

    /** A clock that moves forward on every call, so two gifts never share a timestamp. */
    private var now = 1_800_000_000_000L
    private val backend = InMemoryBackend(clock = { now += 1_000; now })
    private val ahmed = backend.addAccount("أحمد")
    private val sara = backend.addAccount("سارة")
    private val cairo = TimeZone.getTimeZone("Africa/Cairo")

    private fun controller() = GiftsController(backend.gifts, cairo)

    private fun catalogueId(): String = runBlocking {
        (backend.gifts.catalogue() as com.ramadanplus.data.DataResult.Success).value.first().id
    }

    @Test
    fun `a new inbox loads, empty, and says so`() = runBlocking {
        backend.signInAs(ahmed.id)

        val state = controller().load(GiftsTab.Received, emptySet())

        assertTrue(!state.loading)
        assertNull(state.receivedErrorAr)
        assertTrue(state.receivedRows.isEmpty())
        assertEquals("لم تصلك هدايا بعد.", state.emptyAr)
        assertEquals("لا هدايا", state.countAr)
    }

    @Test
    fun `a gift sent to a friend lands in the recipient's inbox`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)
        val giftId = catalogueId()

        val outcome = controller().send(sara.id, giftId, "رمضان كريم")
        assertEquals(SendOutcome.Sent, outcome)

        backend.signInAs(sara.id)
        val inbox = controller().load(GiftsTab.Received, emptySet())
        val row = inbox.receivedRows.single()

        assertEquals("رمضان كريم", row.lineAr)
        assertEquals("the sender's server id, so the row can gift back", ahmed.id, row.counterpartId)
        assertEquals("هدية واحدة", inbox.countAr)
        assertEquals(
            "the row names who gave it, from the name the server embedded",
            ahmed.displayName,
            row.counterpartAr,
        )
    }

    @Test
    fun `a gift from an account that is gone still arrives, named by the app's label`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)
        controller().send(sara.id, catalogueId(), "رمضان كريم")

        // The sender's account is deleted; the gift stays with the person who received it.
        backend.users.remove(ahmed.id)

        backend.signInAs(sara.id)
        val inbox = controller().load(GiftsTab.Received, emptySet())
        val row = inbox.receivedRows.single()

        assertEquals("the gift is still there", "رمضان كريم", row.lineAr)
        assertEquals("حساب محذوف", row.counterpartAr)
    }

    @Test
    fun `the sender sees it in the sent list`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)
        controller().send(sara.id, catalogueId(), null)

        val sent = controller().load(GiftsTab.Sent, emptySet())

        assertEquals(1, sent.sentRows.size)
        assertEquals(sara.id, sent.sentRows.single().counterpartId)
        assertTrue(sent.receivedRows.isEmpty())
    }

    @Test
    fun `sending to someone who is not a friend is refused in the contract's words`() = runBlocking {
        backend.signInAs(ahmed.id)

        val outcome = controller().send(sara.id, catalogueId(), null)

        assertEquals(SendOutcome.Failed("الهدايا بين الأصدقاء فقط."), outcome)
        assertTrue("nothing may be sent", controller().load(GiftsTab.Sent, emptySet()).sentRows.isEmpty())
    }

    @Test
    fun `a gift id the catalogue does not have is refused`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)

        assertEquals(SendOutcome.Failed("لم نجد هذه الهدية."), controller().send(sara.id, "gift_unknown", null))
    }

    @Test
    fun `a send with nothing picked never reaches the server`() = runBlocking {
        backend.signInAs(ahmed.id)

        assertEquals(SendOutcome.Failed("اختر هدية أولًا."), controller().send(sara.id, "", null))
        assertEquals(SendOutcome.Failed("لم نعرف من نرسل إليه."), controller().send("", catalogueId(), null))
    }

    @Test
    fun `the message is trimmed and a line of spaces is not a message`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)
        val giftId = catalogueId()

        controller().send(sara.id, giftId, "   لك   ")
        controller().send(sara.id, giftId, "    ")

        backend.signInAs(sara.id)
        val rows = controller().load(GiftsTab.Received, emptySet()).receivedRows

        // Newest first: the blank one is the later gift, and it falls back to what the gift is
        // rather than showing an empty bubble. Neither row carries a line of spaces.
        assertEquals(listOf("وردة رمضانية", "لك"), rows.map { it.lineAr })
        assertTrue("no row shows whitespace as a message", rows.none { it.lineAr.isNullOrBlank() })
    }

    @Test
    fun `the recipient can thank and the row remembers it for the session`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)
        controller().send(sara.id, catalogueId(), "لك")

        backend.signInAs(sara.id)
        val inbox = controller().load(GiftsTab.Received, emptySet())
        val giftId = inbox.receivedRows.single().id

        val after = controller().thank(giftId, inbox)

        assertEquals("أرسلنا شكرك.", after.noticeAr)
        assertNull(after.actionErrorAr)
        assertTrue(after.receivedRows.single().thanked)
        assertTrue("the thank action is gone once used", !after.receivedRows.single().canThank)
    }

    @Test
    fun `only the recipient can thank`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)
        controller().send(sara.id, catalogueId(), null)

        val sent = controller().load(GiftsTab.Sent, emptySet())
        val after = controller().thank(sent.sentRows.single().id, sent)

        assertEquals("لم نجد هذه الهدية.", after.actionErrorAr)
        assertNull(after.noticeAr)
    }

    @Test
    fun `signed out says so instead of showing an empty inbox`() = runBlocking {
        val state = controller().load(GiftsTab.Received, emptySet())

        assertEquals("سجّل الدخول أولًا لتصل الهدايا.", state.receivedErrorAr)
        assertNull("a failure is not an empty list", state.emptyAr)
    }

    @Test
    fun `the send screen's catalogue comes from the server`() = runBlocking {
        backend.signInAs(ahmed.id)

        val state = controller().loadCatalogue()

        assertTrue(!state.loading)
        assertNull(state.catalogueErrorAr)
        assertTrue(state.catalogue.isNotEmpty())
        assertTrue(state.catalogue.all { it.nameAr.isNotBlank() })
        assertTrue("nothing is picked until the person picks", !state.canSend)
    }
}
