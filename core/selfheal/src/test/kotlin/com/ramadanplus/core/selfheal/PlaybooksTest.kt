package com.ramadanplus.core.selfheal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybooksTest {

    private val surface = RecordingNotificationSurface()
    private val cache = RecordingCacheSurface()

    @Test
    fun `the channel is read out of the two messages Android really produces`() {
        assertEquals("adhan", RamadanPlaybooks.channelFrom("No Channel found for pkg com.ramadanplus, channelId=adhan"))
        assertEquals("adhan_silent", RamadanPlaybooks.channelFrom("No Channel found for pkg com.ramadanplus, channel 'adhan_silent'"))
        assertNull(RamadanPlaybooks.channelFrom("something else entirely"))
    }

    @Test
    fun `the notification playbook only claims the crash it can actually repair`() {
        val playbook = RamadanPlaybooks.notificationChannelMissing(surface)
        assertTrue(playbook.matches(crash()))
        assertFalse(playbook.matches(crash(type = "java.lang.NullPointerException", message = "No Channel found")))
        assertFalse(playbook.matches(crash(message = "notification not allowed")))
    }

    @Test
    fun `the cache playbook stays inside this app`() {
        val playbook = RamadanPlaybooks.cacheUnreadable(cache)
        val inside = crash(type = "com.google.gson.JsonSyntaxException", message = "Unexpected end of input", frame = "com.ramadanplus.data.json.Json.parse(Json.kt:31)")
        val outside = crash(type = "com.google.gson.JsonSyntaxException", message = "Unexpected end of input", frame = "com.other.library.Parse.run(Parse.kt:31)")
        assertTrue(playbook.matches(inside))
        assertFalse("a library's crash is not this app's cache to clear", playbook.matches(outside))
    }

    @Test
    fun `the first registered playbook wins`() {
        val registry = PlaybookRegistry(
            listOf(
                RamadanPlaybooks.notificationChannelMissing(surface),
                RamadanPlaybooks.cacheUnreadable(cache),
            ),
        )
        assertEquals(RamadanPlaybooks.NOTIFICATION_CHANNEL_MISSING, registry.match(crash())?.id)
        assertNull(registry.match(crash(type = "java.lang.OutOfMemoryError", message = "failed to allocate")))
    }

    @Test
    fun `a crash naming no channel still matches, and its plan fails instead of guessing one`() {
        val playbook = RamadanPlaybooks.notificationChannelMissing(surface)
        val incident = Incident("f", IncidentStatus.OPEN, 1, 1L, 1L, crash(message = "No Channel found for pkg com.ramadanplus"))
        assertTrue(playbook.matches(incident.sample))
        val plan = playbook.plan(incident)
        assertEquals(1, plan.size)
        assertTrue("no channel id may be invented", plan[0].params.isEmpty())
    }
}
