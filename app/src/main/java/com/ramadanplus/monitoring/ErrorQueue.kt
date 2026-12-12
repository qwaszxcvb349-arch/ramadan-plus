package com.ramadanplus.monitoring

import java.io.File

/**
 * One thing that went wrong, as it is kept on the phone and posted to the backend.
 *
 * [signature] is what makes a hundred repeats of the same failure one row with a count, instead of
 * a hundred rows that push everything else out of a small file. [id] is what the backend echoes back
 * when it has stored a row, and it is the only thing this app trusts when deciding a row may be
 * deleted: a 2xx alone says nothing about whether anything was kept.
 */
data class ErrorEvent(
    val at: Long,
    val kind: String,
    val message: String,
    val detail: String? = null,
    val count: Int = 1,
    val id: String = newId(),
) {
    val signature: String get() = signatureOf(kind, message)

    companion object {
        /** Two failures with the same kind and message are the same failure for our purposes. */
        fun signatureOf(kind: String, message: String): String = kind + "|" + message

        /** A fresh row id. Random and local: it only has to be unique within one phone's queue. */
        fun newId(): String = java.util.UUID.randomUUID().toString()
    }
}

/**
 * The on-device queue of failures, kept in one small file.
 *
 * Plain Kotlin on purpose: no Android types, no `org.json`, no logging framework. That is what lets
 * it be tested on the JVM (where `org.json` and the Android framework are stubs) and what keeps the
 * crash path from depending on anything that might itself be broken.
 *
 * The file is a tab-separated line per failure. It is capped twice, by count and by bytes, and the
 * oldest rows go first, so a phone that has been failing for a week still has room to record the
 * failure that matters today.
 */
class ErrorQueue(
    private val file: File,
    private val maxEvents: Int = DEFAULT_MAX_EVENTS,
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
    private val dedupeWindowMillis: Long = DEDUPE_WINDOW_MILLIS,
) {

    private val lock = Any()

    /** Everything waiting to be posted, oldest first. */
    fun pending(): List<ErrorEvent> = synchronized(lock) { read() }

    /**
     * Adds one failure. A repeat of the same failure inside [dedupeWindowMillis] only raises its
     * count, so the file records that it keeps happening without growing.
     */
    fun append(event: ErrorEvent): Boolean = synchronized(lock) {
        val events = read().toMutableList()
        val existing = events.indexOfFirst { it.signature == event.signature }
        if (existing >= 0 && event.at - events[existing].at <= dedupeWindowMillis) {
            val current = events[existing]
            events[existing] = current.copy(at = maxOf(current.at, event.at), count = current.count + 1)
        } else {
            events.add(event)
        }
        while (events.size > maxEvents) events.removeAt(0)
        write(events)
        true
    }

    /**
     * Drops exactly the rows the backend said it stored.
     *
     * Deliberately by id and not by "the request succeeded": a 2xx means the request arrived, not
     * that the row was kept. A backend that answers 202 while storing nothing (the deployed route
     * did exactly that for a body it did not recognise) would otherwise delete the evidence this
     * whole system exists to collect.
     */
    fun acknowledge(ids: Set<String>): Boolean = synchronized(lock) {
        if (ids.isEmpty()) return@synchronized false
        val kept = read().filterNot { it.id in ids }
        write(kept)
        true
    }

    fun count(): Int = synchronized(lock) { read().size }

    fun clear() = synchronized(lock) { file.delete(); Unit }

    private fun read(): List<ErrorEvent> {
        if (!file.isFile) return emptyList()
        return try {
            file.readLines(Charsets.UTF_8).mapNotNull { parseLine(it) }
        } catch (failure: Exception) {
            // A queue file we cannot read is worth nothing; starting over beats crashing on it.
            emptyList()
        }
    }

    private fun write(events: List<ErrorEvent>) {
        try {
            file.parentFile?.mkdirs()
            val temporary = File(file.parentFile, file.name + ".tmp")
            temporary.writeText(events.joinToString("\n") { line(it) }, Charsets.UTF_8)
            if (!temporary.renameTo(file)) {
                file.writeText(temporary.readText(Charsets.UTF_8), Charsets.UTF_8)
                temporary.delete()
            }
            trimToBytes()
        } catch (failure: Exception) {
            // Never throw from the error path: a full disk must not turn a handled failure into a
            // crash.
        }
    }

    private fun trimToBytes() {
        if (file.length() <= maxBytes) return
        val events = read().toMutableList()
        while (events.size > 1 && file.length() > maxBytes) {
            events.removeAt(0)
            file.writeText(events.joinToString("\n") { line(it) }, Charsets.UTF_8)
        }
    }

    private fun line(event: ErrorEvent): String = listOf(
        event.at.toString(),
        escape(event.kind),
        event.count.toString(),
        escape(event.message),
        escape(event.detail.orEmpty()),
        escape(event.signature),
        escape(event.id),
    ).joinToString("\t")

    private fun parseLine(raw: String): ErrorEvent? {
        val parts = raw.split("\t")
        if (parts.size < 6) return null
        val at = parts[0].toLongOrNull() ?: return null
        val count = parts[2].toIntOrNull() ?: 1
        return ErrorEvent(
            at = at,
            kind = unescape(parts[1]),
            message = unescape(parts[3]),
            detail = unescape(parts[4]).ifBlank { null },
            count = count,
            // Rows written before ids existed still load; they simply get one now.
            id = parts.getOrNull(6)?.let { unescape(it) }?.ifBlank { null } ?: ErrorEvent.newId(),
        )
    }

    companion object {
        const val DEFAULT_MAX_EVENTS = 200
        const val DEFAULT_MAX_BYTES = 256L * 1024L
        const val DEDUPE_WINDOW_MILLIS = 10L * 60L * 1000L
        const val MAX_MESSAGE_CHARS = 2_000
        const val MAX_DETAIL_CHARS = 4_000

        fun escape(value: String): String = value
            .replace("\\", "\\\\")
            .replace("\t", "\\t")
            .replace("\n", "\\n")
            .replace("\r", "")

        fun unescape(value: String): String = buildString {
            var index = 0
            while (index < value.length) {
                val char = value[index]
                if (char == '\\' && index + 1 < value.length) {
                    when (value[index + 1]) {
                        'n' -> append('\n')
                        't' -> append('\t')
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

        /**
         * A URL with no query and no fragment.
         *
         * Query strings can carry cursors, tokens and media keys; the path alone names the call.
         */
        /**
         * Which of the rows we sent this answer actually stored.
         *
         * Shape-agnostic on purpose: the backend's envelope is being rewritten, and an acknowledge
         * rule tied to today's shape is a data-loss bug waiting for tomorrow's. Any id of ours that
         * appears in the answer as a quoted string counts as stored; anything else does not, and an
         * answer that mentions none of them stores nothing as far as this app is concerned.
         */
        fun echoedIdsIn(body: String, sent: List<ErrorEvent>): Set<String> {
            if (body.isBlank()) return emptySet()
            return sent.map { it.id }.filter { id -> body.contains("\"" + id + "\"") }.toSet()
        }

        fun redactUrl(url: String): String = url.substringBefore('?').substringBefore('#')

        /** Text cut to a size that fits a row, with anything that looks like a credential removed. */
        fun redact(text: String, limit: Int = MAX_MESSAGE_CHARS): String {
            var value = text
            value = BEARER.replace(value, "Bearer <redacted>")
            value = TOKEN_PARAM.replace(value, "$1<redacted>")
            value = JWT.replace(value, "<redacted-token>")
            return if (value.length > limit) value.take(limit) + "…" else value
        }

        private val BEARER = Regex("Bearer\\s+[A-Za-z0-9._\\-]{8,}")
        private val TOKEN_PARAM = Regex("(?i)(token|access_token|refresh_token|secret|password|key)=([^&\\s]+)")
        // Any JWT starts with "eyJ" (base64 of a JSON object) and continues with dotted segments.
        // The first version required ten characters in every segment and let a short signature
        // through - the test caught it, which is the whole point of having the test.
        private val JWT = Regex("eyJ[A-Za-z0-9_\\-]{8,}(\\.[A-Za-z0-9_\\-]+){1,2}")
    }
}
