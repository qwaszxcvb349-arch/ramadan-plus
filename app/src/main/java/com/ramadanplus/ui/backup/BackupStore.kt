package com.ramadanplus.ui.backup

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/**
 * Reads every preferences file this app has written, and writes a backup back into them.
 *
 * Android has no API that lists the app's own preferences files, so the files are found the way the
 * system finds them: by name, in the app's private `shared_prefs` directory. That is the whole
 * reason this class is not pure - the format and the rules are in [BackupFormat], and only the
 * touching of the disk happens here.
 *
 * Restoring replaces the values a backup holds and leaves anything else alone: a backup from last
 * week must not delete a bookmark saved this morning.
 */
class BackupStore(private val context: Context) {

    /** Every preferences file the app has, as typed values. */
    fun snapshot(): BackupFormat.Snapshot {
        val dir = File(context.applicationContext.dataDir, "shared_prefs")
        val files = dir.listFiles { file -> file.isFile && file.name.endsWith(".xml") } ?: emptyArray()
        val stores = files.sortedBy { it.name }.mapNotNull { file ->
            val name = file.name.removeSuffix(".xml")
            val prefs = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)
            BackupFormat.Store(name, prefs.all.mapNotNull { (key, value) -> entryOf(key, value)?.let { key to it } }.toMap())
        }.filter { it.values.isNotEmpty() }
        return BackupFormat.Snapshot(stores)
    }

    /**
     * Writes [snapshot] back into the app's own preferences.
     *
     * Returns how many values were written, so the screen can say a number rather than "done".
     */
    fun restore(snapshot: BackupFormat.Snapshot): Int {
        var written = 0
        snapshot.stores.forEach { store ->
            val prefs = context.applicationContext.getSharedPreferences(store.name, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            store.values.forEach { (key, entry) ->
                when (entry.kind) {
                    BackupFormat.Kind.STRING -> editor.putString(key, entry.asString())
                    BackupFormat.Kind.INT -> editor.putInt(key, entry.asInt())
                    BackupFormat.Kind.LONG -> editor.putLong(key, entry.asLong())
                    BackupFormat.Kind.FLOAT -> editor.putFloat(key, entry.asFloat())
                    BackupFormat.Kind.BOOLEAN -> editor.putBoolean(key, entry.asBoolean())
                    BackupFormat.Kind.SET -> editor.putStringSet(key, entry.asSet())
                }
                written++
            }
            editor.commit()
        }
        return written
    }

    private fun entryOf(key: String, value: Any?): BackupFormat.Entry? = when (value) {
        is String -> BackupFormat.Entry(BackupFormat.Kind.STRING, value)
        is Int -> BackupFormat.Entry(BackupFormat.Kind.INT, value.toString())
        is Long -> BackupFormat.Entry(BackupFormat.Kind.LONG, value.toString())
        is Float -> BackupFormat.Entry(BackupFormat.Kind.FLOAT, value.toString())
        is Boolean -> BackupFormat.Entry(BackupFormat.Kind.BOOLEAN, value.toString())
        is Set<*> -> BackupFormat.Entry(
            BackupFormat.Kind.SET,
            value.filterIsInstance<String>().joinToString(BackupFormat.SET_SEPARATOR),
        )
        // A kind this app never writes. Skipped rather than guessed at.
        else -> null
    }

    /** Forgets everything, which is what the round-trip check does between export and import. */
    fun wipeForCheck(names: List<String>) {
        names.forEach { name ->
            val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)
            prefs.edit().clear().commit()
        }
    }
}
