package com.ramadanplus.core.selfheal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A crash handler runs while the process is dying, so what it writes has to survive that process
 * and be readable by the next one. These tests kill the store by throwing it away and reading the
 * file back, which is the closest a JVM test gets to the real thing.
 */
class IncidentPersistenceTest {

    @Test
    fun `an incident survives being written and read back`() {
        val incident = Incident(
            fingerprint = "0123456789abcdef",
            status = IncidentStatus.ESCALATED,
            count = 4,
            firstSeen = 1_000L,
            lastSeen = 9_000L,
            sample = crash(at = 1_000L).copy(device = "OPPO CPH / API 34"),
            playbookId = RamadanPlaybooks.NOTIFICATION_CHANNEL_MISSING,
            note = "waiting for a developer",
            needsConfirmation = true,
        )
        val decoded = IncidentCodec.decode(IncidentCodec.encode(incident))
        assertEquals(incident, decoded)
    }

    @Test
    fun `a message with a newline or the field separator still round-trips`() {
        val nasty = crash(message = "first line\nsecond line\u001fwith a separator")
        val incident = Incident("f", IncidentStatus.OPEN, 1, 1L, 1L, nasty)
        val decoded = IncidentCodec.decode(IncidentCodec.encode(incident))!!
        assertEquals(nasty.message, decoded.sample.message)
    }

    @Test
    fun `a line this version cannot read is dropped, not thrown`() {
        assertNull(IncidentCodec.decode("not an incident"))
        assertNull(IncidentCodec.decode("a\u001fbogus-status"))
    }

    @Test
    fun `a store reloaded from the same file still knows the incident`() {
        val file = File.createTempFile("incidents", ".tsv")
        file.delete()
        try {
            val first = FileIncidentStore(file)
            val incident = first.let {
                val created = it.get("x") ?: Incident("x", IncidentStatus.OPEN, 1, 10L, 10L, crash())
                it.put(created)
                created
            }
            first.put(incident.apply { status = IncidentStatus.FIXED; note = "verified: channel 'adhan' present" })

            val second = FileIncidentStore(file)
            val reloaded = second.get("x")!!
            assertEquals(IncidentStatus.FIXED, reloaded.status)
            assertTrue(reloaded.note.startsWith("verified"))
        } finally {
            file.delete()
        }
    }

    @Test
    fun `an incident written by the handler is on disk before the process dies`() {
        val file = File.createTempFile("incidents", ".tsv")
        file.delete()
        try {
            val store = FileIncidentStore(file)
            store.put(Incident("dead", IncidentStatus.OPEN, 1, 1L, 1L, crash()))
            assertTrue("the file must exist the moment put returns", file.exists())
            assertTrue(file.readText().contains("dead"))
        } finally {
            file.delete()
        }
    }
}
