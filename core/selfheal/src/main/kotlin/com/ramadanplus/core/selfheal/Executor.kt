package com.ramadanplus.core.selfheal

/**
 * The one gate every repair passes through.
 *
 * Ported from ARTEMIS (`artemis/core/executor.py`). That file's gauntlet was: registry lookup ->
 * permission check -> confirmation gate -> lock -> handler -> trace + audit. The lock is gone here
 * (the app has no devices to serialise) and the audit log became the [HealMonitor], but the order
 * and the two rules that mattered are kept:
 *
 * 1. An unknown action name fails before anything runs.
 * 2. A failure is retried exactly once, and only when the action is replay-safe and the failure
 *    looks transient (a timeout, a dropped connection, a 5xx). A retry that succeeds is recorded as
 *    a fix; a failure that survives is recorded as an error. Neither is silent.
 *
 * The retry has no sleep: on a phone, blocking a background thread for a second to be polite is
 * worse than trying again immediately. The backoff that matters for network calls lives in the
 * transport, not here.
 */
class HealExecutor(
    private val registry: HealActionRegistry,
    private val tracer: Tracer? = null,
    private val monitor: HealMonitor? = null,
) {

    fun execute(
        action: HealAction,
        permissions: HealPermissions,
        traceId: String? = null,
        confirmed: Boolean = false,
    ): HealAction {
        val spec = registry.get(action.name)
        permissions.check(spec.scope)
        if (spec.confirmation && !confirmed) {
            action.status = ActionStatus.BLOCKED
            action.error = "confirmation required"
            throw HealError.ConfirmationRequired(action.name)
        }

        action.status = ActionStatus.RUNNING
        traceId?.let {
            tracer?.record(it, "action_start", mapOf("name" to action.name) + action.params.mapKeys { "param.${it.key}" })
        }

        try {
            action.result = spec.handler(action.params)
            action.status = ActionStatus.DONE
        } catch (failure: Exception) {
            action.error = describe(failure)
            if (spec.replayable && isTransient(action.error!!)) {
                try {
                    action.result = spec.handler(action.params)
                    action.status = ActionStatus.DONE
                    action.error = null
                    monitor?.recordFix("auto-retried ${action.name} after a transient failure; it succeeded")
                } catch (second: Exception) {
                    action.error = describe(second)
                }
            }
            if (action.status != ActionStatus.DONE) {
                action.status = ActionStatus.FAILED
                monitor?.recordError(action.name, action.error ?: "unknown")
            }
        }

        traceId?.let {
            tracer?.record(
                it,
                "action_end",
                mapOf("name" to action.name, "status" to action.status.name, "error" to (action.error ?: "")),
            )
        }
        return action
    }

    private fun describe(failure: Exception): String =
        "${failure.javaClass.simpleName}: ${failure.message}"

    companion object {
        private val TRANSIENT_MARKERS = listOf(
            "timeout", "timed out", "unavailable", "connection", "temporarily", "http 5", "rate limited",
        )

        fun isTransient(error: String): Boolean {
            val low = error.lowercase()
            return TRANSIENT_MARKERS.any { low.contains(it) }
        }
    }
}
