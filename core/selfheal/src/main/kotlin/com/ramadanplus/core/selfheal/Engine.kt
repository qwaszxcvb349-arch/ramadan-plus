package com.ramadanplus.core.selfheal

/**
 * The loop: a report comes in, one incident comes out, and the incident is carried forward one
 * stage per tick until it is either verified fixed or escalated to a developer.
 *
 * Ported from ARTEMIS (`artemis/core/engine.py`, `submit_task` / `execute_task`, plus the stepped
 * job model in `artemis/core/jobs.py`). ARTEMIS split a task into two calls because a serverless
 * function has thirty seconds; this split exists for the phone's own reason: a repair may happen
 * while the app is being killed, so each stage is small, recorded, and safe to repeat. A tick that
 * starts again after a crash picks the incident up where its status says it is.
 *
 * What the engine will not do: mark an incident FIXED without its verification action passing, or
 * mark one FIXED and leave it closed when the same crash arrives again.
 */
class SelfHealEngine(
    private val store: IncidentStore,
    private val playbooks: PlaybookRegistry,
    private val executor: HealExecutor,
    private val monitor: HealMonitor? = null,
    private val tracer: Tracer = Tracer(),
    private val clock: () -> Long = System::currentTimeMillis,
) {

    data class Tick(
        val fingerprint: String,
        val stage: String,
        val status: IncidentStatus,
        val detail: String,
    )

    /** Records a failure and returns the incident it belongs to. */
    fun ingest(report: CrashReport): Incident {
        val fingerprint = Fingerprint.of(report)
        val existing = store.get(fingerprint)
        val incident = if (existing == null) {
            Incident(
                fingerprint = fingerprint,
                status = IncidentStatus.OPEN,
                count = 1,
                firstSeen = report.at,
                lastSeen = report.at,
                sample = report,
            )
        } else {
            existing.count += 1
            existing.lastSeen = report.at
            if (existing.status == IncidentStatus.FIXED) {
                // A crash that comes back after a verified repair is not a fixed bug. Reopen it and
                // say so, because the alternative is a green "fixed" line over a live defect.
                existing.status = IncidentStatus.OPEN
                existing.note = "recurred after a verified fix (${existing.count} reports)"
                monitor?.recordError("self-heal", "recurrence of ${fingerprint.take(8)} after ${existing.playbookId} was verified")
            }
            existing
        }
        store.put(incident)
        monitor?.recordError(
            report.exceptionType.substringAfterLast('.'),
            "${fingerprint.take(8)} ${Fingerprint.normaliseMessage(report.message)}",
        )
        return incident
    }

    /** Advances the oldest unfinished incident by one stage. Null when there is nothing to do. */
    fun tick(permissions: HealPermissions, confirmed: Boolean = false): Tick? {
        val incident = store.all().firstOrNull {
            !it.isTerminal() && (confirmed || !it.needsConfirmation)
        } ?: return null

        val traceId = tracer.start("self-heal ${incident.fingerprint.take(8)} (${incident.status})")
        val tick = when (incident.status) {
            IncidentStatus.OPEN -> triage(incident)
            IncidentStatus.TRIAGED -> repair(incident, permissions, confirmed, traceId)
            IncidentStatus.VERIFYING -> verify(incident, permissions, traceId)
            else -> null
        }
        if (tick != null) {
            tracer.record(traceId, "stage_end", mapOf("stage" to tick.stage, "status" to tick.status.name, "detail" to tick.detail))
            tracer.end(traceId, tick.status.name)
        }
        return tick
    }

    /** Ticks until nothing is left or [maxSteps] is reached, so one call cannot loop forever. */
    fun drain(
        permissions: HealPermissions,
        maxSteps: Int = 12,
        confirmed: Boolean = false,
    ): List<Tick> {
        val ticks = mutableListOf<Tick>()
        while (ticks.size < maxSteps) {
            val tick = tick(permissions, confirmed) ?: break
            ticks.add(tick)
        }
        return ticks
    }

    fun incidents(): List<Incident> = store.all()

    fun incident(fingerprint: String): Incident? = store.get(fingerprint)

    private fun triage(incident: Incident): Tick {
        val playbook = playbooks.match(incident.sample)
        if (playbook == null) {
            return escalate(
                incident,
                "no playbook matches ${incident.sample.exceptionType}: ${Fingerprint.normaliseMessage(incident.sample.message)}",
            )
        }
        incident.playbookId = playbook.id
        incident.status = IncidentStatus.TRIAGED
        incident.note = "matched ${playbook.id}"
        store.put(incident)
        return Tick(incident.fingerprint, "triage", incident.status, incident.note)
    }

    private fun repair(
        incident: Incident,
        permissions: HealPermissions,
        confirmed: Boolean,
        traceId: String,
    ): Tick {
        val playbook = incident.playbookId?.let { playbooks.byId(it) }
            ?: return escalate(incident, "playbook '${incident.playbookId}' is no longer registered")

        val actions = try {
            playbook.plan(incident)
        } catch (failure: Exception) {
            return escalate(incident, "the playbook could not build a plan: ${failure.message}")
        }
        if (actions.isEmpty()) return escalate(incident, "playbook ${playbook.id} produced an empty plan")

        for (action in actions) {
            val done = try {
                executor.execute(action, permissions, traceId, confirmed)
            } catch (waiting: HealError.ConfirmationRequired) {
                incident.needsConfirmation = true
                incident.note = "waiting for confirmation of ${action.name}"
                store.put(incident)
                return Tick(incident.fingerprint, "repair", incident.status, incident.note)
            } catch (refused: HealError) {
                return escalate(incident, "the repair was refused: ${refused.code} ${refused.message}")
            }
            if (done.status != ActionStatus.DONE) {
                return escalate(incident, "plan step ${action.describe()} failed: ${done.error}")
            }
        }

        incident.needsConfirmation = false
        incident.status = IncidentStatus.VERIFYING
        incident.note = "plan ran: ${actions.joinToString { it.describe() }}"
        store.put(incident)
        return Tick(incident.fingerprint, "repair", incident.status, incident.note)
    }

    private fun verify(
        incident: Incident,
        permissions: HealPermissions,
        traceId: String,
    ): Tick {
        val playbook = incident.playbookId?.let { playbooks.byId(it) }
            ?: return escalate(incident, "playbook '${incident.playbookId}' is no longer registered")

        val actions = try {
            playbook.verify(incident)
        } catch (failure: Exception) {
            return escalate(incident, "the playbook could not build a verification: ${failure.message}")
        }
        if (actions.isEmpty()) return escalate(incident, "playbook ${playbook.id} has no verification")

        val evidence = mutableListOf<String>()
        for (action in actions) {
            val done = try {
                executor.execute(action, permissions, traceId, confirmed = true)
            } catch (refused: HealError) {
                return escalate(incident, "the verification could not run: ${refused.code} ${refused.message}")
            }
            if (done.status != ActionStatus.DONE) {
                return escalate(incident, "verification ${action.name} failed: ${done.error}")
            }
            evidence.add(done.result ?: action.name)
        }

        incident.status = IncidentStatus.FIXED
        incident.note = "verified: ${evidence.joinToString("; ")}"
        store.put(incident)
        monitor?.recordFix(
            "fixed ${incident.fingerprint.take(8)} with ${playbook.id} (${incident.sample.exceptionType}); ${incident.note}",
        )
        return Tick(incident.fingerprint, "verify", incident.status, incident.note)
    }

    private fun escalate(incident: Incident, reason: String): Tick {
        incident.status = IncidentStatus.ESCALATED
        incident.note = reason
        incident.needsConfirmation = false
        store.put(incident)
        monitor?.recordError("self-heal", "escalated ${incident.fingerprint.take(8)}: $reason")
        return Tick(incident.fingerprint, "escalate", incident.status, reason)
    }
}

/**
 * Builds the layer the app runs, so the wiring in `:app` is a call rather than a page of
 * construction. Everything the engine can do is registered here; nothing outside this list is
 * reachable from a playbook.
 */
object RamadanSelfHeal {

    fun build(
        notification: NotificationSurface,
        cache: CacheSurface,
        store: IncidentStore = InMemoryIncidentStore(),
        monitor: HealMonitor = HealMonitor(),
        tracer: Tracer = Tracer(),
        clock: () -> Long = System::currentTimeMillis,
    ): SelfHealEngine {
        val registry = HealActionRegistry()
        RamadanPlaybooks.registerNotificationActions(registry, notification)
        RamadanPlaybooks.registerCacheActions(registry, cache)
        val playbooks = PlaybookRegistry(
            listOf(
                RamadanPlaybooks.notificationChannelMissing(notification),
                RamadanPlaybooks.cacheUnreadable(cache),
            ),
        )
        return SelfHealEngine(
            store = store,
            playbooks = playbooks,
            executor = HealExecutor(registry, tracer, monitor),
            monitor = monitor,
            tracer = tracer,
            clock = clock,
        )
    }
}
