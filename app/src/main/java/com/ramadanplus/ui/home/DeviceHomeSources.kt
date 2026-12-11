package com.ramadanplus.ui.home

import android.content.Context
import com.ramadanplus.ui.worship.HijriMonths
import com.ramadanplus.ui.worship.HijriCalendar
import com.ramadanplus.core.points.PointsEngine
import com.ramadanplus.core.points.RamadanDeedPlan
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.core.quran.BundledQuranRepository
import com.ramadanplus.core.quran.MushafAssets
import com.ramadanplus.prayer.PrayerCityStore
import com.ramadanplus.prayer.PrayerDay
import com.ramadanplus.prayer.PrayerNames
import com.ramadanplus.prayer.PrayerSettingsStore
import com.ramadanplus.ui.duas.DuaRepository
import com.ramadanplus.ui.deeds.DeedsSchedule
import com.ramadanplus.ui.deeds.DeedsStore
import com.ramadanplus.ui.deeds.WorshipController
import com.ramadanplus.ui.quran.ReadingProgressStore
import com.ramadanplus.ui.worship.CityMode
import com.ramadanplus.ui.worship.DeviceLocation
import com.ramadanplus.ui.worship.WorshipCityStore
import com.ramadanplus.ui.worship.resolveCity
import java.util.TimeZone

/**
 * The home screen's wiring on a phone: all four blocks read the same stores the tabs read, so the
 * home card and the tab it links to can never disagree.
 *
 *  - The next prayer comes from the prayer module, with the city resolved exactly as the prayer
 *    screen resolves it (the same saved city, the same last fix, the same nearest-city rule). The
 *    adhan alarm skips sunrise, so this does too: a card that called sunrise the next prayer while
 *    the alarm stayed quiet until Fajr would be telling the person two different things.
 *  - The khatma numbers come from the reading store the Quran screens already write, and from the
 *    604-page division bundled in `core:quran`. Nothing is estimated: a page counts once the
 *    reader has opened it, which is exactly what that store means by read.
 *  - The points and the deed come from the worship loop's own controller, over its own store, so
 *    the number on the card is the number the deeds tab shows.
 */
object DeviceHomeSources {

    fun create(context: Context): HomeSources {
        val appContext = context.applicationContext
        return HomeSources(
            prayer = DevicePrayerTimes(appContext),
            khatma = DeviceKhatmaProgress(appContext),
            points = DevicePoints(appContext),
            deed = DeviceDeed(appContext),
            duas = DeviceDuas(appContext),
        )
    }
}

internal class DevicePrayerTimes(private val context: Context) : PrayerTimesSource {

    private val savedCity = PrayerCityStore(context)
    private val cityStore = WorshipCityStore(context)
    private val prayerSettings = PrayerSettingsStore(context)

    override fun lookup(nowMillis: Long): PrayerLookup {
        val fix = cityStore.lastFix()
            ?: if (DeviceLocation.hasPermission(context)) DeviceLocation.lastFix(context) else null
        val city = resolveCity(cityStore.mode(), fix, savedCity.city())

        val today = PrayerDay.scheduleFor(city, nowMillis, settings = prayerSettings.load(), place = PrayerCityStore(context).place())
        val next = today.all().firstOrNull {
            it.name != PrayerName.SUNRISE && it.epochMillis > nowMillis
        }
        if (next != null) {
            return PrayerLookup.Upcoming(
                UpcomingPrayer(
                    labelAr = PrayerNames.arabic(next.name),
                    atEpochMillis = next.epochMillis,
                ),
            )
        }

        val tomorrow = PrayerDay.scheduleFor(city, nowMillis, dayOffset = 1, settings = prayerSettings.load(), place = PrayerCityStore(context).place())
        return PrayerLookup.DayComplete(
            UpcomingPrayer(
                labelAr = PrayerNames.arabic(PrayerName.FAJR),
                atEpochMillis = tomorrow.fajr,
            ),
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

internal class DevicePoints(private val context: Context) : PointsSource {

    override fun snapshot(): PointsSnapshot {
        val now = System.currentTimeMillis()
        val state = controller().state(now, TimeZone.getDefault().getOffset(now))
        val level = state.level.coerceAtLeast(1)
        val top = level >= PointsEngine.LEVEL_THRESHOLDS.size
        // The bar is progress through the current band of the server's table, so the width of that
        // band is the step. At the top there is no next band, and the screen says so instead of
        // showing a bar that can never fill.
        val step = if (top) {
            1
        } else {
            (PointsEngine.LEVEL_THRESHOLDS[level] - PointsEngine.LEVEL_THRESHOLDS[level - 1])
                .coerceAtLeast(1)
        }
        return PointsSnapshot(
            total = state.totalPoints,
            level = level,
            intoLevel = state.pointsIntoLevel,
            step = step,
            topLevel = top,
        )
    }

    private fun controller(): WorshipController = WorshipController(storage = DeedsStore(context))
}

internal class DeviceDeed(private val context: Context) : DeedSource {

    private val schedule = DeedsSchedule()

    override fun today(nowMillis: Long): DailyDeed {
        val state = controller().state(nowMillis, TimeZone.getDefault().getOffset(nowMillis))
        // The day of Ramadan comes from the Hijri date, which is the thing a person would check.
        // Outside the month there is no such day, so the card shows the deed without a counter
        // rather than a number that would be true of no month.
        val hijri = HijriCalendar.of(nowMillis)
        val ramadanDay = hijri?.takeIf { it.month == HijriMonths.RAMADAN }?.day
        return DailyDeed(
            textAr = state.deed.deed.titleAr,
            dayNumber = ramadanDay,
            totalDays = RamadanDeedPlan.PLAN_SIZE,
            done = state.deedChecked,
        )
    }

    private fun controller(): WorshipController = WorshipController(storage = DeedsStore(context))
}

/**
 * The home card's supplications, from the catalogue bundled in the APK.
 *
 * The same table the worship tab reads, so the card cannot quote something the rest of the app would
 * disown, and the season's rule is [HomeDuaChoice] rather than a second copy of it here.
 */
internal class DeviceDuas(context: Context) : DuaSource {

    private val repository = DuaRepository(context)

    override fun pool(inRamadan: Boolean, lastTenNights: Boolean): List<DuaCard> =
        HomeDuaChoice.pool(repository.items(), inRamadan, lastTenNights).map { dua ->
            DuaCard(id = dua.id, titleAr = dua.title, textAr = dua.text, sourceAr = dua.reference)
        }
}
