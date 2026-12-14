package com.ramadanplus.ui.home

import android.content.Context
import com.ramadanplus.ui.worship.HijriMonths
import com.ramadanplus.ui.worship.HijriCalendar
import com.ramadanplus.core.points.PointsEngine
import com.ramadanplus.core.points.RamadanDeedPlan
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.core.quran.BundledQuranRepository
import com.ramadanplus.core.quran.MushafAssets
import com.ramadanplus.prayer.PrayerDay
import com.ramadanplus.prayer.PrayerNames
import com.ramadanplus.prayer.PrayerSettingsStore
import com.ramadanplus.ui.account.IdentityCache
import com.ramadanplus.ui.duas.DuaRepository
import com.ramadanplus.ui.deeds.DeedsSchedule
import com.ramadanplus.ui.deeds.DeedsStore
import com.ramadanplus.ui.deeds.WorshipController
import com.ramadanplus.ui.quran.ReadingProgressStore
import com.ramadanplus.ui.worship.IqamaStore
import com.ramadanplus.ui.worship.anchorFor
import com.ramadanplus.ui.worship.iqamaMillis
import com.ramadanplus.ui.worship.prayerClockTime
import com.ramadanplus.ui.worship.roundUpToMinute
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
            profile = DeviceProfile(appContext),
            adhkar = DeviceAdhkar(appContext),
            dayRule = DeviceDayRule(appContext),
        )
    }
}

internal class DevicePrayerTimes(private val context: Context) : PrayerTimesSource {

    private val prayerSettings = PrayerSettingsStore(context)

    override fun lookup(nowMillis: Long): PrayerLookup {
        // One anchor, resolved exactly as the timetable and the alarm resolve it. The card used to
        // resolve its own city and read a place written by another screen, so with nothing settled
        // it drew Cairo's Fajr while the alarm was set from the phone's real position.
        val anchor = anchorFor(context)
        if (!anchor.settled) return PrayerLookup.NoLocation
        val city = anchor.city

        val today = PrayerDay.scheduleFor(city, nowMillis, settings = prayerSettings.load(), place = anchor.place)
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

        val tomorrow = PrayerDay.scheduleFor(city, nowMillis, dayOffset = 1, settings = prayerSettings.load(), place = anchor.place)
        return PrayerLookup.DayComplete(
            UpcomingPrayer(
                labelAr = PrayerNames.arabic(PrayerName.FAJR),
                atEpochMillis = tomorrow.fajr,
            ),
        )
    }
}


/**
 * Today as the rule the home screen is built around.
 *
 * It reads the same schedule the timetable and the adhan alarm read, from the same anchor, so the
 * rule and the worship screen can never show two different Dhuhrs. Nothing here is fetched: the five
 * times are the computed ones, the iqama is the offset the person set, and the tick is the clock.
 */
internal class DeviceDayRule(private val context: Context) : DayRuleSource {

    private val prayerSettings = PrayerSettingsStore(context)
    private val iqamaStore = IqamaStore(context)

    override fun day(nowMillis: Long): HomeDay? {
        val anchor = anchorFor(context)
        if (!anchor.settled) return null
        val zone = TimeZone.getDefault()
        val today = PrayerDay.scheduleFor(
            anchor.city,
            nowMillis,
            settings = prayerSettings.load(),
            place = anchor.place,
        )
        val minuteOfDay: (Long) -> Int = { millis ->
            val at = Calendar.getInstance(zone).apply { timeInMillis = millis }
            at.get(Calendar.HOUR_OF_DAY) * 60 + at.get(Calendar.MINUTE)
        }
        val prayers = today.all().filter { it.name != PrayerName.SUNRISE }
        // Rounded up to the printed minute, the way the timetable prints it. The rule used to truncate
        // and printed ١١:٤٤ for the Dhuhr the timetable printed ١١:٤٥ - one minute apart on the same
        // prayer, with the iqama already following the rounded time. One reading of one instant now.
        val rule = PrayerDayRule.of(
            times = prayers.map {
                PrayerNames.arabic(it.name) to minuteOfDay(roundUpToMinute(it.epochMillis))
            },
            nowMinute = minuteOfDay(nowMillis),
        )
        val next = prayers.firstOrNull { it.epochMillis > nowMillis }
        val offsets = iqamaStore.offsets()
        val iqamaAr = next
            ?.let { prayer -> offsets.minutesFor(prayer.name)?.let { prayer to iqamaMillis(prayer.epochMillis, it) } }
            ?.let { (_, at) -> PrayerSlot(name = "", minuteOfDay = minuteOfDay(at)).clockAr }
        return HomeDay(
            rule = rule,
            nextNameAr = next?.let { PrayerNames.arabic(it.name) },
            nextTimeAr = next?.let { prayer -> prayerClockTime(prayer.epochMillis, zone) },
            nextIqamaAr = iqamaAr?.let { "الإقامة $it" },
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

/**
 * Who the person is: the last identity the server confirmed, with a refresh behind it.
 *
 * The read is synchronous and comes from the cache, so the home screen never waits on the network to
 * say your own name. The refresh runs on a background coroutine and writes what the server answers,
 * so the next open shows the newer name; when the network or the server is down, the block keeps
 * showing the last confirmed identity rather than disappearing or inventing one.
 */
internal class DeviceProfile(private val context: Context) : ProfileSource {

    private val cache = IdentityCache(context)

    override fun profile(): ProfileCard? {
        refresh()
        return cache.read()?.let { identity ->
            ProfileCard(
                displayName = identity.displayName,
                username = identity.username,
                friendCode = identity.friendCode,
            )
        }
    }

    private fun refresh() {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val accounts = com.ramadanplus.ui.nav.AppDeps.data(appContext).accounts
            when (val answer = accounts.me()) {
                is com.ramadanplus.data.DataResult.Success -> {
                    val user = answer.value.user
                    IdentityCache(appContext).save(
                        displayName = user.displayName,
                        username = user.username?.takeIf { it.isNotBlank() },
                        friendCode = user.friendCode?.takeIf { it.isNotBlank() },
                        accountType = user.accountType.takeIf { it.isNotBlank() },
                    )
                }
                // A failure leaves the cache alone on purpose: the last confirmed identity is better
                // than an empty block, and it is never replaced by a guess.
                is com.ramadanplus.data.DataResult.Failure -> Unit
            }
        }
    }
}

/**
 * Today's remembrance as the adhkar screen counts it.
 *
 * The same store, the same day key and the same "done" rule the adhkar screen uses, so the tile and
 * the screen can never disagree. Which session it reports depends on the hour: the morning set
 * before the afternoon, the evening set after it, and the post-prayer set never - that one belongs
 * to a prayer rather than to a time of day.
 */
internal class DeviceAdhkar(private val context: Context) : AdhkarSource {

    private val store = com.ramadanplus.ui.adhkar.AdhkarStore(context)
    private val repository by lazy { com.ramadanplus.ui.adhkar.AdhkarRepository(context) }

    override fun today(): AdhkarCard {
        val time = com.ramadanplus.ui.adhkar.AdhkarTime.forHour(
            java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
        )
        val items = repository.items()
        val progress = com.ramadanplus.ui.adhkar.AdhkarProgress.forDay(store.todayKey(), store.load())
        val session = com.ramadanplus.ui.adhkar.AdhkarCatalog.itemsFor(items, time)
        return AdhkarCard(
            titleAr = time.titleAr,
            done = progress.doneCount(time, session),
            total = session.size,
        )
    }
}
