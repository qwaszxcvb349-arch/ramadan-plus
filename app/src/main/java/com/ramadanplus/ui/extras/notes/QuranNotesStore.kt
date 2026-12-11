package com.ramadanplus.ui.extras.notes

import android.content.Context

/**
 * Where the personal notes live between visits.
 *
 * On the device, like the reading position and the adhkar counters: a note that needed a login
 * would be a feature that stops working for the reader who has not signed up, and nothing here is
 * uploaded anywhere. One preference file, one string, the format owned by [QuranNotes].
 */
class QuranNotesStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("quran_notes", Context.MODE_PRIVATE)

    fun load(): List<QuranNote> = QuranNotes.newestFirst(QuranNotes.decode(prefs.getString(KEY_NOTES, null)))

    fun save(notes: List<QuranNote>) {
        prefs.edit().putString(KEY_NOTES, QuranNotes.encode(notes)).apply()
    }

    /** Adds one note and returns the stored list, so the caller draws what was actually saved. */
    fun add(surah: Int, ayah: Int, text: String, nowMillis: Long = System.currentTimeMillis()): List<QuranNote> {
        val ready = QuranNotes.validate(text)
        if (ready !is NoteDraft.Ready) return load()
        val note = QuranNote(
            id = "$surah:$ayah:$nowMillis",
            surah = surah,
            ayah = ayah,
            text = ready.text,
            createdAtMillis = nowMillis,
        )
        val saved = QuranNotes.add(load(), note)
        save(saved)
        return saved
    }

    fun remove(id: String): List<QuranNote> {
        val left = QuranNotes.remove(load(), id)
        save(left)
        return left
    }

    fun edit(id: String, text: String): List<QuranNote> {
        val edited = QuranNotes.edit(load(), id, text)
        save(edited)
        return edited
    }

    private companion object {
        const val KEY_NOTES = "notes"
    }
}
