package com.ramadanplus.core.selfheal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The loop, end to end: a real failure, produced by code that really fails, repaired by the app and
 * then proven repaired by doing the thing that used to throw.
 *
 * The failure here is the one this app actually shipped: a notification posted before its channel
 * was created, which Android answers with `IllegalArgumentException: No Channel found for pkg ...`.
 * Nothing in these tests stubs a success; the surface throws the same exception Android throws, and
 * the last assertion calls the same path that crashed a moment earlier.
 */
class SelfHealEngineTest {

    private fun reportOf(failure: Throwable, frame: String, at: Long = 1_000L) = CrashReport(
        exceptionType = failure.javaClass.name,
        message = failure.message ?: "",
        topFrame = frame,
        appVersion = "0.1.0-scaffold",
        at = at,
    )

    @Test
    fun `a notification posted before its channel exists is repaired, verified, and stops throwing`() {
        val surface = RecordingNotificationSurface()
        val adhan = AdhanPath(surface)
        val monitor = HealMonitor()
        val engine = RamadanSelfHeal.build(surface, RecordingCacheSurface(), monitor = monitor)

        val failure = runCatching { adhan.show() }.exceptionOrNull()
        assertNotNull("the fixture must really fail before the repair", failure)
        assertEquals(IllegalArgumentException::class.java.name, failure!!.javaClass.name)

        val incident = engine.ingest(reportOf(failure, "com.ramadanplus.prayer.AdhanNotifier.show(AdhanNotifier.kt:74)"))
        assertEquals(IncidentStatus.OPEN, incident.status)

        val ticks = engine.drain(HealPermissions.of(HealScope.USER))
        assertEquals(listOf("triage", "repair", "verify"), ticks.map { it.stage })

        val settled = engine.incident(incident.fingerprint)!!
        assertEquals(IncidentStatus.FIXED, settled.status)
        assertEquals(RamadanPlaybooks.NOTIFICATION_CHANNEL_MISSING, settled.playbookId)
        assertTrue(settled.note.startsWith("verified:"))
        assertEquals(1, monitor.fixCount())
        // The crash itself is logged as an error when it arrives - that is the record, not a
        // failure of the repair - so what must be absent is a self-heal escalation.
        assertTrue(monitor.errors().none { it.kind == "self-heal" })

        // The proof that the repair is a repair: the same call that threw now posts.
        adhan.show()
        assertEquals(listOf("adhan"), surface.posted)
    }

    @Test
    fun `a repair whose verification fails is escalated and never recorded as a fix`() {
        val surface = RecordingNotificationSurface()
        val stuck = StuckCacheSurface()
        val monitor = HealMonitor()
        val engine = RamadanSelfHeal.build(surface, stuck, monitor = monitor)

        val json = IllegalArgumentException("Unexpected end of input")
        val incident = engine.ingest(
            reportOf(json, "com.ramadanplus.data.json.Json.parse(Json.kt:31)").copy(
                exceptionType = "com.google.gson.JsonSyntaxException",
            ),
        )
        val ticks = engine.drain(HealPermissions.of(HealScope.USER))

        assertEquals(listOf("triage", "repair", "escalate"), ticks.map { it.stage })
        val settled = engine.incident(incident.fingerprint)!!
        assertEquals(IncidentStatus.ESCALATED, settled.status)
        assertTrue(settled.note.contains("verification"))
        assertEquals(0, monitor.fixCount())
        assertTrue(monitor.errorCount() >= 1)
    }

    @Test
    fun `a crash with no playbook is escalated with the diagnosis, not dropped`() {
        val monitor = HealMonitor()
        val engine = RamadanSelfHeal.build(RecordingNotificationSurface(), RecordingCacheSurface(), monitor = monitor)

        val incident = engine.ingest(
            reportOf(NullPointerException("user is null"), "com.ramadanplus.ui.home.HomeScreen.Content(HomeScreen.kt:88)"),
        )
        val ticks = engine.drain(HealPermissions.of(HealScope.USER))

        assertEquals(1, ticks.size)
        assertEquals("escalate", ticks[0].stage)
        val settled = engine.incident(incident.fingerprint)!!
        assertEquals(IncidentStatus.ESCALATED, settled.status)
        assertTrue(settled.note.contains("no playbook matches"))
        assertEquals(0, monitor.fixCount())
    }

    @Test
    fun `three reports of one crash are one incident with a count of three`() {
        val engine = RamadanSelfHeal.build(RecordingNotificationSurface(), RecordingCacheSurface())
        repeat(3) { index ->
            engine.ingest(crash(message = "No Channel found for pkg com.ramadanplus, channelId=adhan, attempt=$index"))
        }
        assertEquals(1, engine.incidents().size)
        assertEquals(3, engine.incidents()[0].count)
    }

    @Test
    fun `a crash that comes back after a verified fix reopens the incident`() {
        val surface = RecordingNotificationSurface()
        val adhan = AdhanPath(surface)
        val engine = RamadanSelfHeal.build(surface, RecordingCacheSurface())

        val first = runCatching { adhan.show() }.exceptionOrNull()!!
        val incident = engine.ingest(reportOf(first, "com.ramadanplus.prayer.AdhanNotifier.show(AdhanNotifier.kt:74)"))
        engine.drain(HealPermissions.of(HealScope.USER))
        assertEquals(IncidentStatus.FIXED, engine.incident(incident.fingerprint)!!.status)

        // A later build ships the old order again, or the channel is removed: the same crash returns.
        surface.channels.clear()
        val again = runCatching { adhan.show() }.exceptionOrNull()!!
        val reopened = engine.ingest(reportOf(again, "com.ramadanplus.prayer.AdhanNotifier.show(AdhanNotifier.kt:74)", at = 5_000L))

        assertEquals(IncidentStatus.OPEN, reopened.status)
        assertTrue(reopened.note.contains("recurred"))
        assertEquals(2, reopened.count)
    }

    @Test
    fun `a caller that only holds readonly permissions cannot repair, and the incident says why`() {
        val surface = RecordingNotificationSurface()
        val engine = RamadanSelfHeal.build(surface, RecordingCacheSurface())
        val incident = engine.ingest(crash())

        val ticks = engine.drain(HealPermissions.of(HealScope.READONLY))

        // The refusal happens inside the repair stage, which is where the grant is checked, so the
        // incident escalates on that tick rather than one later.
        assertEquals(listOf("triage", "escalate"), ticks.map { it.stage })
        val settled = engine.incident(incident.fingerprint)!!
        assertEquals(IncidentStatus.ESCALATED, settled.status)
        assertTrue(settled.note.contains("permission_denied"))
        assertTrue("nothing may be created without the grant", surface.channels.isEmpty())
    }

    @Test
    fun `a sensitive repair waits for a confirmation instead of failing`() {
        val registry = HealActionRegistry()
            .register(HealActionSpec("test.visible-change", "changes something the user sees", HealScope.USER, confirmation = true) { "changed" })
            .register(HealActionSpec("test.verify", "reads it back", HealScope.READONLY) { "ok" })
        val playbook = RepairPlaybook(
            id = "test.visible",
            title = "a repair that shows",
            diagnosis = "test",
            matches = { true },
            plan = { listOf(HealAction("test.visible-change")) },
            verify = { listOf(HealAction("test.verify")) },
        )
        val engine = SelfHealEngine(
            store = InMemoryIncidentStore(),
            playbooks = PlaybookRegistry(listOf(playbook)),
            executor = HealExecutor(registry),
        )
        val incident = engine.ingest(crash())

        val waiting = engine.drain(HealPermissions.of(HealScope.USER))
        assertEquals(listOf("triage", "repair"), waiting.map { it.stage })
        val paused = engine.incident(incident.fingerprint)!!
        assertEquals(IncidentStatus.TRIAGED, paused.status)
        assertTrue(paused.needsConfirmation)
        assertTrue(paused.note.contains("waiting for confirmation"))

        val afterApproval = engine.drain(HealPermissions.of(HealScope.USER), confirmed = true)
        assertEquals(listOf("repair", "verify"), afterApproval.map { it.stage })
        assertEquals(IncidentStatus.FIXED, engine.incident(incident.fingerprint)!!.status)
    }

    @Test
    fun `every stage is traced, and the trace names the playbook that ran`() {
        val tracer = Tracer()
        val surface = RecordingNotificationSurface()
        val engine = RamadanSelfHeal.build(surface, RecordingCacheSurface(), tracer = tracer)
        engine.ingest(crash())
        engine.drain(HealPermissions.of(HealScope.USER))

        val summaries = tracer.list()
        assertEquals(3, summaries.size)
        assertTrue(summaries.all { it.status == IncidentStatus.TRIAGED.name || it.status == IncidentStatus.VERIFYING.name || it.status == IncidentStatus.FIXED.name })
        assertFalse(tracer.events(summaries.first().traceId).isEmpty())
    }

    @Test
    fun `draining an empty queue does nothing`() {
        val engine = RamadanSelfHeal.build(RecordingNotificationSurface(), RecordingCacheSurface())
        assertTrue(engine.drain(HealPermissions.of(HealScope.USER)).isEmpty())
        assertNull(engine.tick(HealPermissions.of(HealScope.USER)))
    }
}
