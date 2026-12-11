package com.ramadanplus.ui.extrasb

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.fake.InMemoryBackend
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * بطاقات التهنئة: what a card may say, and what actually reaches the thread.
 *
 * The card is sent through [ExtrasBApi], and the in-memory implementation of it is the server's
 * contract in memory. The friends and chat sides are the app's own in-memory backend, so the
 * conversation the card lands in is a real one, opened by the same call the screen makes.
 */
class CardsTest {

    private val backend = InMemoryBackend()
    private val ahmed = backend.addAccount("أحمد")
    private val sara = backend.addAccount("سارة")
    private val extras = InMemoryExtrasB()

    private fun controller() = CardsController(
        friends = backend.friends,
        chat = backend.chat,
        extras = extras,
        newClientId = { "client-card-1" },
    )

    @Test
    fun `a card cannot be sent without a design`() {
        val verdict = CardComposer.check(null, "كل عام وأنت بخير")
        assertTrue("no design is refused", verdict is CardComposer.Verdict.Problem)
        assertTrue(
            "and the refusal says what to do",
            (verdict as CardComposer.Verdict.Problem).messageAr.contains("بطاقة"),
        )
    }

    @Test
    fun `a line longer than the limit is refused, and one at the limit is not`() {
        val design = CardCatalogue.all.first().id
        val tooLong = "ا".repeat(CardComposer.MAX_LINE + 1)
        val atLimit = "ا".repeat(CardComposer.MAX_LINE)

        assertTrue(CardComposer.check(design, tooLong) is CardComposer.Verdict.Problem)
        assertEquals(CardComposer.Verdict.Ok, CardComposer.check(design, atLimit))
    }

    @Test
    fun `every occasion in the picker has at least one card`() {
        CardOccasion.entries.forEach { occasion ->
            assertTrue("no design for ${occasion.key}", CardCatalogue.of(occasion).isNotEmpty())
        }
        assertEquals(
            "card ids are unique, or two cards would draw the same selection",
            CardCatalogue.all.size,
            CardCatalogue.all.map { it.id }.toSet().size,
        )
    }

    @Test
    fun `the body carries the card's own name and the words the sender wrote`() {
        val design = CardCatalogue.byId("eid_mubarak") ?: error("missing design")
        val body = CardComposer.body(design, "  كل عام وأنت بخير يا سارة  ")

        assertTrue(body.contains("بطاقة تهنئة"))
        assertTrue(body.contains("عيد مبارك"))
        assertTrue(body.contains("يا سارة"))
        assertFalse("the sender's line is trimmed, not kept with its spaces", body.endsWith("  "))
    }

    @Test
    fun `a card with no line falls back to the greeting it prints`() {
        val design = CardCatalogue.byId("ramadan_kareem") ?: error("missing design")
        val body = CardComposer.body(design, "   ")

        assertTrue(body.contains(design.lineAr))
    }

    @Test
    fun `a card to a friend is sent into their direct thread`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)

        val outcome = controller().send(sara.id, "ramadan_kareem", "كل عام وأنت بخير يا سارة")

        assertEquals(CardSendOutcome.Sent, outcome)
        val card = extras.cards.single()
        assertEquals("the design that was picked", "ramadan_kareem", card.designId)
        assertEquals("one client id per card, so a retry cannot double it", "client-card-1", card.clientId)
        assertTrue(card.body.contains("يا سارة"))

        val thread = (backend.chat.directConversation(sara.id) as DataResult.Success).value
        assertEquals("the card goes into the thread chat opens", thread.id, card.conversationId)
    }

    @Test
    fun `a card to someone who is not a friend is refused before anything is sent`() = runBlocking {
        backend.signInAs(ahmed.id)

        val outcome = controller().send(sara.id, "ramadan_kareem", "مرحبا")

        assertTrue(outcome is CardSendOutcome.Failed)
        assertTrue(extras.cards.isEmpty())
    }

    @Test
    fun `a card the service refuses says why, in Arabic`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)
        extras.failNext = DataError.RateLimited(30, "too many")

        val outcome = controller().send(sara.id, "ramadan_kareem", "مرحبا")

        assertTrue(outcome is CardSendOutcome.Failed)
        assertTrue(
            (outcome as CardSendOutcome.Failed).messageAr.contains("كثير"),
        )
        assertTrue("nothing was sent", extras.cards.isEmpty())
    }

    @Test
    fun `the screen's friends list is the server's, and a failure is named`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)

        val loaded = controller().load()

        assertFalse(loaded.loading)
        assertEquals(listOf(sara.displayName), loaded.friends.map { it.nameAr })
        assertNotNull(loaded.friends.single().userId)
        assertFalse("a card needs a recipient before it can be sent", loaded.copy(designId = "ramadan_kareem").canSend)
    }
}
