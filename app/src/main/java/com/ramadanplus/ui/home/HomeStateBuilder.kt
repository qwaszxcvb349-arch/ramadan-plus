package com.ramadanplus.ui.home

import java.util.TimeZone
import com.ramadanplus.ui.worship.roundUpToMinute

/**
 * Turns what the sources report into the one state the screen renders.
 *
 * Pure: no Android, no clock, no disk. The caller passes the moment and the zone, so a test can
 * pin any day and any time. Every branch that shows a number checks the number first (a store that
 * reports more pages than the mushaf has, or a level step of zero, cannot produce a bar past 100%).
 */
object HomeStateBuilder {

    fun build(nowMillis: Long, zone: TimeZone, sources: HomeSources): HomeState = HomeState(
        profile = sources.profile.profile(),
        dateLineAr = HomeFormat.dateLine(nowMillis, zone),
        greetingAr = greeting(nowMillis, zone),
        prayer = prayerCard(nowMillis, zone, sources.prayer),
        day = sources.dayRule.day(nowMillis),
        khatma = khatmaCard(sources.khatma),
        points = pointsCard(sources.points),
        deed = deedCard(nowMillis, sources.deed),
        dua = duaOfTheDay(nowMillis, zone, sources.duas),
        adhkar = sources.adhkar.today()?.let { card ->
            // A store that reports more done than it has is a store with a bug; the bar must not
            // read past its end because of it.
            card.copy(done = card.done.coerceIn(0, card.total.coerceAtLeast(0)))
        },
    )

    /**
     * The day's supplication, chosen by the calendar day rather than by a random number.
     *
     * A person who opens the app twice in one evening must read the same dua both times, and one who
     * opens it tomorrow must read a different one; a random pick fails both.
     */
    /** Ramadan's greeting inside Ramadan, a plain welcome outside it. */
    private fun greeting(nowMillis: Long, zone: TimeZone): String {
        val hijri = com.ramadanplus.ui.worship.HijriCalendar.of(nowMillis, zone)
        return if (hijri?.month == 9) "رمضان مبارك" else "أهلاً بك"
    }

    /**
     * The day's supplication, out of the season's pool.
     *
     * The pool is filtered first ([HomeDuaChoice]) so a duaa for the last ten nights cannot appear in
     * December, and only then chosen by the day. When nothing is wired in, the three supplications
     * that ship in the code are the pool: the card is never empty, and never invents one.
     */
    private fun duaOfTheDay(nowMillis: Long, zone: TimeZone, source: DuaSource): DuaCard {
        val hijri = com.ramadanplus.ui.worship.HijriCalendar.of(nowMillis, zone)
        val inRamadan = hijri?.month == 9
        val lastTenNights = inRamadan && (hijri?.day ?: 0) >= 21
        val calendar = java.util.Calendar.getInstance(zone).apply { timeInMillis = nowMillis }
        val day = calendar.get(java.util.Calendar.DAY_OF_YEAR)
        val pool = source.pool(inRamadan, lastTenNights)
        if (pool.isNotEmpty()) {
            return pool[Math.floorMod(day, pool.size)]
        }
        val fallback = com.ramadanplus.ui.adhkar.RamadanWorshipCatalog.duas
            .filter { HomeDuaChoice.fallbackFits(it.id, inRamadan, lastTenNights) }
            .ifEmpty { com.ramadanplus.ui.adhkar.RamadanWorshipCatalog.duas }
        val picked = fallback[Math.floorMod(day, fallback.size)]
        return DuaCard(
            id = picked.id,
            titleAr = picked.title,
            textAr = picked.text,
            sourceAr = picked.source,
        )
    }

    private fun prayerCard(nowMillis: Long, zone: TimeZone, source: PrayerTimesSource): PrayerCard =
        when (val lookup = source.lookup(nowMillis)) {
            null -> PrayerCard.NotConnected()
            PrayerLookup.NoLocation -> PrayerCard.NeedsLocation
            is PrayerLookup.Upcoming -> PrayerCard.Next(timeOf(lookup.prayer, zone))
            is PrayerLookup.DayComplete -> PrayerCard.DayDone(lookup.fajrTomorrow?.let { timeOf(it, zone) })
        }

    private fun khatmaCard(source: KhatmaProgressSource): KhatmaCard {
        val progress = source.progress() ?: return KhatmaCard.NotConnected()
        val pageCount = progress.pageCount.coerceAtLeast(1)
        val read = progress.pagesRead.coerceIn(0, pageCount)
        val lastPlace = progress.lastSurahNameAr?.takeIf { it.isNotBlank() }?.let { name ->
            "$name ${HomeFormat.arabicDigits(progress.lastAyah.coerceAtLeast(0))}"
        }
        return KhatmaCard.Reading(
            pagesRead = read,
            pageCount = pageCount,
            pagesTextAr = "${HomeFormat.arabicDigits(read)} من ${HomeFormat.arabicDigits(pageCount)} صفحة",
            fraction = read.toFloat() / pageCount.toFloat(),
            lastPlaceAr = lastPlace,
        )
    }

    private fun pointsCard(source: PointsSource): PointsCard {
        val snapshot = source.snapshot() ?: return PointsCard.NotConnected()
        if (snapshot.topLevel) {
            return PointsCard.Earned(
                totalTextAr = "${HomeFormat.arabicDigits(snapshot.total.coerceAtLeast(0))} نقطة",
                levelTextAr = "المستوى ${HomeFormat.arabicDigits(snapshot.level.coerceAtLeast(1))}",
                fraction = 1f,
                toNextTextAr = "أعلى مستوى",
            )
        }
        val step = snapshot.step.coerceAtLeast(1)
        val intoLevel = snapshot.intoLevel.coerceIn(0, step)
        return PointsCard.Earned(
            totalTextAr = "${HomeFormat.arabicDigits(snapshot.total.coerceAtLeast(0))} نقطة",
            levelTextAr = "المستوى ${HomeFormat.arabicDigits(snapshot.level.coerceAtLeast(1))}",
            fraction = intoLevel.toFloat() / step.toFloat(),
            toNextTextAr = "باقي ${HomeFormat.arabicDigits(step - intoLevel)} نقطة للمستوى " +
                HomeFormat.arabicDigits(snapshot.level.coerceAtLeast(1) + 1),
        )
    }

    private fun deedCard(nowMillis: Long, source: DeedSource): DeedCard {
        val deed = source.today(nowMillis) ?: return DeedCard.NotConnected()
        val totalDays = deed.totalDays.coerceAtLeast(1)
        val day = deed.dayNumber
        return DeedCard.Today(
            textAr = deed.textAr,
            dayTextAr = if (day != null && day in 1..totalDays) {
                "اليوم ${HomeFormat.arabicDigits(day)} من ${HomeFormat.arabicDigits(totalDays)}"
            } else {
                null
            },
            done = deed.done,
        )
    }

    private fun timeOf(prayer: UpcomingPrayer, zone: TimeZone): PrayerTime = PrayerTime(
        labelAr = prayer.labelAr,
        // The printed minute, not the raw instant: the card prints the time and counts down to it,
        // and if the countdown targets the raw instant the two disagree for up to 59 seconds - the
        // card shows a time still in the future while the countdown already reads zero. The alarm
        // is untouched; it fires at the exact instant the schedule holds.
        atEpochMillis = roundUpToMinute(prayer.atEpochMillis),
        clockAr = HomeFormat.clock(roundUpToMinute(prayer.atEpochMillis), zone),
    )
}
