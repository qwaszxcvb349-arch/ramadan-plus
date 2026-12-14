package com.ramadanplus.ui.home

/**
 * What the home screen shows, as plain data with no Android types in it.
 *
 * The screen itself renders this and nothing else, so every decision about what the home says
 * (which prayer is next, how much of the khatma is read, what the deed line reads) is made in
 * [HomeStateBuilder] and can be unit-tested on the JVM.
 *
 * The home screen owns no data. Each block is fed by a source another part of the app owns
 * (see [HomeSources]); when that source is not connected yet the block says so instead of
 * showing a number nobody measured.
 */

/** The stores the home screen reads from. Used to name what is missing, in tests and in reports. */
enum class HomeStore(val labelAr: String) {
    Location("موقعك"),
    PrayerTimes("مواقيت الصلاة"),
    Khatma("تقدم الختمة"),
    Points("سجل النقاط"),
    Deeds("أعمال اليوم"),
}

/** A prayer as the home screen shows it: its label and the instant it starts. */
data class UpcomingPrayer(val labelAr: String, val atEpochMillis: Long)

/** A prayer with its wall-clock time already rendered in the device's time zone. */
data class PrayerTime(val labelAr: String, val atEpochMillis: Long, val clockAr: String)

sealed interface PrayerCard {
    /** The next prayer of today, still ahead. */
    data class Next(val time: PrayerTime) : PrayerCard

    /** Today's prayers are over; [fajrTomorrow] is tomorrow's Fajr when the schedule knows it. */
    data class DayDone(val fajrTomorrow: PrayerTime?) : PrayerCard

    /** A real schedule exists but there are no coordinates to compute it for. */
    data object NeedsLocation : PrayerCard

    /** No prayer-times source is wired in yet. */
    data class NotConnected(val store: HomeStore = HomeStore.PrayerTimes) : PrayerCard
}

/** How far the reader is through the mushaf, as the reading store counts it: pages opened. */
data class KhatmaProgress(
    val pagesRead: Int,
    val pageCount: Int,
    val lastSurahNameAr: String?,
    val lastAyah: Int,
    val lastPage: Int,
)

sealed interface KhatmaCard {
    data class Reading(
        val pagesRead: Int,
        val pageCount: Int,
        val pagesTextAr: String,
        val fraction: Float,
        val lastPlaceAr: String?,
    ) : KhatmaCard

    data class NotConnected(val store: HomeStore = HomeStore.Khatma) : KhatmaCard
}

/**
 * The ledger's totals, as the points store reports them.
 *
 * [topLevel] is true at the top of the server's threshold table, where there is no next level and
 * the card must not promise one.
 */
data class PointsSnapshot(
    val total: Int,
    val level: Int,
    val intoLevel: Int,
    val step: Int,
    val topLevel: Boolean = false,
)

sealed interface PointsCard {
    data class Earned(
        val totalTextAr: String,
        val levelTextAr: String,
        val fraction: Float,
        val toNextTextAr: String,
    ) : PointsCard

    data class NotConnected(val store: HomeStore = HomeStore.Points) : PointsCard
}

/** The deed chosen for a Ramadan day. [done] is null when the store does not track completion. */
data class DailyDeed(
    val textAr: String,
    /**
     * Which day of Ramadan this is, or null when the day is not in Ramadan at all.
     *
     * Null is the honest answer outside the month: the plan has thirty deeds and the store hands
     * one out every day of the year, but "اليوم ١٢ من ٣٠" in Shawwal is a claim about a month that
     * is not happening. The home card says the deed and drops the day counter instead.
     */
    val dayNumber: Int?,
    val totalDays: Int,
    val done: Boolean?,
)

sealed interface DeedCard {
    /** [dayTextAr] is null when the day is outside Ramadan, and the card then shows no counter. */
    data class Today(val textAr: String, val dayTextAr: String?, val done: Boolean?) : DeedCard

    data class NotConnected(val store: HomeStore = HomeStore.Deeds) : DeedCard
}

/** One glance: the date, the next prayer, the khatma, the points, the day's deed. */
/**
 * The supplication of the day: the eighth element of his home screen, and the one that changes.
 *
 * It comes from the app's own sourced catalogue, never from a generator: the text and the citation
 * are the ones the worship tab shows, so the home card cannot quote something the rest of the app
 * would disown. The choice is by day, so it is stable for a day and different the next.
 */
data class DuaCard(val id: String, val titleAr: String, val textAr: String, val sourceAr: String)

/**
 * The first element of his home list: who you are.
 *
 * [initialAr] is the one letter drawn in the circle when there is no picture, taken from the display
 * name rather than invented.
 */
data class ProfileCard(
    val displayName: String,
    val username: String?,
    val friendCode: String?,
) {
    val initialAr: String get() = displayName.trim().take(1)
}

/**
 * How far the person is through today's remembrance.
 *
 * A real count out of a real total, read from the same store the adhkar screen writes: a tile that
 * showed a made-up number would be worse than no tile, and he tests these within seconds.
 */
data class AdhkarCard(
    val titleAr: String,
    val done: Int,
    val total: Int,
) {
    /** «٢ من ٧», with a word rather than a slash: a slash reverses in an Arabic line. */
    val progressTextAr: String
        get() = "${HomeFormat.arabicDigits(done)} من ${HomeFormat.arabicDigits(total)}"
}

data class HomeState(
    val profile: ProfileCard?,
    val dateLineAr: String,
    /**
     * The greeting, which is the second element of his home list.
     *
     * It is Ramadan's own greeting inside Ramadan and a plain welcome outside it: a phone that says
     * «رمضان مبارك» in Sha'ban is a phone that does not know what day it is.
     */
    val greetingAr: String,
    val prayer: PrayerCard,
    val khatma: KhatmaCard,
    val points: PointsCard,
    val deed: DeedCard,
    val dua: DuaCard,
    val adhkar: AdhkarCard? = null,
    /** The 24-hour rule and the next prayer's line, when the app can compute today's schedule. */
    val day: HomeDay? = null,
) {
    /** Which stores this state could not read. Empty means every block has real data behind it. */
    fun missingStores(): List<HomeStore> = buildList {
        when (val card = prayer) {
            is PrayerCard.NeedsLocation -> add(HomeStore.Location)
            is PrayerCard.NotConnected -> add(card.store)
            else -> Unit
        }
        when (val card = khatma) {
            is KhatmaCard.NotConnected -> add(card.store)
            else -> Unit
        }
        when (val card = points) {
            is PointsCard.NotConnected -> add(card.store)
            else -> Unit
        }
        when (val card = deed) {
            is DeedCard.NotConnected -> add(card.store)
            else -> Unit
        }
    }
}

/** Loading on the first frame only; a refresh keeps the last real state on screen. */
sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(val home: HomeState) : HomeUiState
}
