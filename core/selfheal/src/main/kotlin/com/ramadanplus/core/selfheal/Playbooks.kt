package com.ramadanplus.core.selfheal

/**
 * What the app is allowed to repair on its own, and how it proves the repair worked.
 *
 * This is where the port lands. ARTEMIS planned a task (`TaskPlanner`), ran it through a typed
 * registry (`ActionExecutor`) and recorded the outcome (`HealthMonitor`). A phone cannot ask a
 * model what to do about its own crash, so the planning step is replaced by a playbook: a small,
 * reviewed, deterministic mapping from a defect this app has actually hit to a plan and a
 * verification. The plan and the verification are both lists of registered actions, so they go
 * through the same gate as everything else.
 *
 * The rule a playbook must obey: if it cannot verify the repair, it does not claim one. A plan that
 * ran without its verification passing ends ESCALATED, never FIXED.
 */
class RepairPlaybook(
    val id: String,
    val title: String,
    /** One paragraph a developer reads when the incident is escalated. */
    val diagnosis: String,
    val matches: (CrashReport) -> Boolean,
    val plan: (Incident) -> List<HealAction>,
    val verify: (Incident) -> List<HealAction>,
)

class PlaybookRegistry(playbooks: List<RepairPlaybook>) {

    private val ordered = playbooks
    private val byId = playbooks.associateBy { it.id }

    /** First match wins, so the order the playbooks are registered in is the order they are tried. */
    fun match(report: CrashReport): RepairPlaybook? = ordered.firstOrNull { it.matches(report) }

    fun byId(id: String): RepairPlaybook? = byId[id]

    fun ids(): List<String> = ordered.map { it.id }
}

/**
 * The two pieces of Android the notification playbook needs, declared here so the playbook can be
 * tested without a device. `:app` supplies the real implementation over `NotificationManagerCompat`.
 */
interface NotificationSurface {
    fun channelExists(id: String): Boolean

    /** Idempotent and silent: creating a channel that already exists changes nothing. */
    fun ensureChannel(id: String)
}

/**
 * The cache the app reads its own saved state from. A truncated or half-written file is the most
 * common way a phone app breaks itself, and clearing it costs the user nothing but a refetch.
 */
interface CacheSurface {
    fun readable(): Boolean
    fun clear()
}

object RamadanPlaybooks {

    const val NOTIFICATION_CHANNEL_MISSING = "notification.channel-missing"
    const val CACHE_UNREADABLE = "cache.unreadable"

    const val ACTION_ENSURE_CHANNEL = "notification.ensure-channel"
    const val ACTION_CHANNEL_EXISTS = "notification.channel-exists"
    const val ACTION_CLEAR_CACHE = "cache.clear"
    const val ACTION_CACHE_READABLE = "cache.readable"

    /**
     * The crash this app actually had: a notification posted before its channel existed. Android
     * throws `IllegalArgumentException: No Channel found for pkg ...` and the notification is lost.
     * Creating the channel is silent, idempotent and needs no permission, so the app can do it
     * itself and the next post succeeds.
     */
    fun notificationChannelMissing(surface: NotificationSurface): RepairPlaybook = RepairPlaybook(
        id = NOTIFICATION_CHANNEL_MISSING,
        title = "Notification posted before its channel existed",
        diagnosis = "Android rejects a notification whose channel was never created. Creating the " +
            "channel is silent and idempotent, so the app repairs this itself; the user sees the " +
            "next notification arrive instead of a missing adhan.",
        matches = { report ->
            report.exceptionType.endsWith("IllegalArgumentException") &&
                report.message.contains("no channel found", ignoreCase = true)
        },
        plan = { incident -> listOf(HealAction(ACTION_ENSURE_CHANNEL, channelParams(incident))) },
        verify = { incident -> listOf(HealAction(ACTION_CHANNEL_EXISTS, channelParams(incident))) },
    )

    /**
     * A saved file that cannot be parsed: the app wrote it while being killed, or a format changed
     * under it. Nothing in the cache is the user's own content - it is refetchable - so dropping it
     * is a safe repair, and the verification is that the cache can be read again.
     */
    fun cacheUnreadable(surface: CacheSurface): RepairPlaybook = RepairPlaybook(
        id = CACHE_UNREADABLE,
        title = "Saved state could not be parsed",
        diagnosis = "A cached file was truncated or written in an older format. The cache holds " +
            "nothing the server does not have, so clearing it is safe and the app refetches.",
        matches = { report ->
            val type = report.exceptionType
            val json = type.endsWith("JsonSyntaxException") ||
                type.endsWith("MalformedJsonException") ||
                report.message.contains("end of input", ignoreCase = true) ||
                report.message.contains("not a json", ignoreCase = true)
            json && report.topFrame.startsWith("com.ramadanplus")
        },
        plan = { listOf(HealAction(ACTION_CLEAR_CACHE)) },
        verify = { listOf(HealAction(ACTION_CACHE_READABLE)) },
    )

    fun registerNotificationActions(registry: HealActionRegistry, surface: NotificationSurface) {
        registry.register(
            HealActionSpec(
                name = ACTION_ENSURE_CHANNEL,
                description = "Creates a notification channel if it is missing",
                scope = HealScope.USER,
                replayable = true,
            ) { params ->
                val id = params["channel"].orEmpty()
                if (id.isEmpty()) throw IllegalArgumentException("no channel id was parsed from the crash")
                surface.ensureChannel(id)
                if (!surface.channelExists(id)) throw IllegalStateException("channel '$id' is still missing after ensure")
                "channel '$id' present"
            },
        )
        registry.register(
            HealActionSpec(
                name = ACTION_CHANNEL_EXISTS,
                description = "Reads back whether a notification channel exists",
                scope = HealScope.READONLY,
            ) { params ->
                val id = params["channel"].orEmpty()
                if (id.isEmpty()) throw IllegalArgumentException("no channel id was parsed from the crash")
                if (surface.channelExists(id)) "channel '$id' present" else throw IllegalStateException("channel '$id' is missing")
            },
        )
    }

    fun registerCacheActions(registry: HealActionRegistry, surface: CacheSurface) {
        registry.register(
            HealActionSpec(
                name = ACTION_CLEAR_CACHE,
                description = "Drops the app's cached files",
                scope = HealScope.USER,
                replayable = true,
            ) {
                surface.clear()
                "cache cleared"
            },
        )
        registry.register(
            HealActionSpec(
                name = ACTION_CACHE_READABLE,
                description = "Reads the cache back",
                scope = HealScope.READONLY,
            ) {
                if (surface.readable()) "cache readable" else throw IllegalStateException("cache is still unreadable after clearing")
            },
        )
    }

    /**
     * Android names the channel in the exception: `channelId=adhan`, or `channel 'adhan'`. Both are
     * accepted; when neither is present the plan carries an empty id and the action fails, which
     * escalates the incident rather than guessing a channel name.
     */
    fun channelFrom(message: String): String? {
        Regex("""channelId\s*=\s*([A-Za-z0-9_.\-]+)""").find(message)?.let { return it.groupValues[1] }
        Regex("""channel\s+'([^']+)'""").find(message)?.let { return it.groupValues[1] }
        Regex("""channel\s+"([^"]+)"""").find(message)?.let { return it.groupValues[1] }
        return null
    }

    private fun channelParams(incident: Incident): Map<String, String> =
        channelFrom(incident.sample.message)?.let { mapOf("channel" to it) } ?: emptyMap()
}
