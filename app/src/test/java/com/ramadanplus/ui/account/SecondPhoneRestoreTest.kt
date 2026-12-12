package com.ramadanplus.ui.account

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.SyncDeed
import com.ramadanplus.data.api.SyncKhatma
import com.ramadanplus.data.api.SyncRewards
import com.ramadanplus.data.api.SyncSnapshot
import com.ramadanplus.data.model.Counters
import com.ramadanplus.data.model.QuranProgress
import com.ramadanplus.data.model.User
import com.ramadanplus.ui.quran.QuranSyncReport
import com.ramadanplus.ui.quran.ReadingProgressStore.LastPosition
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a sign-in brings back on a second phone.
 *
 * The restore has one rule worth testing above all: it must never return quietly. A phone that says
 * nothing after a sign-in reads as a phone that lost the account, so a summary is produced whenever
 * there is anything to say, and a failure is said out loud instead of being swallowed.
 */
class SecondPhoneRestoreTest {

    private fun snapshot(points: Int = 40, fajr: Int = 1, khatmaPages: Int? = 20) = SyncSnapshot(
        me = User(
            id = "u1", displayName = "عينة", username = null, avatarUrl = null, bio = null,
            level = 1, points = points, pointsToNextLevel = 60, badgesCount = 0,
            friendCode = "ABC123", accountType = "email", createdAt = "2026-12-12T08:00:00Z",
        ),
        counters = Counters(friends = 0, fajrDays = fajr, bookmarks = 1),
        settings = null,
        progress = QuranProgress(2, 185, 28, 2, "2026-12-12T07:00:00Z"),
        bookmarks = emptyList(),
        bookmarksTotal = 1,
        khatma = khatmaPages?.let { SyncKhatma("k1", it, "2026-12-12", "active", null) },
        fajrDays = fajr,
        daily = emptyList<SyncDeed>(),
        rewards = SyncRewards(),
        cursor = "c1",
        serverTime = "2026-12-12T08:11:32.514Z",
    )

    @Test
    fun `a second phone reports the place, the marks, the points and the khatma`() = runBlocking {
        val restore = SecondPhoneRestore(
            sync = { DataResult.Success(snapshot()) },
            pullQuran = { QuranSyncReport(adopted = LastPosition(2, 185, 28), addedMarks = 3) },
        )

        val summary = restore.restore()
        val sentence = summary.sentenceAr()!!

        assertEquals("سورة 2، آية 185", summary.adoptedPosition)
        assertEquals(3, summary.addedMarks)
        assertEquals(40, summary.points)
        assertTrue("was: $sentence", sentence.contains("مكانك في القرآن"))
        assertTrue("was: $sentence", sentence.contains("3 علامة"))
        assertTrue("was: $sentence", sentence.contains("40 نقطة"))
        assertTrue("was: $sentence", sentence.contains("خطة ختمة 20"))
    }

    @Test
    fun `an account with nothing yet says nothing rather than inventing a restore`() = runBlocking {
        val restore = SecondPhoneRestore(
            sync = { DataResult.Success(snapshot(points = 0, fajr = 0, khatmaPages = null)) },
            pullQuran = { QuranSyncReport() },
        )

        val summary = restore.restore()

        assertNull(summary.adoptedPosition)
        assertEquals(0, summary.addedMarks)
        // Zero points and no khatma are not worth a sentence: "restored 0 points" would be the
        // screen claiming a restore that restored nothing.
        assertNull(summary.sentenceAr())
    }

    @Test
    fun `a failed sync is said out loud, and the Quran half still counts`() = runBlocking {
        val restore = SecondPhoneRestore(
            sync = { DataResult.Failure(DataError.Transport("no route to host")) },
            pullQuran = { QuranSyncReport(adopted = LastPosition(1, 1, 1), addedMarks = 1) },
        )

        val summary = restore.restore()

        assertEquals(1, summary.addedMarks)
        assertEquals("سورة 1، آية 1", summary.adoptedPosition)
        assertTrue(summary.sentenceAr()!!.contains("مش قادرين نجيب كل حاجة"))
    }

    @Test
    fun `a failed Quran pull does not stop the account facts`() = runBlocking {
        val restore = SecondPhoneRestore(
            sync = { DataResult.Success(snapshot(points = 7)) },
            pullQuran = { QuranSyncReport(error = DataError.Transport("no route")) },
        )

        val summary = restore.restore()

        assertEquals(7, summary.points)
        assertTrue(summary.sentenceAr()!!.contains("مش قادرين نجيب كل حاجة"))
    }
}
