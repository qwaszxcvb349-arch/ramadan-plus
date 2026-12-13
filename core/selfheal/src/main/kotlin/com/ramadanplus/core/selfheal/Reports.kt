package com.ramadanplus.core.selfheal

/**
 * What the app knows about a failure at the moment it happens.
 *
 * This is the one part of the layer with no ARTEMIS ancestor. ARTEMIS ran on a server it could
 * read the logs of; a phone's failures reach this layer only as a report, so the report has to be
 * small, free of personal data and stable enough to group. [message] is normalised before it is
 * stored anywhere - see [Fingerprint] - and nothing here carries a token, a message body or a
 * location.
 */
data class CrashReport(
    /** Fully qualified exception class, e.g. `java.lang.IllegalArgumentException`. */
    val exceptionType: String,
    /** The exception message, before normalisation. Never a user's text: callers pass exception messages only. */
    val message: String,
    /** The top frame inside this app, e.g. `com.ramadanplus.prayer.AdhanNotifier.show(AdhanNotifier.kt:42)`. */
    val topFrame: String,
    val appVersion: String,
    val at: Long,
    val device: String = "",
)

/**
 * Groups thousands of identical failures into one incident.
 *
 * Ported idea, not code: ARTEMIS's `HealthMonitor` keyed its logs on the action name, which worked
 * because every failure there came from a named action. Crashes have no such name, so the key is
 * derived: exception class + top app frame + the message with everything that varies stripped out
 * (numbers, ids, quoted values, whitespace, case). Two crashes that differ only in an account id or
 * a line number are the same bug and must not open two incidents.
 *
 * The hash is FNV-1a 64-bit rather than [String.hashCode]: it is specified, so the same report
 * produces the same fingerprint on any JVM, on any phone, and in a test written months later.
 */
object Fingerprint {

    fun of(report: CrashReport): String {
        val key = buildString {
            append(report.exceptionType.trim().lowercase())
            append('|')
            append(frameKey(report.topFrame))
            append('|')
            append(normaliseMessage(report.message))
        }
        return fnv1a64(key)
    }

    /** A frame's file and line number change with every edit; the class and method do not. */
    fun frameKey(frame: String): String = frame.substringBefore('(').trim().lowercase()

    fun normaliseMessage(message: String): String {
        var text = message
        text = text.replace(Regex("""'[^']*'"""), "_")
        text = text.replace(Regex("\"[^\"]*\""), "_")
        text = text.replace(Regex("""\b[0-9a-fA-F]{8,}\b"""), "#")
        text = text.replace(Regex("""\d+"""), "#")
        text = text.replace(Regex("""\s+"""), " ").trim().lowercase()
        return if (text.length <= 160) text else text.substring(0, 160)
    }

    private fun fnv1a64(input: String): String {
        var hash = -3750763034362895579L // 0xcbf29ce484222325
        for (byte in input.toByteArray(Charsets.UTF_8)) {
            hash = hash xor (byte.toLong() and 0xff)
            hash *= 0x100000001b3L
        }
        return java.lang.Long.toHexString(hash).padStart(16, '0')
    }
}
