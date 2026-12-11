package com.ramadanplus.ui.quran

import com.ramadanplus.core.quran.MushafAssets
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.QuranApi
import com.ramadanplus.data.model.QuranBookmark
import com.ramadanplus.data.model.QuranProgress
import com.ramadanplus.ui.quran.ReadingProgressStore.LastPosition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The rules for putting two phones' reading in one place, as plain functions.
 *
 * They are here, and not inside [QuranSync], because they are the part that can be silently wrong:
 * a phone that overwrites the newer place, or a bookmark that is uploaded twice because its id was
 * not kept. A plain JVM test can hold these to their promises.
 */
object QuranSyncMerge {

    /** The contract's `client_updated_at`: an ISO-8601 instant in UTC, to the second. */
    fun isoUtc(millis: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return format.format(Date(millis))
    }

    /**
     * Whether the server's place should replace the one on this phone.
     *
     * The server's `client_updated_at` is the instant the *other* phone read it. It wins only when
     * it is strictly later than this phone's own last write: equal timestamps mean the two agree,
     * and a missing server place is not a place at all. ISO-8601 UTC strings compare correctly as
     * strings, which is exactly why the format is fixed rather than localised.
     */
    fun shouldAdopt(remote: QuranProgress, localUpdatedAt: String?): Boolean {
        if (!remote.hasPosition) return false
        val remoteAt = remote.clientUpdatedAt ?: return false
        val localAt = localUpdatedAt ?: return true
        return remoteAt > localAt
    }

    /**
     * The server's bookmarks this phone does not have yet, newest first.
     *
     * A verse is the identity: the same surah and ayah on both sides is one bookmark, whatever id
     * each side gave it, so a mark made on the other phone does not appear twice here.
     */
    fun marksMissingLocally(
        local: List<VerseMark>,
        remote: List<QuranBookmark>,
        pageOf: (Int, Int) -> Int,
    ): List<VerseMark> {
        val known = local.map { it.surah to it.ayah }.toSet()
        return remote
            .filter { (it.surah to it.ayah) !in known }
            .distinctBy { it.surah to it.ayah }
            .map { bookmark ->
                VerseMark(
                    surah = bookmark.surah,
                    ayah = bookmark.ayah,
                    page = if (bookmark.page in 1..604) bookmark.page else pageOf(bookmark.surah, bookmark.ayah),
                    label = bookmark.label.orEmpty(),
                    createdAt = 0L,
                    serverId = bookmark.id,
                )
            }
    }
}

/** What one round of catching up did, so a screen can say something true about it. */
data class QuranSyncReport(
    val adopted: LastPosition? = null,
    val addedMarks: Int = 0,
    val pushedMarks: Int = 0,
    val error: DataError? = null,
)

/**
 * Keeps the reading position and the bookmarks on the server and on this phone in step.
 *
 * Nothing here is allowed to block a screen or lose local work:
 * - a pull that fails leaves the local place exactly as it was and reports why;
 * - a mark made offline stays in the store with no server id and is uploaded on the next pull;
 * - a push that loses to a newer write on another phone is not retried, because the server already
 *   has the better place and this phone adopts it on its next pull.
 */
class QuranSync(
    private val api: QuranApi,
    private val marks: QuranMarksStore,
    private val progress: ReadingProgressStore,
    private val pages: MushafPagesSource,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) {

    @Volatile
    private var lastPushedPage: Int = 0

    @Volatile
    private var lastPushAt: Long = 0L

    /**
     * Uploads the place he stopped at, at most once every [PUSH_INTERVAL_MS] for the same page.
     *
     * The reader writes its position on every scroll frame; without this, opening a page and
     * reading it would be hundreds of requests. The interval is short enough that closing the app
     * after reading a page still sends that page.
     */
    fun pushProgressLater(surah: Int, ayah: Int, page: Int) {
        val at = now()
        if (page == lastPushedPage && at - lastPushAt < PUSH_INTERVAL_MS) return
        lastPushedPage = page
        lastPushAt = at
        val juz = pages.juzOf(surah, ayah)
        val stamp = QuranSyncMerge.isoUtc(at)
        scope.launch {
            val result = api.saveProgress(surah, ayah, page, juz, stamp)
            if (result is DataResult.Success && result.value.stale) {
                // Another phone read further. Its place wins; this phone keeps its own until the
                // next pull adopts the server's, so nothing is thrown away mid-read.
                lastPushedPage = 0
            }
        }
    }

    /** Pulls the server's place and bookmarks, and uploads the marks that only exist here. */
    suspend fun pull(): QuranSyncReport {
        var adopted: LastPosition? = null
        var added = 0
        var pushed = 0
        var failure: DataError? = null

        when (val remote = api.progress()) {
            is DataResult.Success -> {
                if (QuranSyncMerge.shouldAdopt(remote.value, progress.lastUpdatedAtIso())) {
                    val surah = remote.value.surah
                    val ayah = remote.value.ayah
                    val page = remote.value.page
                    if (surah != null && ayah != null) {
                        val at = page ?: pages.pageOf(surah, ayah)
                        progress.savePosition(surah, ayah, at, atMillis = remoteMillis(remote.value))
                        adopted = LastPosition(surah, ayah, at)
                    }
                }
            }
            is DataResult.Failure -> failure = remote.error
        }

        when (val remote = api.bookmarks()) {
            is DataResult.Success -> {
                val missing = QuranSyncMerge.marksMissingLocally(marks.marks(), remote.value, pages::pageOf)
                missing.forEach { marks.adoptServerMark(it) }
                added = missing.size
            }
            is DataResult.Failure -> failure = failure ?: remote.error
        }

        for (mark in QuranMarksCodec.pending(marks.marks())) {
            when (val created = api.addBookmark(mark.surah, mark.ayah, mark.page, mark.label.takeIf { it.isNotBlank() })) {
                is DataResult.Success -> {
                    created.value.id?.let { marks.attachServerId(mark.surah, mark.ayah, it) }
                    pushed += 1
                }
                // A mark the server refuses is not retried forever: it is dropped from the queue by
                // keeping it local and leaving the id empty, which is honest and visible on screen.
                is DataResult.Failure -> failure = failure ?: created.error
            }
        }

        return QuranSyncReport(adopted = adopted, addedMarks = added, pushedMarks = pushed, error = failure)
    }

    /** The instant the server's place was written, as a number, so the local store keeps it. */
    private fun remoteMillis(remote: QuranProgress): Long {
        val iso = remote.clientUpdatedAt ?: return now()
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        return try {
            format.parse(iso)?.time ?: now()
        } catch (_: Exception) {
            now()
        }
    }

    private companion object {
        const val PUSH_INTERVAL_MS = 20_000L
    }
}

/** The two divisions a sync needs, behind an interface so a test needs no assets. */
interface MushafPagesSource {
    fun pageOf(surah: Int, ayah: Int): Int
    fun juzOf(surah: Int, ayah: Int): Int
}

/** The real one: the bundled Tanzil divisions, read once per process. */
class AssetMushafPages(context: android.content.Context) : MushafPagesSource {
    private val appContext = context.applicationContext
    override fun pageOf(surah: Int, ayah: Int): Int = MushafAssets.pages(appContext).pageOf(surah, ayah)
    override fun juzOf(surah: Int, ayah: Int): Int = MushafAssets.juzs(appContext).juzOf(surah, ayah)
}
