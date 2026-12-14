package com.ramadanplus.ui.home

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * What the home screen shows, decided without a device: the builder is pure, so every block is
 * checked against values a real store would report.
 */
class HomeStateBuilderTest {

    private val cairo: TimeZone = TimeZone.getTimeZone("Africa/Cairo")
    private val now: Long = Calendar.getInstance(cairo).apply {
        clear()
        set(2026, Calendar.DECEMBER, 10, 21, 0, 0)
    }.timeInMillis

    private fun at(hour: Int, minute: Int, day: Int = 11): Long = Calendar.getInstance(cairo).apply {
        clear()
        set(2026, Calendar.DECEMBER, day, hour, minute, 0)
    }.timeInMillis

    private fun sources(
        prayer: PrayerTimesSource = PrayerTimesSource { null },
        khatma: KhatmaProgressSource = KhatmaProgressSource { null },
        points: PointsSource = PointsSource { null },
        deed: DeedSource = DeedSource { null },
        duas: DuaSource = DuaSource { _, _ -> emptyList() },
        profile: ProfileSource = ProfileSource { null },
        adhkar: AdhkarSource = AdhkarSource { null },
        dayRule: DayRuleSource = DayRuleSource { null },
    ): HomeSources = HomeSources(
        prayer = prayer,
        khatma = khatma,
        points = points,
        deed = deed,
        duas = duas,
        profile = profile,
        adhkar = adhkar,
        dayRule = dayRule,
    )

    @Test
    fun anEmptyWiringReportsEveryStoreAsMissingAndShowsNoNumber() {
        val state = HomeStateBuilder.build(now, cairo, HomeSources.none())

        assertEquals("الخميس ١٠ ديسمبر", state.dateLineAr)
        assertTrue(state.prayer is PrayerCard.NotConnected)
        assertTrue(state.khatma is KhatmaCard.NotConnected)
        assertTrue(state.points is PointsCard.NotConnected)
        assertTrue(state.deed is DeedCard.NotConnected)
        assertEquals(
            listOf(HomeStore.PrayerTimes, HomeStore.Khatma, HomeStore.Points, HomeStore.Deeds),
            state.missingStores(),
        )
    }

    @Test
    fun theNextPrayerIsShownWithItsClockTime() {
        val fajr = UpcomingPrayer("الفجر", at(5, 4))
        val state = HomeStateBuilder.build(
            now,
            cairo,
            sources(prayer = PrayerTimesSource { PrayerLookup.Upcoming(fajr) }),
        )

        val card = state.prayer as PrayerCard.Next
        assertEquals("الفجر", card.time.labelAr)
        assertEquals(at(5, 4), card.time.atEpochMillis)
        assertEquals("٥:٠٤ ص", card.time.clockAr)
        assertEquals(
            listOf(HomeStore.Khatma, HomeStore.Points, HomeStore.Deeds),
            state.missingStores(),
        )
    }

    @Test
    fun aFinishedDayOffersTomorrowsFajrWhenTheScheduleKnowsIt() {
        val tomorrow = UpcomingPrayer("الفجر", at(5, 6, day = 12))
        val withFajr = HomeStateBuilder.build(
            now,
            cairo,
            sources(prayer = PrayerTimesSource { PrayerLookup.DayComplete(tomorrow) }),
        )
        val done = withFajr.prayer as PrayerCard.DayDone
        assertEquals("٥:٠٦ ص", done.fajrTomorrow?.clockAr)

        val withoutFajr = HomeStateBuilder.build(
            now,
            cairo,
            sources(prayer = PrayerTimesSource { PrayerLookup.DayComplete(null) }),
        )
        assertNull((withoutFajr.prayer as PrayerCard.DayDone).fajrTomorrow)
    }

    @Test
    fun aScheduleWithNoCoordinatesAsksForTheLocationInsteadOfInventingTimes() {
        val state = HomeStateBuilder.build(
            now,
            cairo,
            sources(prayer = PrayerTimesSource { PrayerLookup.NoLocation }),
        )

        assertEquals(PrayerCard.NeedsLocation, state.prayer)
        assertEquals(
            listOf(HomeStore.Location, HomeStore.Khatma, HomeStore.Points, HomeStore.Deeds),
            state.missingStores(),
        )
    }

    @Test
    fun khatmaShowsPagesReadOutOfTheBundledDivision() {
        val progress = KhatmaProgress(
            pagesRead = 123,
            pageCount = 604,
            lastSurahNameAr = "البقرة",
            lastAyah = 5,
            lastPage = 3,
        )
        val state = HomeStateBuilder.build(now, cairo, sources(khatma = { progress }))

        val card = state.khatma as KhatmaCard.Reading
        assertEquals("١٢٣ من ٦٠٤ صفحة", card.pagesTextAr)
        assertEquals(123f / 604f, card.fraction, 0.0001f)
        assertEquals("البقرة ٥", card.lastPlaceAr)
        assertEquals(
            listOf(HomeStore.PrayerTimes, HomeStore.Points, HomeStore.Deeds),
            state.missingStores(),
        )
    }

    @Test
    fun aReaderWhoHasOpenedNothingSeesTheStartLineRatherThanAPlace() {
        val progress = KhatmaProgress(0, 604, lastSurahNameAr = null, lastAyah = 0, lastPage = 0)
        val state = HomeStateBuilder.build(now, cairo, sources(khatma = { progress }))

        val card = state.khatma as KhatmaCard.Reading
        assertEquals("٠ من ٦٠٤ صفحة", card.pagesTextAr)
        assertNull(card.lastPlaceAr)
        assertEquals(0f, card.fraction, 0.0f)
    }

    @Test
    fun aStoreThatOverReportsPagesCannotPushTheBarPastTheEnd() {
        val progress = KhatmaProgress(900, 604, lastSurahNameAr = null, lastAyah = 0, lastPage = 0)
        val state = HomeStateBuilder.build(now, cairo, sources(khatma = { progress }))

        val card = state.khatma as KhatmaCard.Reading
        assertEquals(604, card.pagesRead)
        assertEquals(1f, card.fraction, 0.0f)
    }

    @Test
    fun pointsShowTheLevelTheTotalAndWhatIsLeftForTheNextOne() {
        val snapshot = PointsSnapshot(total = 480, level = 3, intoLevel = 480, step = 500)
        val state = HomeStateBuilder.build(now, cairo, sources(points = { snapshot }))

        val card = state.points as PointsCard.Earned
        assertEquals("٤٨٠ نقطة", card.totalTextAr)
        assertEquals("المستوى ٣", card.levelTextAr)
        assertEquals("باقي ٢٠ نقطة للمستوى ٤", card.toNextTextAr)
        assertEquals(480f / 500f, card.fraction, 0.0001f)
    }

    @Test
    fun atTheTopLevelTheCardSaysSoInsteadOfPromisingANextOne() {
        val snapshot = PointsSnapshot(
            total = 10_400,
            level = 13,
            intoLevel = 400,
            step = 1,
            topLevel = true,
        )
        val state = HomeStateBuilder.build(now, cairo, sources(points = { snapshot }))

        val card = state.points as PointsCard.Earned
        assertEquals("١٠٤٠٠ نقطة", card.totalTextAr)
        assertEquals("المستوى ١٣", card.levelTextAr)
        assertEquals("أعلى مستوى", card.toNextTextAr)
        assertEquals(1f, card.fraction, 0.0f)
    }

    @Test
    fun aLevelStepOfZeroIsClampedInsteadOfDividingByZero() {
        val snapshot = PointsSnapshot(total = 0, level = 1, intoLevel = 0, step = 0)
        val state = HomeStateBuilder.build(now, cairo, sources(points = { snapshot }))

        val card = state.points as PointsCard.Earned
        assertEquals("المستوى ١", card.levelTextAr)
        assertEquals(0f, card.fraction, 0.0f)
    }

    @Test
    fun theDayDeedCarriesItsDayNumberAndTheStoresText() {
        val deed = DailyDeed(
            textAr = "أفطر صائمًا",
            dayNumber = 12,
            totalDays = 30,
            done = false,
        )
        val state = HomeStateBuilder.build(now, cairo, sources(deed = { deed }))

        val card = state.deed as DeedCard.Today
        assertEquals("أفطر صائمًا", card.textAr)
        assertEquals("اليوم ١٢ من ٣٠", card.dayTextAr)
        assertEquals(false, card.done)
    }

    @Test
    fun aDeedDayOutsideTheMonthShowsNoCounterRatherThanAClampedOne() {
        // "اليوم ٣٠ من ٣٠" would have been a claim about a day that does not exist. The deed still
        // draws; the day counter is the part that goes away.
        val deed = DailyDeed(textAr = "اذكر الله", dayNumber = 40, totalDays = 30, done = null)
        val state = HomeStateBuilder.build(now, cairo, sources(deed = { deed }))

        val card = state.deed as DeedCard.Today
        assertEquals("اذكر الله", card.textAr)
        assertNull("no day counter for a day that is not in Ramadan", card.dayTextAr)
    }

    @Test
    fun aDeedOutsideRamadanKeepsItsTextAndLosesTheDayNumber() {
        val deed = DailyDeed(textAr = "اذكر الله", dayNumber = null, totalDays = 30, done = false)
        val state = HomeStateBuilder.build(now, cairo, sources(deed = { deed }))

        val card = state.deed as DeedCard.Today
        assertEquals("اذكر الله", card.textAr)
        assertNull(card.dayTextAr)
        assertEquals(false, card.done)
    }

    @Test
    fun everyBlockIsFedIndependentlySoOneMissingStoreDoesNotBlankTheRest() {
        val progress = KhatmaProgress(302, 604, "الكهف", 10, 293)
        val state = HomeStateBuilder.build(now, cairo, sources(khatma = { progress }))

        val card = state.khatma as KhatmaCard.Reading
        assertEquals("٣٠٢ من ٦٠٤ صفحة", card.pagesTextAr)
        assertEquals("الكهف ١٠", card.lastPlaceAr)
        assertEquals(
            listOf(HomeStore.PrayerTimes, HomeStore.Points, HomeStore.Deeds),
            state.missingStores(),
        )
    }

    @Test
    fun `the dua of the day is the same all day and different the next`() {
        val zone = java.util.TimeZone.getTimeZone("Africa/Cairo")
        fun at(hour: Int, day: Int): Long {
            val c = java.util.Calendar.getInstance(zone)
            c.clear()
            c.set(2026, java.util.Calendar.DECEMBER, day, hour, 0, 0)
            return c.timeInMillis
        }
        // A pool of three, the way the bundled catalogue gives one on a phone. The unwired fallback
        // is checked separately below: it is three supplications in the code, and only one of them
        // belongs on an ordinary December day, so it cannot promise variety.
        val pool = listOf("a", "b", "c").map { DuaCard(id = it, titleAr = "عنوان $it", textAr = "نص $it", sourceAr = "مرجع $it") }
        val wired = sources(duas = DuaSource { _, _ -> pool })
        val morning = HomeStateBuilder.build(at(6, 11), zone, wired).dua
        val evening = HomeStateBuilder.build(at(22, 11), zone, wired).dua
        val nextDay = HomeStateBuilder.build(at(6, 12), zone, wired).dua

        assertEquals("one day, one dua", morning.id, evening.id)
        assertNotEquals("the next day brings another", morning.id, nextDay.id)
        assertTrue("the words are the catalogue's own", morning.textAr.isNotBlank())
        assertTrue("and its citation is shown with it", morning.sourceAr.isNotBlank())

        val unwired = HomeStateBuilder.build(at(6, 11), zone, HomeSources.none()).dua
        assertTrue("with nothing wired in the card still quotes a real supplication", unwired.textAr.isNotBlank())
        assertNotEquals("and not one whose season has passed", "dua_qadr", unwired.id)
    }

    @Test
    fun `the greeting is Ramadan's only inside Ramadan`() {
        val zone = java.util.TimeZone.getTimeZone("Africa/Cairo")
        // 1 Ramadan 1448 falls in February 2027 by this app's own Hijri table; December 2026 is
        // Jumada, so the home screen must not greet anyone with Ramadan outside it.
        val december = HomeStateBuilder.build(
            java.util.Calendar.getInstance(zone).apply { clear(); set(2026, 11, 11, 9, 0, 0) }.timeInMillis,
            zone,
            HomeSources.none(),
        )
        assertEquals("أهلاً بك", december.greetingAr)
    }

    @Test
    fun theCardComesFromTheSeasonsPoolWhenOneIsWiredIn() {
        val fromCatalogue = DuaCard(id = "food_1", titleAr = "دعاء الطعام", textAr = "نص", sourceAr = "مرجع")
        var askedInRamadan: Boolean? = null
        var askedLastTen: Boolean? = null
        val state = HomeStateBuilder.build(
            at(6, 11),
            cairo,
            sources(
                duas = DuaSource { inRamadan, lastTen ->
                    askedInRamadan = inRamadan
                    askedLastTen = lastTen
                    listOf(fromCatalogue)
                },
            ),
        )

        assertEquals("the card is the catalogue's duaa, not the built-in fallback", "food_1", state.dua.id)
        assertEquals("December is not Ramadan", false, askedInRamadan)
        assertEquals("and not the last ten nights", false, askedLastTen)
    }

    @Test
    fun theProfileBlockIsTheServerConfirmedIdentityOrNothingAtAll() {
        val nothing = HomeStateBuilder.build(now, cairo, HomeSources.none())
        assertNull("with nothing confirmed the block must be absent, not a placeholder", nothing.profile)

        val confirmed = ProfileCard(displayName = "أحمد", username = "ahmed", friendCode = "DW7UJR")
        val state = HomeStateBuilder.build(now, cairo, sources(profile = ProfileSource { confirmed }))

        assertEquals("أحمد", state.profile?.displayName)
        assertEquals("the circle takes the first letter of the name", "أ", state.profile?.initialAr)
        assertEquals("ahmed", state.profile?.username)
    }

    @Test
    fun `the remembrance tile carries the real count out of the real total, with a word not a slash`() {
        val state = HomeStateBuilder.build(
            now,
            cairo,
            sources(adhkar = AdhkarSource { AdhkarCard(titleAr = "أذكار الصباح", done = 2, total = 7) }),
        )

        val card = state.adhkar
        assertEquals("أذكار الصباح", card?.titleAr)
        assertEquals(2, card?.done)
        assertEquals(7, card?.total)
        // A slash reverses inside an Arabic line; a word cannot.
        assertEquals("٢ من ٧", card?.progressTextAr)
    }

    @Test
    fun `a count past the total is clamped, and a missing store draws no tile at all`() {
        val clamped = HomeStateBuilder.build(
            now,
            cairo,
            sources(adhkar = AdhkarSource { AdhkarCard(titleAr = "أذكار المساء", done = 9, total = 7) }),
        )
        assertEquals(7, clamped.adhkar?.done)

        val missing = HomeStateBuilder.build(now, cairo, sources())
        assertNull("no store means no tile, not a zero", missing.adhkar)
    }
    @Test
    fun theDayRuleReachesTheStateWithTheNextPrayerAndItsIqama() {
        // The rule is the home screen's spine, so the builder has to carry it, not the screen compute
        // it: a rule built in the composable could drift from the timetable the alarm reads.
        val rule = PrayerDayRule.of(
            times = listOf("الفجر" to 305, "الظهر" to 705, "العصر" to 900, "المغرب" to 1005, "العشاء" to 1130),
            nowMinute = 720,
        )
        val day = HomeDay(
            rule = rule,
            nextNameAr = "العصر",
            nextTimeAr = "٠٣:٠٠",
            nextIqamaAr = "الإقامة ٠٣:١٠",
        )
        val state = HomeStateBuilder.build(now, cairo, sources(dayRule = { day }))

        assertEquals(day, state.day)
        assertEquals("العصر", state.day?.nextNameAr)
        assertEquals(720, state.day?.rule?.nowMinute)
    }

    @Test
    fun aPhoneWithNoCoordinatesGetsNoRuleSoTheHeroCardStillDraws() {
        // null is "cannot compute", never an empty rule: an empty rule draws a day with no prayers.
        val state = HomeStateBuilder.build(now, cairo, sources(dayRule = { null }))

        assertNull(state.day)
    }
}
