package com.ramadanplus.core.selfheal

/**
 * The failure vocabulary of the self-heal layer.
 *
 * Ported from ARTEMIS (`artemis/core/errors.py`), where every failure path raised one typed error
 * so the engine, the web API and the MCP server all reported it in the same shape. Here the codes
 * do the same job one level down: a trace line, a log line and an incident record all name the
 * same failure the same way, and [code] is stable enough to be matched on.
 */
sealed class HealError(val code: String, message: String) : Exception(message) {

    class ActionNotFound(name: String) :
        HealError("action_not_found", "no registered heal action named '$name'")

    class PermissionDenied(required: HealScope, held: HealScope) :
        HealError("permission_denied", "the action needs '$required' and the caller holds '$held'")

    class ConfirmationRequired(name: String) :
        HealError("confirmation_required", "action '$name' changes something visible and needs a per-run confirmation")

    class ActionFailed(name: String, reason: String) :
        HealError("action_failed", "action '$name' failed: $reason")

    class PlanError(reason: String) : HealError("plan_error", reason)

    class IncidentUnknown(fingerprint: String) :
        HealError("incident_unknown", "no incident for fingerprint '$fingerprint'")
}
