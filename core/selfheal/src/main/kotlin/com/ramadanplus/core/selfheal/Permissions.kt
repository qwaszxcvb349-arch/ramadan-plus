package com.ramadanplus.core.selfheal

/**
 * What the self-heal layer is allowed to do without a person in the loop.
 *
 * Ported from ARTEMIS (`artemis/core/permissions.py`), with one deliberate difference. ARTEMIS
 * defaulted a caller to `admin` because its only caller was the owner at a keyboard. This layer
 * runs unattended inside an app, so the default is [HealScope.READONLY] and the runtime has to ask
 * for more: a repair that writes something has to be granted [HealScope.USER] by whoever installed
 * it. The levels are ordered, and an action requires a level at least as high as its own.
 */
enum class HealScope(val level: Int) {
    READONLY(0),
    USER(1),
    ADMIN(2),
}

class HealPermissions(private val scopes: Set<HealScope>) {

    fun best(): HealScope = scopes.maxByOrNull { it.level } ?: HealScope.READONLY

    fun check(required: HealScope) {
        if (best().level < required.level) throw HealError.PermissionDenied(required, best())
    }

    companion object {
        fun of(vararg scopes: HealScope): HealPermissions = HealPermissions(scopes.toSet())
    }
}
