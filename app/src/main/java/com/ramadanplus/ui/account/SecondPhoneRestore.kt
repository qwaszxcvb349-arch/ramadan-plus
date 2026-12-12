package com.ramadanplus.ui.account

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.SyncSnapshot
import com.ramadanplus.ui.quran.QuranSyncReport

/**
 * What came back when this phone signed in to an account that already had a life.
 *
 * A person who signs in on a second phone has to be able to see that their progress came with them,
 * or they will assume it is gone. So the restore reports what it found rather than returning quietly.
 */
data class RestoreSummary(
    val adoptedPosition: String? = null,
    val addedMarks: Int = 0,
    val points: Int? = null,
    val fajrDays: Int? = null,
    val khatmaPagesPerDay: Int? = null,
    val failed: String? = null,
) {
    /** One Arabic sentence for the account screen, or null when there was nothing to say. */
    fun sentenceAr(): String? {
        if (failed != null) return failed
        val parts = buildList {
            adoptedPosition?.let { add("مكانك في القرآن: $it") }
            if (addedMarks > 0) add("$addedMarks علامة")
            points?.takeIf { it > 0 }?.let { add("$it نقطة") }
            fajrDays?.takeIf { it > 0 }?.let { add("$it يوم فجر") }
            khatmaPagesPerDay?.let { add("خطة ختمة $it صفحة في اليوم") }
        }
        if (parts.isEmpty()) return null
        return "رجّعنا من حسابك: " + parts.joinToString("، ") + "."
    }
}

/**
 * The restore a sign-in runs, so a new phone is not an empty app.
 *
 * Two sources, because the account is split in two places on the server: `GET /sync` carries the
 * account-level facts (points, Fajr days, the khatma plan), and the Quran area has its own merge with
 * its own conflict rule - the later write wins - which already lives in `QuranSync.pull()` and is
 * reused here rather than reimplemented. A second implementation would be a second set of rules about
 * whose reading place wins, which is exactly the kind of quiet disagreement this project keeps having
 * to undo.
 *
 * Both are functions rather than objects so a test needs no server and no store.
 */
class SecondPhoneRestore(
    private val sync: suspend () -> DataResult<SyncSnapshot>,
    private val pullQuran: suspend () -> QuranSyncReport,
) {

    suspend fun restore(): RestoreSummary {
        var adopted: String? = null
        var marks = 0
        var failure: DataError? = null

        val quran = pullQuran()
        quran.adopted?.let { position -> adopted = "سورة ${position.surah}، آية ${position.ayah}" }
        marks = quran.addedMarks
        failure = quran.error

        var points: Int? = null
        var fajrDays: Int? = null
        var khatma: Int? = null
        when (val answer = sync()) {
            is DataResult.Success -> {
                points = answer.value.me.points
                fajrDays = answer.value.fajrDays
                khatma = answer.value.khatma?.pagesPerDay
            }
            is DataResult.Failure -> failure = failure ?: answer.error
        }

        return RestoreSummary(
            adoptedPosition = adopted,
            addedMarks = marks,
            points = points,
            fajrDays = fajrDays,
            khatmaPagesPerDay = khatma,
            failed = failure?.let { "الحساب اتسجّل، بس مش قادرين نجيب كل حاجة من السيرفر دلوقتي." },
        )
    }
}
