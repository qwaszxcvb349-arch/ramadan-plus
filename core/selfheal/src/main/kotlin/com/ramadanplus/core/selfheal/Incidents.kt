package com.ramadanplus.core.selfheal

/**
 * One bug, however many times it happened.
 *
 * The status is the whole state machine, and every step is a decision this layer is allowed to
 * take on its own except the last two:
 *
 * ```
 * OPEN --playbook matches--> TRIAGED --plan ran--> VERIFYING --verification passed--> FIXED
 *   |                           |                      |
 *   +--no playbook----------> ESCALATED <--------------+--verification failed
 * ```
 *
 * ESCALATED is not a failure of the layer, it is the layer being honest: a defect it has no safe
 * repair for is reported with everything needed to fix it by hand, and nothing is claimed fixed.
 */
enum class IncidentStatus { OPEN, TRIAGED, VERIFYING, FIXED, ESCALATED }

data class Incident(
    val fingerprint: String,
    var status: IncidentStatus,
    var count: Int,
    val firstSeen: Long,
    var lastSeen: Long,
    val sample: CrashReport,
    var playbookId: String? = null,
    var note: String = "",
    /** Set when a repair stopped to ask for a confirmation; the next tick must carry it. */
    var needsConfirmation: Boolean = false,
) {
    fun isTerminal(): Boolean = status == IncidentStatus.FIXED || status == IncidentStatus.ESCALATED
}

interface IncidentStore {
    fun get(fingerprint: String): Incident?
    fun put(incident: Incident)
    fun all(): List<Incident>
}

class InMemoryIncidentStore(private val capacity: Int = 200) : IncidentStore {

    private val incidents = LinkedHashMap<String, Incident>()

    override fun get(fingerprint: String): Incident? = incidents[fingerprint]

    override fun put(incident: Incident) {
        incidents[incident.fingerprint] = incident
        while (incidents.size > capacity) {
            val oldest = incidents.values.firstOrNull { it.isTerminal() } ?: return
            incidents.remove(oldest.fingerprint)
        }
    }

    override fun all(): List<Incident> = incidents.values.toList()
}

/**
 * Incidents have to outlive the process that recorded them.
 *
 * The failure this layer exists for is an uncaught exception: the handler runs, the process dies,
 * and anything held in memory dies with it. A repair can only happen on the next start, so the
 * incident is written to disk inside the handler, before the process goes away. That is also why
 * the format is a line per incident with a separator rather than JSON: it has to be written by a
 * dying process with no dependency it could fail to load.
 */
object IncidentCodec {

    private const val SEP = "\u001f"

    fun encode(incident: Incident): String = listOf(
        incident.fingerprint,
        incident.status.name,
        incident.count.toString(),
        incident.firstSeen.toString(),
        incident.lastSeen.toString(),
        incident.playbookId ?: "",
        incident.note,
        incident.needsConfirmation.toString(),
        incident.sample.exceptionType,
        incident.sample.message,
        incident.sample.topFrame,
        incident.sample.appVersion,
        incident.sample.at.toString(),
        incident.sample.device,
    ).joinToString(SEP) { escape(it) }

    /** Null for a line this version cannot read, so one bad line never costs the whole file. */
    fun decode(line: String): Incident? {
        val parts = line.split(SEP).map { unescape(it) }
        if (parts.size != 14) return null
        val status = IncidentStatus.entries.firstOrNull { it.name == parts[1] } ?: return null
        val count = parts[2].toIntOrNull() ?: return null
        val firstSeen = parts[3].toLongOrNull() ?: return null
        val lastSeen = parts[4].toLongOrNull() ?: return null
        val at = parts[12].toLongOrNull() ?: return null
        return Incident(
            fingerprint = parts[0],
            status = status,
            count = count,
            firstSeen = firstSeen,
            lastSeen = lastSeen,
            sample = CrashReport(
                exceptionType = parts[8],
                message = parts[9],
                topFrame = parts[10],
                appVersion = parts[11],
                at = at,
                device = parts[13],
            ),
            playbookId = parts[5].ifEmpty { null },
            note = parts[6],
            needsConfirmation = parts[7].toBoolean(),
        )
    }

    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace(SEP, "\\s")
        .replace("\n", "\\n")
        .replace("\r", "")

    private fun unescape(value: String): String = buildString {
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '\\' && index + 1 < value.length) {
                when (value[index + 1]) {
                    's' -> append(SEP)
                    'n' -> append('\n')
                    '\\' -> append('\\')
                    else -> append(value[index + 1])
                }
                index += 2
            } else {
                append(char)
                index += 1
            }
        }
    }
}

/**
 * The store the app actually uses: one file, rewritten on every change so a crash mid-write leaves
 * a previous version rather than a half-written one.
 */
class FileIncidentStore(
    private val file: java.io.File,
    private val capacity: Int = 200,
) : IncidentStore {

    private val incidents = LinkedHashMap<String, Incident>()

    init {
        load()
    }

    override fun get(fingerprint: String): Incident? = incidents[fingerprint]

    override fun put(incident: Incident) {
        incidents[incident.fingerprint] = incident
        while (incidents.size > capacity) {
            val oldest = incidents.values.firstOrNull { it.isTerminal() } ?: break
            incidents.remove(oldest.fingerprint)
        }
        save()
    }

    override fun all(): List<Incident> = incidents.values.toList()

    private fun load() {
        if (!file.exists()) return
        file.forEachLine { line ->
            if (line.isNotBlank()) IncidentCodec.decode(line)?.let { incidents[it.fingerprint] = it }
        }
    }

    private fun save() {
        val directory = file.parentFile
        if (directory != null && !directory.exists()) directory.mkdirs()
        val temporary = java.io.File(directory, "${file.name}.tmp")
        temporary.writeText(incidents.values.joinToString("\n") { IncidentCodec.encode(it) })
        if (!temporary.renameTo(file)) {
            file.delete()
            temporary.renameTo(file)
        }
    }
}
