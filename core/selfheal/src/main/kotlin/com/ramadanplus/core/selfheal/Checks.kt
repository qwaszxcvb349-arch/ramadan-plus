package com.ramadanplus.core.selfheal

/**
 * The doctor: checks that report, and never throw.
 *
 * Ported from ARTEMIS (`artemis/diagnostics/checks.py`). The rule that file was written around is
 * the one that matters on a phone: a failing check is a result, never an exception. If the check
 * itself is broken, that is reported as an ERROR against the check's own name, because a check that
 * has stopped being able to fail is worse than no check - it looks like health.
 */
enum class CheckLevel { OK, WARN, ERROR }

data class CheckResult(
    val name: String,
    val level: CheckLevel,
    val detail: String,
    /** What a person (or a repair) would do about it. Empty when the check is OK. */
    val fix: String = "",
)

interface HealthCheck {
    val name: String
    fun run(): CheckResult
}

class HealthReport(val results: List<CheckResult>) {

    val counts: Map<CheckLevel, Int> = CheckLevel.entries.associateWith { level ->
        results.count { it.level == level }
    }

    val healthy: Boolean get() = (counts[CheckLevel.ERROR] ?: 0) == 0

    fun worst(): CheckResult? =
        results.maxByOrNull { it.level.ordinal }
}

class HealthRunner(private val checks: List<HealthCheck>) {

    fun run(): HealthReport = HealthReport(
        checks.map { check ->
            try {
                check.run()
            } catch (failure: Exception) {
                CheckResult(
                    check.name,
                    CheckLevel.ERROR,
                    "the check threw ${failure.javaClass.simpleName}: ${failure.message}",
                    "fix the check before trusting its silence",
                )
            }
        },
    )
}

/**
 * How far the phone's clock is from the server's.
 *
 * Every prayer time in this app is computed from the device clock, so a clock minutes off moves
 * every prayer by the same amount and nothing in the app looks broken while it happens. A skew
 * under the tolerance is noise from the measurement itself; over it, the times are wrong and the
 * user has to be told rather than quietly given the wrong minute for Fajr.
 */
class ClockSkewCheck(
    private val skewMillis: () -> Long?,
    private val toleranceMillis: Long = 5 * 60_000L,
) : HealthCheck {

    override val name: String = "clock-skew"

    override fun run(): CheckResult {
        val skew = skewMillis()
            ?: return CheckResult(name, CheckLevel.WARN, "the server's time has not been read yet, so skew is unknown")
        val minutes = skew / 60_000L
        return if (kotlin.math.abs(skew) <= toleranceMillis) {
            CheckResult(name, CheckLevel.OK, "the device clock is within ${toleranceMillis / 60_000L} min of the server (${minutes} min)")
        } else {
            CheckResult(
                name,
                CheckLevel.ERROR,
                "the device clock is ${minutes} min away from the server, so every prayer time is off by that much",
                "ask the phone to re-sync its time (Settings > System > Date and time > automatic)",
            )
        }
    }
}

/** The layer's own failure count, so a repair that keeps failing is visible rather than silent. */
class MonitorCheck(
    private val monitor: HealMonitor,
    private val warnAt: Int = 5,
    private val errorAt: Int = 20,
) : HealthCheck {

    override val name: String = "self-heal-errors"

    override fun run(): CheckResult {
        val errors = monitor.errorCount()
        val fixes = monitor.fixCount()
        val level = when {
            errors >= errorAt -> CheckLevel.ERROR
            errors >= warnAt -> CheckLevel.WARN
            else -> CheckLevel.OK
        }
        val last = monitor.errors(1).firstOrNull()?.let { " last: ${it.kind} ${it.detail}" } ?: ""
        return CheckResult(
            name,
            level,
            "$errors recorded error(s), $fixes verified fix(es).$last",
            if (level == CheckLevel.OK) "" else "read the error log in the about screen before trusting the app's own repairs",
        )
    }
}

/** Incidents nobody has closed: a defect the layer has no safe repair for is waiting for a person. */
class IncidentBacklogCheck(
    private val store: IncidentStore,
    private val warnAt: Int = 3,
) : HealthCheck {

    override val name: String = "incident-backlog"

    override fun run(): CheckResult {
        val escalated = store.all().count { it.status == IncidentStatus.ESCALATED }
        val open = store.all().count { !it.isTerminal() }
        return CheckResult(
            name,
            if (escalated >= warnAt) CheckLevel.WARN else CheckLevel.OK,
            "$open open incident(s), $escalated escalated and waiting for a developer",
            if (escalated >= warnAt) "collect the escalated incidents and hand them to a developer task" else "",
        )
    }
}
