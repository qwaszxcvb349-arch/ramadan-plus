package com.ramadanplus.core.selfheal

import java.util.UUID

/**
 * Typed actions: the only way this layer is allowed to change anything.
 *
 * Ported from ARTEMIS (`artemis/core/actions.py`). The point of that file survives the port
 * unchanged: there is no path that runs a string of shell, Kotlin or SQL that did not come through
 * a registered [HealActionSpec]. A playbook can only name actions that exist, and a name that is
 * not registered fails before anything runs.
 *
 * Parameters are a `Map<String, String>` rather than a typed payload so an action's call can be
 * written to a trace line and replayed from it without a serialization dependency.
 */
enum class ActionStatus { PENDING, RUNNING, DONE, FAILED, BLOCKED }

class HealActionSpec(
    val name: String,
    val description: String,
    val scope: HealScope = HealScope.USER,
    /** A sensitive action needs `confirmed = true` for that one run, whatever the caller holds. */
    val confirmation: Boolean = false,
    /** Whether this action may be re-run from a trace during a replay. */
    val replayable: Boolean = true,
    val handler: (Map<String, String>) -> String,
)

class HealAction(
    val name: String,
    val params: Map<String, String> = emptyMap(),
    val id: String = newId(),
) {
    var status: ActionStatus = ActionStatus.PENDING
    var result: String? = null
    var error: String? = null

    fun describe(): String =
        if (params.isEmpty()) name else "$name(${params.entries.sortedBy { it.key }.joinToString(", ") { "${it.key}=${it.value}" }})"

    companion object {
        fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(12)
    }
}

class HealActionRegistry {

    private val specs = LinkedHashMap<String, HealActionSpec>()

    fun register(spec: HealActionSpec): HealActionRegistry {
        specs[spec.name] = spec
        return this
    }

    fun get(name: String): HealActionSpec = specs[name] ?: throw HealError.ActionNotFound(name)

    fun has(name: String): Boolean = specs.containsKey(name)

    fun names(): List<String> = specs.keys.sorted()

    fun list(): List<HealActionSpec> = specs.values.sortedBy { it.name }
}
