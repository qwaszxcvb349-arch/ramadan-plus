package com.ramadanplus.selfheal

import com.ramadanplus.core.selfheal.CrashReport
import com.ramadanplus.core.selfheal.Fingerprint
import com.ramadanplus.core.selfheal.Incident
import com.ramadanplus.core.selfheal.IncidentReport
import com.ramadanplus.core.selfheal.IncidentStatus
import com.ramadanplus.core.selfheal.InMemoryIncidentStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The drain, as the app runs it.
 *
 * The case worth having is the failure one: a phone that cannot reach the server must keep its
 * reports and try again, not mark them sent because it tried.
 */
class SelfHealReportsTest {

    private fun sample(message: String = "Bad notification for startForeground") = CrashReport(
        exceptionType = "android.app.RemoteServiceException",
        message = message,
        topFrame = "com.ramadanplus.prayer.AdhanPlaybackService.onStartCommand(AdhanPlaybackService.kt:52)",
        appVersion = "0.1.0",
        at = 1_800_000_000_000L,
        device = "Pixel 6",
    )

    private fun incident(status: IncidentStatus, message: String, firstSeen: Long) =
        Incident(
            fingerprint = Fingerprint.of(sample(message)),
            status = status,
            count = 1,
            firstSeen = firstSeen,
            lastSeen = firstSeen,
            sample = sample(message),
        )

    @Test
    fun `an escalated incident is sent once and remembered`() = runBlocking {
        val store = InMemoryIncidentStore()
        val escalated = incident(IncidentStatus.ESCALATED, "crash one", 1_800_000_000_000L)
        store.put(escalated)
        val sent = mutableListOf<IncidentReport>()

        val accepted = SelfHealReports.drain(store, emptySet()) { report ->
            sent += report
            true
        }

        assertEquals(1, sent.size)
        assertEquals(setOf(escalated.fingerprint), accepted)

        val second = SelfHealReports.drain(store, accepted) { report ->
            sent += report
            true
        }
        assertEquals("the second start sends nothing", 1, sent.size)
        assertEquals(accepted, second)
    }

    @Test
    fun `a report the server refused is not remembered, so the next start retries`() = runBlocking {
        val store = InMemoryIncidentStore()
        val escalated = incident(IncidentStatus.ESCALATED, "crash one", 1_800_000_000_000L)
        store.put(escalated)

        val accepted = SelfHealReports.drain(store, emptySet()) { false }

        assertTrue("nothing is marked sent", accepted.isEmpty())
        assertTrue(
            "and it is still there to try again",
            com.ramadanplus.core.selfheal.Escalations.pending(store, accepted).isNotEmpty(),
        )
    }

    @Test
    fun `a repair the layer managed itself is never reported`() = runBlocking {
        val store = InMemoryIncidentStore()
        store.put(incident(IncidentStatus.FIXED, "fixed one", 1_800_000_000_000L))
        store.put(incident(IncidentStatus.OPEN, "open one", 1_800_000_000_100L))

        val sent = mutableListOf<IncidentReport>()
        val accepted = SelfHealReports.drain(store, emptySet()) { report ->
            sent += report
            true
        }

        assertTrue("only escalated incidents travel", sent.isEmpty())
        assertTrue(accepted.isEmpty())
    }

    @Test
    fun `a sink that throws is a refusal, not a crash`() = runBlocking {
        val store = InMemoryIncidentStore()
        store.put(incident(IncidentStatus.ESCALATED, "crash one", 1_800_000_000_000L))

        val accepted = SelfHealReports.drain(store, emptySet()) { throw IllegalStateException("boom") }

        assertTrue(accepted.isEmpty())
    }
}
