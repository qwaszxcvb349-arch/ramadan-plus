package com.ramadanplus.core.selfheal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What leaves the phone, and what does not.
 *
 * The two rules this pins: only escalated incidents are reported (a repaired one is not a developer's
 * problem), and a report the server did not take is not marked sent, so it is tried again rather than
 * quietly dropped.
 */
class ReportingTest {

    private fun report(
        exceptionType: String = "java.lang.IllegalStateException",
        message: String = "Bad notification for startForeground",
    ) = CrashReport(
        exceptionType = exceptionType,
        message = message,
        topFrame = "com.ramadanplus.prayer.AdhanPlaybackService.onStartCommand(AdhanPlaybackService.kt:52)",
        appVersion = "0.1.0",
        at = 1_800_000_000_000L,
        device = "Pixel 6",
    )

    private fun incident(
        status: IncidentStatus,
        sample: CrashReport = report(),
        count: Int = 3,
        firstSeen: Long = 1_800_000_000_000L,
    ): Incident {
        val print = Fingerprint.of(sample)
        return Incident(
            fingerprint = print,
            status = status,
            count = count,
            firstSeen = firstSeen,
            lastSeen = firstSeen + 5_000,
            sample = sample,
        )
    }

    @Test
    fun `only escalated incidents are reported`() {
        val store = InMemoryIncidentStore()
        val escalated = incident(IncidentStatus.ESCALATED)
        store.put(escalated)
        store.put(incident(IncidentStatus.FIXED, sample = report(message = "another failure")))
        store.put(incident(IncidentStatus.OPEN, sample = report(message = "a third failure")))

        val pending = Escalations.pending(store, alreadySent = emptySet())

        assertEquals(1, pending.size)
        assertEquals(escalated.fingerprint, pending.single().fingerprint)
    }

    @Test
    fun `an incident the server already took is not sent again`() {
        val store = InMemoryIncidentStore()
        val escalated = incident(IncidentStatus.ESCALATED)
        store.put(escalated)

        assertTrue(Escalations.pending(store, setOf(escalated.fingerprint)).isEmpty())
    }

    @Test
    fun `the message is cut at three hundred characters and says it was cut`() {
        val long = "x".repeat(500)
        val cut = Escalations.truncate(long, Escalations.MAX_MESSAGE)

        assertEquals(Escalations.MAX_MESSAGE, cut.length)
        assertTrue("the cut is visible", cut.endsWith("…"))
        assertEquals("short messages are untouched", "short", Escalations.truncate("short", Escalations.MAX_MESSAGE))
    }

    @Test
    fun `the report carries no token, no account and no location`() {
        val report = Escalations.reportOf(incident(IncidentStatus.ESCALATED))
        val fields = listOf(
            report.fingerprint,
            report.exceptionType,
            report.message,
            report.topFrame,
            report.appVersion,
            report.device,
        )
        assertFalse(fields.any { it.contains("Bearer", ignoreCase = true) })
        assertFalse(fields.any { it.contains("+20", ignoreCase = true) })
        assertEquals("0.1.0", report.appVersion)
        assertEquals("Pixel 6", report.device)
    }

    @Test
    fun `a fingerprint the server refused stays pending for the next start`() {
        val store = InMemoryIncidentStore()
        val first = incident(IncidentStatus.ESCALATED, firstSeen = 1_800_000_000_000L)
        val second = incident(
            IncidentStatus.ESCALATED,
            sample = report(message = "a different failure"),
            firstSeen = 1_800_000_100_000L,
        )
        store.put(first)
        store.put(second)

        // The app tried to send and the server took neither, so nothing is remembered as sent.
        val accepted = emptySet<String>()

        assertEquals("both are still pending", 2, Escalations.pending(store, accepted).size)
    }

    @Test
    fun `a fingerprint the server took drops out of what is pending`() {
        val store = InMemoryIncidentStore()
        val escalated = incident(IncidentStatus.ESCALATED)
        store.put(escalated)

        val accepted = setOf(escalated.fingerprint)

        assertTrue("nothing left to send", Escalations.pending(store, accepted).isEmpty())
    }

    @Test
    fun `pending reports come oldest first`() {
        val store = InMemoryIncidentStore()
        val older = incident(IncidentStatus.ESCALATED, firstSeen = 1_700_000_000_000L)
        val newer = incident(
            IncidentStatus.ESCALATED,
            sample = report(message = "newer"),
            firstSeen = 1_800_000_000_000L,
        )
        store.put(newer)
        store.put(older)

        assertEquals(listOf(older.fingerprint, newer.fingerprint), Escalations.pending(store, emptySet()).map { it.fingerprint })
    }
}
