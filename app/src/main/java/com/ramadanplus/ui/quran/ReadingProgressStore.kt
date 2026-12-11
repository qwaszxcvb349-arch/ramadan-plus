package com.ramadanplus.ui.quran

import android.content.Context

/**
 * Where he stopped reading, which pages he has already read, and which pages he marked.
 *
 * It lives on the device because the app has to work with no account: progress that needed a login
 * would be a feature that does not work for the reader who has not signed up. Nothing here is
 * uploaded anywhere, and nothing here is a guess: a page counts as read when the reader opened it.
 */
class ReadingProgressStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("reading_progress", Context.MODE_PRIVATE)

    /** The last place he was at, or null when he has not read anything yet. */
    fun lastPosition(): LastPosition? {
        val surah = prefs.getInt(KEY_SURAH, 0)
        val ayah = prefs.getInt(KEY_AYAH, 0)
        val page = prefs.getInt(KEY_PAGE, 0)
        if (surah <= 0 || ayah <= 0) return null
        return LastPosition(surah, ayah, page)
    }

    /**
     * Saves where he stopped, and when.
     *
     * The instant is what the server compares when two phones have read different pages: the later
     * one wins, and it is the phone's own clock at the moment of reading, not the moment of upload.
     */
    fun savePosition(surah: Int, ayah: Int, page: Int, atMillis: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putInt(KEY_SURAH, surah)
            .putInt(KEY_AYAH, ayah)
            .putInt(KEY_PAGE, page)
            .putLong(KEY_AT, atMillis)
            .apply()
    }

    /** When this phone last wrote a place, or null when it never has. */
    fun lastUpdatedAt(): Long? = prefs.getLong(KEY_AT, 0L).takeIf { it > 0L }

    /** The same instant in the contract's `client_updated_at` form, for the sync comparison. */
    fun lastUpdatedAtIso(): String? = lastUpdatedAt()?.let { QuranSyncMerge.isoUtc(it) }

    /** Pages he has actually opened, as the progress count. */
    fun visitedPages(): Set<Int> = prefs.getStringSet(KEY_VISITED, emptySet()).orEmpty()
        .mapNotNull { it.toIntOrNull() }
        .toSet()

    fun markVisited(page: Int) {
        if (page <= 0) return
        val visited = visitedPages() + page
        prefs.edit().putStringSet(KEY_VISITED, visited.map { it.toString() }.toSet()).apply()
    }

    fun bookmarks(): Set<Int> = prefs.getStringSet(KEY_BOOKMARKS, emptySet()).orEmpty()
        .mapNotNull { it.toIntOrNull() }
        .toSet()

    /** Marks or unmarks a page, and reports whether it is marked now. */
    fun toggleBookmark(page: Int): Boolean {
        if (page <= 0) return false
        val current = bookmarks()
        val now = if (page in current) current - page else current + page
        prefs.edit().putStringSet(KEY_BOOKMARKS, now.map { it.toString() }.toSet()).apply()
        return page in now
    }

    data class LastPosition(val surah: Int, val ayah: Int, val page: Int)

    private companion object {
        const val KEY_SURAH = "last_surah"
        const val KEY_AYAH = "last_ayah"
        const val KEY_PAGE = "last_page"
        const val KEY_AT = "last_at"
        const val KEY_VISITED = "visited_pages"
        const val KEY_BOOKMARKS = "bookmarked_pages"
    }
}
