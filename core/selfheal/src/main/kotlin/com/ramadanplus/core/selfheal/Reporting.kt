package com.ramadanplus.core.selfheal

/**
 * One escalated incident, in the shape the server reads.
 *
 * Everything here is already in the [CrashReport] the layer recorded, and nothing else is added:
 * no token, no account id, no message body, no location. [message] is the exception's own words and
 * is the only free text, which is why it is the field with a hard limit.
 */
data class IncidentReport(
    val fingerprint: String,
    val exceptionType: String,
    val message: String,
    val topFrame: String,
    val appVersion: String,
    val device: String,
    val count: Int,
    val firstSeen: Long,
    val lastSeen: Long,
    val status: String,
)

/**
 * The half of reporting that can be tested without a network: what to send, and when to stop
 * sending it.
 *
 * An incident is reported when the layer has escalated it - that is the layer saying "I have no
 * safe repair for this" - and it is not reported again once the server has taken it. A send that
 * fails is not recorded as sent, so the next start tries again; the phone never shows the person an
 * error about any of this, because a self-healing layer that interrupts someone to complain about
 * itself is worse than one that stays quiet.
 */
object Escalations {

    /** How much of the exception's own words travels. A stack trace is not needed to group a bug. */
    const val MAX_MESSAGE = 300

    fun reportOf(incident: Incident): IncidentReport {
        val sample = incident.sample
        return IncidentReport(
            fingerprint = incident.fingerprint,
            exceptionType = sample.exceptionType,
            message = truncate(sample.message, MAX_MESSAGE),
            topFrame = sample.topFrame,
            appVersion = sample.appVersion,
            device = sample.device,
            count = incident.count,
            firstSeen = incident.firstSeen,
            lastSeen = incident.lastSeen,
            status = incident.status.name.lowercase(),
        )
    }

    /** Truncates on a character boundary and says so, rather than silently cutting mid-word. */
    fun truncate(text: String, limit: Int): String =
        if (text.length <= limit) text else text.substring(0, limit - 1) + "…"

    /**
     * Every escalated incident the server has not already taken, oldest first.
     *
     * The sending itself lives in `:app`, which is where the HTTP client and the session are. This
     * module stays plain Kotlin with no coroutines and no network, so every decision it takes is
     * testable on the JVM in milliseconds - and the decision that matters here is *what* to send,
     * which is the part that could leak something if it were wrong.
     */
    fun pending(store: IncidentStore, alreadySent: Set<String>): List<IncidentReport> =
        store.all()
            .filter { it.status == IncidentStatus.ESCALATED }
            .filterNot { alreadySent.contains(it.fingerprint) }
            .sortedBy { it.firstSeen }
            .map { reportOf(it) }
}
