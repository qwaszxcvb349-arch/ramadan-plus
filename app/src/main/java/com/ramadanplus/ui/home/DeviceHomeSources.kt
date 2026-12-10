package com.ramadanplus.ui.home

import android.content.Context
import com.ramadanplus.core.quran.BundledQuranRepository
import com.ramadanplus.core.quran.MushafAssets
import com.ramadanplus.ui.quran.ReadingProgressStore

/**
 * The home screen's wiring on a phone today: the khatma block is real, the other three say they are
 * not connected because the store behind them does not exist yet (see [HomeSources]).
 *
 * The khatma numbers come from the reading store the Quran screens already write, and from the
 * 604-page division bundled in `core:quran`. Nothing is estimated: a page counts once the reader
 * has opened it, which is exactly what that store means by read.
 */
object DeviceHomeSources {

    fun create(context: Context): HomeSources {
        val appContext = context.applicationContext
        return HomeSources(
            prayer = PrayerTimesSource { null },
            khatma = DeviceKhatmaProgress(appContext),
            points = PointsSource { null },
            deed = DeedSource { null },
        )
    }
}

internal class DeviceKhatmaProgress(private val context: Context) : KhatmaProgressSource {

    /** Parsed once per instance: the repository reads the whole mushaf text the first time it is asked. */
    private val quran by lazy { BundledQuranRepository(context) }

    private val pages by lazy { MushafAssets.pages(context) }

    override fun progress(): KhatmaProgress {
        val store = ReadingProgressStore(context)
        val last = store.lastPosition()
        val surahName = last?.let { position ->
            quran.surahs().firstOrNull { it.number == position.surah }?.nameAr
        }
        return KhatmaProgress(
            pagesRead = store.visitedPages().size,
            pageCount = pages.pageCount,
            lastSurahNameAr = surahName,
            lastAyah = last?.ayah ?: 0,
            lastPage = last?.page ?: 0,
        )
    }
}
