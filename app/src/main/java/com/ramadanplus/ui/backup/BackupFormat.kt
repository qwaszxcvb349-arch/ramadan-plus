package com.ramadanplus.ui.backup

import com.ramadanplus.data.json.Json.parse
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.field
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.string
import com.ramadanplus.data.json.toJsonString

/**
 * The backup file: every preference this app keeps on the phone, in one text file.
 *
 * The app's local state is its SharedPreferences - the khatma progress and the last position, the
 * adhkar counters and favourites, the deeds and the points ledger, the bookmarks and the notes, the
 * prayer and adhan settings, the wird plan and the organiser ticks. Exporting all of them by name is
 * what makes this complete today and still complete when another store is added: a store that saves
 * to its own preferences file is in the backup without anyone remembering to add it.
 *
 * The kind travels with each value. Writing "12" back as a string where the store reads an int is a
 * store that reports nothing, and a backup that restores the wrong type is a backup that lost the
 * data while saying it restored it.
 *
 * Pure: the encoder and the decoder are tested without Android, and the file is plain JSON so a
 * person can open it and see what it holds.
 */
object BackupFormat {

    const val VERSION = 1
    const val APP = "ramadan-plus"

    /** What a preferences value is, so it can be written back as the same thing. */
    enum class Kind { STRING, INT, LONG, FLOAT, BOOLEAN, SET }

    /** One value and its kind. A set is kept as its elements joined by [SET_SEPARATOR]. */
    data class Entry(val kind: Kind, val text: String) {
        fun asString(): String = text
        fun asInt(): Int = text.toIntOrNull() ?: 0
        fun asLong(): Long = text.toLongOrNull() ?: 0L
        fun asFloat(): Float = text.toFloatOrNull() ?: 0f
        fun asBoolean(): Boolean = text == "true"
        fun asSet(): Set<String> = if (text.isEmpty()) emptySet() else text.split(SET_SEPARATOR).toSet()
    }

    /** One preferences file: its name, and its keys with their typed values. */
    data class Store(val name: String, val values: Map<String, Entry>)

    /** The whole backup, in the order the files were found. */
    data class Snapshot(val stores: List<Store>) {
        val valueCount: Int get() = stores.sumOf { it.values.size }
        fun store(name: String): Store? = stores.firstOrNull { it.name == name }
    }

    const val SET_SEPARATOR = "\u001F"

    fun encode(snapshot: Snapshot, exportedAtMillis: Long): String = jsonObject(
        "app" to jsonString(APP),
        "version" to JsonValue.Num(VERSION.toDouble()),
        "exported_at" to JsonValue.Num(exportedAtMillis.toDouble()),
        "stores" to JsonValue.Arr(
            snapshot.stores.map { store ->
                jsonObject(
                    "name" to jsonString(store.name),
                    "values" to JsonValue.Obj(
                        store.values.entries.associate { (key, entry) ->
                            key to jsonObject(
                                "kind" to jsonString(entry.kind.name),
                                "value" to jsonString(entry.text),
                            )
                        },
                    ),
                )
            },
        ),
    ).toJsonString()

    /**
     * Reads a backup, refusing anything that is not one.
     *
     * A file that says it is a backup but is not one of ours would otherwise restore nothing and
     * report success, which is the worst of both: the person believes their data is back.
     */
    fun decode(text: String): Snapshot {
        val root = parse(text)
        val app = root.string("app") ?: throw BackupException("this file is not a Ramadan Plus backup")
        if (app != APP) throw BackupException("this backup belongs to another app: $app")
        val version = root.int("version", fallback = 0)
        if (version <= 0) throw BackupException("this backup has no version in it")
        if (version > VERSION) throw BackupException("this backup was written by a newer version ($version)")
        val stores = (root.field("stores") as? JsonValue.Arr)?.items ?: throw BackupException("the backup has no data in it")
        val out = stores.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val name = obj.string("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val values = (obj.objectOrNull("values")?.fields ?: emptyMap()).mapNotNull { (key, raw) ->
                val entry = raw as? JsonValue.Obj ?: return@mapNotNull null
                val kind = entry.string("kind")?.let { runCatching { Kind.valueOf(it) }.getOrNull() }
                    ?: return@mapNotNull null
                key to Entry(kind, entry.string("value") ?: "")
            }.toMap()
            Store(name, values)
        }
        if (out.isEmpty() || out.all { it.values.isEmpty() }) {
            throw BackupException("the backup has no data in it")
        }
        return Snapshot(out)
    }

    /** "٤٧ قيمة في ٩ ملف" - the sentence the screen shows before and after a restore. */
    fun describe(snapshot: Snapshot): String = "${snapshot.valueCount} قيمة في ${snapshot.stores.size} ملف"

    class BackupException(message: String) : Exception(message)
}
