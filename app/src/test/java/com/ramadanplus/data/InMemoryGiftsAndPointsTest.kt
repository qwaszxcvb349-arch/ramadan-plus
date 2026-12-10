package com.ramadanplus.data

import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.model.PointsEventKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryGiftsAndPointsTest {

    private val backend = InMemoryBackend(clock = { 1_800_000_000_000L })
    private val ahmed = backend.addAccount("أحمد")
    private val sara = backend.addAccount("سارة")

    @Test
    fun `the catalogue comes from the backend, not from the app`() = runBlocking {
        backend.signInAs(ahmed.id)
        val catalogue = backend.gifts.catalogue().value()
        assertTrue(catalogue.isNotEmpty())
        assertTrue(catalogue.all { it.id.isNotBlank() && it.nameAr.isNotBlank() })
    }

    @Test
    fun `a gift is friends only`() = runBlocking {
        backend.signInAs(ahmed.id)
        val giftId = backend.gifts.catalogue().value().first().id

        assertEquals("forbidden", backend.gifts.send(sara.id, giftId).errorCode())

        backend.befriend(ahmed.id, sara.id)
        assertEquals("not_found", backend.gifts.send(sara.id, "gift_unknown").errorCode())
        backend.gifts.send(sara.id, giftId, message = "رمضان كريم").value()

        assertEquals(1, backend.gifts.sent().value().items.size)
        backend.signInAs(sara.id)
        val received = backend.gifts.received().value().items.single()
        assertEquals(ahmed.id, received.fromUserId)
        assertEquals("رمضان كريم", received.message)
        assertEquals(0, backend.gifts.sent().value().items.size)
    }

    @Test
    fun `a gift sent inside a conversation also lands as a message`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!
        backend.signInAs(ahmed.id)
        val giftId = backend.gifts.catalogue().value().first().id

        backend.gifts.send(sara.id, giftId, message = "لك", conversationId = conversation).value()
        val message = backend.messagesIn(conversation).single()
        assertEquals("gift", message.type)
        assertEquals(1L, message.seq)
    }

    @Test
    fun `only the recipient can thank`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)
        val giftId = backend.gifts.catalogue().value().first().id
        val gift = backend.gifts.send(sara.id, giftId).value()

        assertEquals("not_found", backend.gifts.thank(gift.id).errorCode())
        backend.signInAs(sara.id)
        backend.gifts.thank(gift.id).value()
    }

    @Test
    fun `a points award comes from the server table`() = runBlocking {
        backend.signInAs(ahmed.id)

        val first = backend.points.report(PointsEventKind.QuranPage, "page:42").value()
        assertEquals(5, first.awarded)
        assertEquals(5, first.balance)
        assertFalse(first.duplicate)

        val second = backend.points.report(PointsEventKind.FajrRecord, "2026-12-11").value()
        assertEquals(25, second.awarded)
        assertEquals(30, second.balance)
    }

    @Test
    fun `replaying the same kind and source id credits nothing`() = runBlocking {
        backend.signInAs(ahmed.id)
        backend.points.report(PointsEventKind.QuranPage, "page:42").value()

        val replay = backend.points.report(PointsEventKind.QuranPage, "page:42").value()
        assertTrue(replay.duplicate)
        assertEquals(0, replay.awarded)
        assertEquals(5, replay.balance)
        assertEquals(1, backend.points.transactions().value().items.size)

        // The same page on another day is a different source id and does count.
        val nextDay = backend.points.report(PointsEventKind.QuranPage, "2026-12-12:page:42").value()
        assertFalse(nextDay.duplicate)
        assertEquals(10, nextDay.balance)
    }

    @Test
    fun `a source id is required`() = runBlocking {
        backend.signInAs(ahmed.id)
        assertEquals("validation_failed", backend.points.report(PointsEventKind.QuranPage, "  ").errorCode())
        assertEquals(0, backend.points.transactions().value().items.size)
    }

    @Test
    fun `the level shown is the server's threshold table, not a local guess`() = runBlocking {
        backend.signInAs(ahmed.id)
        backend.points.report(PointsEventKind.KhatmaComplete, "khatma:1").value()
        backend.points.report(PointsEventKind.KhatmaComplete, "khatma:2").value()

        val snapshot = backend.points.snapshot().value()
        assertEquals(400, snapshot.balance)
        // Contract thresholds [0, 100, 300, 600, ...]: 400 is level 3 and 600 is next.
        // :core:points PointsEngine.levelFor(400) answers 1 with its 500 step; that divergence is
        // listed in the report to main. The client shows the server's number.
        assertEquals(3, snapshot.level)
        assertEquals(600, snapshot.nextLevelAt)
        assertEquals(0, snapshot.earnedToday)
    }

    @Test
    fun `points belong to the account that earned them`() = runBlocking {
        backend.signInAs(ahmed.id)
        backend.points.report(PointsEventKind.DailyDeed, "deed:1").value()

        backend.signInAs(sara.id)
        assertEquals(0, backend.points.snapshot().value().balance)
        assertNull(backend.points.transactions().value().items.firstOrNull())
    }

    @Test
    fun `the assistant never presents a fake answer as guidance`() = runBlocking {
        backend.signInAs(ahmed.id)

        val answer = backend.assistant.ask("ما حكم من نسي الصيام؟", screen = "home").value()
        assertTrue("the fake must say it is a fake", answer.answer.contains("تجريبية"))
        assertEquals("limited", answer.confidence)
        assertTrue("the disclaimer must say it is a test answer", answer.disclaimerAr!!.contains("اختبارية"))
        assertTrue(answer.sources.isEmpty())
        assertTrue(answer.requestId!!.isNotBlank())

        val history = backend.assistant.history().value()
        assertEquals(1, history.items.size)
        assertEquals("ما حكم من نسي الصيام؟", history.items.single().question)
    }

    @Test
    fun `an empty question is refused`() = runBlocking {
        backend.signInAs(ahmed.id)
        assertEquals("validation_failed", backend.assistant.ask("   ").errorCode())
        assertEquals(0, backend.assistant.history().value().items.size)
    }
}
