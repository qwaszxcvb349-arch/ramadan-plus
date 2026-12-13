package com.ramadanplus.notifications

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The push port, the signature and the intake gate, tested as rules rather than as wiring.
 *
 * What matters here is honesty: with no channel the app must say so and must not touch the network,
 * and a payload that is forged, malformed or switched off must not become a notification. Every test
 * below fails if the code starts claiming something it did not do.
 */
class PushDeliveryTest {

    private class FakePrefs : NotificationPrefs {
        val values = mutableMapOf<String, Boolean>()
        override fun getBoolean(key: String, fallback: Boolean): Boolean = values[key] ?: fallback
        override fun setBoolean(key: String, value: Boolean) {
            values[key] = value
        }
    }

    private val secret = "test-secret-not-the-real-one"

    private fun signed(
        kind: NotificationKind = NotificationKind.Gifts,
        title: String = "وصلتك هدية",
        body: String = "من صديق تجريبي",
        sentAt: Long = 1_766_000_000L,
    ): String {
        val unsigned = PushMessage(kind, title, body, sentAt, signature = "")
        val signature = PushSigning.sign(secret, unsigned)
        return """{"v":1,"kind":"${kind.key}","title":"$title","body":"$body","sent_at":$sentAt,"sig":"$signature"}"""
    }

    @Test
    fun `with no channel the port says there is none and never calls the server`() = runBlocking {
        val port = NoChannelPushDelivery()
        var called = false
        val registrar = PushRegistrar { _, _ ->
            called = true
            PushRegisterOutcome.Accepted
        }

        val registration = port.register("device-1", registrar)

        assertEquals(PushChannel.None, port.channel)
        assertFalse("a channel of None must not report itself configured", port.channel.configured)
        assertEquals(PushRegistration.NoChannel, registration)
        assertFalse("register() reached the network with no channel to register", called)
        val address = port.address()
        assertTrue(address is PushAddressResult.Unavailable)
        assertEquals(
            NoChannelPushDelivery.DEFAULT_REASON_AR,
            (address as PushAddressResult.Unavailable).reasonAr,
        )
    }

    @Test
    fun `the reason says what is missing, in Arabic, not an error code`() {
        val reason = NoChannelPushDelivery.DEFAULT_REASON_AR
        assertTrue(reason.contains("قناة إشعارات"))
        assertTrue(reason.contains("مقفول"))
        assertFalse("a code is not an explanation", reason.contains("NO_CHANNEL"))
    }

    @Test
    fun `an address cannot exist on a channel that does not exist`() {
        val refused = runCatching { PushAddress(PushChannel.None, "whatever") }
        assertTrue("an address on None is a contradiction", refused.isFailure)
        val blank = runCatching { PushAddress(PushChannel.Fcm, "  ") }
        assertTrue("an empty address cannot be registered", blank.isFailure)
    }

    @Test
    fun `the address is masked wherever it is printed`() {
        val token = "fcm-token-value-1234"
        val address = PushAddress(PushChannel.Fcm, token)
        assertEquals("…1234", address.masked())
        assertFalse("the whole address must never be printed", address.masked().contains(token))
    }

    @Test
    fun `hmac matches the published RFC 4231 vector`() {
        // Test case 1: key = 20 bytes of 0x0b, data = "Hi There".
        assertEquals(
            "b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7",
            PushSigning.hmacHex("\u000b".repeat(20), "Hi There"),
        )
    }

    @Test
    fun `a signed payload verifies and one edited character does not`() {
        val payload = signed()
        val parsed = parsePushMessage(payload) as PushParse.Ok
        assertTrue(PushSigning.verify(secret, parsed.message))

        val edited = parsed.message.copy(body = "من صديق تجريبي ")
        assertFalse("a space added to the body must break the signature", PushSigning.verify(secret, edited))
        assertFalse(
            "a different secret must not verify",
            PushSigning.verify("another-secret", parsed.message),
        )
    }

    @Test
    fun `the version is inside the signature`() {
        val message = PushMessage(NotificationKind.Gifts, "عنوان", "نص", 1_766_000_000L, "")
        val v1 = PushSigning.canonical(message)
        assertTrue(v1.startsWith("v1\n"))
        assertEquals("v1\ngifts\n1766000000\nعنوان\nنص", v1)
    }

    @Test
    fun `a payload that is not signed at all is rejected before anything is drawn`() {
        val intake = PushIntake(secret, NotificationSettingsStore(FakePrefs()), PushChannel.Fcm)

        val cases = mapOf(
            "not json" to "hello",
            """{"v":2,"kind":"gifts","title":"x","body":"y","sent_at":1,"sig":"${"0".repeat(64)}"}""" to "v",
            """{"v":1,"kind":"nonsense","title":"x","body":"y","sent_at":1,"sig":"${"0".repeat(64)}"}""" to "nonsense",
            """{"v":1,"kind":"gifts","title":"x","body":"y","sent_at":1}""" to "sig",
            """{"v":1,"kind":"gifts","title":"x","body":"y","sent_at":1,"sig":"abc"}""" to "sig",
        )
        cases.forEach { (payload, why) ->
            val outcome = intake.accept(payload)
            assertTrue("payload $why should be dropped, got $outcome", outcome is PushOutcome.Drop)
        }
    }

    @Test
    fun `a forged payload is dropped even when it parses`() {
        val intake = PushIntake(secret, NotificationSettingsStore(FakePrefs()), PushChannel.Fcm)
        val forged = """{"v":1,"kind":"gifts","title":"وصلتك هدية","body":"من صديق","sent_at":1766000000,"sig":"${"a".repeat(64)}"}"""

        val outcome = intake.accept(forged)

        assertTrue(outcome is PushOutcome.Drop)
        assertTrue((outcome as PushOutcome.Drop).reasonAr.contains("توقيع"))
    }

    @Test
    fun `a real payload becomes a notification when its kind is on`() {
        val intake = PushIntake(secret, NotificationSettingsStore(FakePrefs()), PushChannel.Fcm)

        val outcome = intake.accept(signed())

        assertTrue("expected Show, got $outcome", outcome is PushOutcome.Show)
        assertEquals(NotificationKind.Gifts, (outcome as PushOutcome.Show).message.kind)
    }

    @Test
    fun `turning a kind off stops exactly that kind`() {
        val prefs = FakePrefs()
        val settings = NotificationSettingsStore(prefs)
        val intake = PushIntake(secret, settings, PushChannel.Fcm)

        settings.set(NotificationKind.Gifts, false)

        assertTrue(intake.accept(signed(kind = NotificationKind.Gifts)) is PushOutcome.Drop)
        assertTrue(intake.accept(signed(kind = NotificationKind.GroupReminders)) is PushOutcome.Show)
    }

    @Test
    fun `nothing is accepted while the build has no channel`() {
        val intake = PushIntake(secret, NotificationSettingsStore(FakePrefs()), PushChannel.None)

        val outcome = intake.accept(signed())

        assertTrue("a phone with no channel cannot receive", outcome is PushOutcome.Drop)
    }

    @Test
    fun `the kinds that need push become deliverable the moment a channel exists`() {
        assertFalse(NotificationKind.Gifts.deliverable(PushChannel.None))
        assertFalse(NotificationKind.GroupReminders.deliverable(PushChannel.None))
        assertTrue(NotificationKind.Gifts.deliverable(PushChannel.Fcm))
        assertTrue(NotificationKind.GroupReminders.deliverable(PushChannel.Ntfy))

        // The local kinds never depend on a channel, so they stay deliverable on a phone with none.
        assertTrue(NotificationKind.Prayer.deliverable(PushChannel.None))
        assertTrue(NotificationKind.Adhkar.deliverable(PushChannel.None))
        assertFalse(NotificationKind.Prayer.needsPush)
    }
}
