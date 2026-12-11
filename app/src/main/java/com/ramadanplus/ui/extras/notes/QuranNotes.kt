package com.ramadanplus.ui.extras.notes

/**
 * A personal note tied to one ayah.
 *
 * [id] is made by the caller (`"$surah:$ayah:$createdAtMillis"` is the convention) and is what a
 * delete and an edit address, so two notes on the same ayah stay two notes.
 *
 * Plain Kotlin: no Android import in this file, so the storage format and the rules are covered by
 * a JVM test.
 */
data class QuranNote(
    val id: String,
    val surah: Int,
    val ayah: Int,
    val text: String,
    val createdAtMillis: Long,
) {
    /** "البقرة ٢٥٥" is built by the screen, which owns the surah names; this is only the pair. */
    val key: String get() = "$surah:$ayah"
}

/** What [QuranNotes.validate] decides about a draft the person typed. */
sealed interface NoteDraft {
    /** Nothing worth saving: empty, or only whitespace. */
    data object Empty : NoteDraft

    /** Longer than a note should be; [limit] is the cap that was exceeded. */
    data class TooLong(val limit: Int) : NoteDraft

    /** Save this, with the text already trimmed. */
    data class Ready(val text: String) : NoteDraft
}

/**
 * The notes' rules and their storage format.
 *
 * The format is records separated by U+001E and fields by U+001F, with the two separators and the
 * backslash escaped inside a field. A reader's note can contain any character at all - a newline, a
 * semicolon, an Arabic comma, an emoji - and a format that split on a printable character would
 * quietly corrupt a note the first time one of those was typed.
 */
object QuranNotes {

    /** A note is a thought about an ayah, not an essay. */
    const val MAX_LENGTH = 500

    private const val RECORD = '\u001E'
    private const val FIELD = '\u001F'
    private const val ESCAPE = '\\'

    fun validate(raw: String): NoteDraft {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return NoteDraft.Empty
        if (trimmed.length > MAX_LENGTH) return NoteDraft.TooLong(MAX_LENGTH)
        return NoteDraft.Ready(trimmed)
    }

    /** Newest first: the note just written is the one a person looks for. */
    fun newestFirst(notes: List<QuranNote>): List<QuranNote> =
        notes.sortedWith(compareByDescending<QuranNote> { it.createdAtMillis }.thenByDescending { it.id })

    fun forAyah(notes: List<QuranNote>, surah: Int, ayah: Int): List<QuranNote> =
        newestFirst(notes.filter { it.surah == surah && it.ayah == ayah })

    /** Which surahs have notes, and how many, for the screen's list of surahs. */
    fun countsBySurah(notes: List<QuranNote>): Map<Int, Int> =
        notes.groupingBy { it.surah }.eachCount().toSortedMap()

    fun add(notes: List<QuranNote>, note: QuranNote): List<QuranNote> = newestFirst(notes + note)

    fun remove(notes: List<QuranNote>, id: String): List<QuranNote> = notes.filterNot { it.id == id }

    /** Replaces the text of one note, keeping its place and its time. */
    fun edit(notes: List<QuranNote>, id: String, text: String): List<QuranNote> {
        val ready = validate(text)
        if (ready !is NoteDraft.Ready) return notes
        return notes.map { if (it.id == id) it.copy(text = ready.text) else it }
    }

    fun encode(notes: List<QuranNote>): String = notes.joinToString(RECORD.toString()) { note ->
        listOf(
            escape(note.id),
            note.surah.toString(),
            note.ayah.toString(),
            note.createdAtMillis.toString(),
            escape(note.text),
        ).joinToString(FIELD.toString())
    }

    /**
     * Reads what [encode] wrote. A row that does not parse is dropped rather than thrown, because
     * one damaged note must not take the rest of a reader's notes with it - but a row with no ayah
     * reference is never invented back.
     */
    fun decode(raw: String?): List<QuranNote> {
        if (raw.isNullOrEmpty()) return emptyList()
        return raw.split(RECORD).mapNotNull { record ->
            if (record.isEmpty()) return@mapNotNull null
            val fields = record.split(FIELD)
            if (fields.size != 5) return@mapNotNull null
            val surah = fields[1].toIntOrNull() ?: return@mapNotNull null
            val ayah = fields[2].toIntOrNull() ?: return@mapNotNull null
            val created = fields[3].toLongOrNull() ?: return@mapNotNull null
            val id = unescape(fields[0])
            val text = unescape(fields[4])
            if (id.isEmpty() || surah <= 0 || ayah <= 0 || text.isEmpty()) return@mapNotNull null
            QuranNote(id = id, surah = surah, ayah = ayah, text = text, createdAtMillis = created)
        }
    }

    private fun escape(value: String): String = buildString(value.length) {
        for (character in value) {
            when (character) {
                ESCAPE -> append(ESCAPE).append(ESCAPE)
                RECORD -> append(ESCAPE).append('r')
                FIELD -> append(ESCAPE).append('f')
                else -> append(character)
            }
        }
    }

    private fun unescape(value: String): String = buildString(value.length) {
        var index = 0
        while (index < value.length) {
            val character = value[index]
            if (character == ESCAPE && index + 1 < value.length) {
                when (val next = value[index + 1]) {
                    ESCAPE -> { append(ESCAPE); index += 2 }
                    'r' -> { append(RECORD); index += 2 }
                    'f' -> { append(FIELD); index += 2 }
                    else -> { append(character); append(next); index += 2 }
                }
            } else {
                append(character)
                index += 1
            }
        }
    }
}
