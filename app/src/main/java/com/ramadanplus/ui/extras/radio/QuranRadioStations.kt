package com.ramadanplus.ui.extras.radio

/**
 * The stations «إذاعة القرآن» plays, and the rules a stream address has to pass.
 *
 * Plain Kotlin on purpose: no Android import anywhere in this file, so the catalogue and the
 * address rules are covered by a JVM test that runs without a device.
 *
 * The list is bundled rather than fetched, for the same reason the recitation folders are bundled
 * (`docs/DECISIONS.md`): a tap on a station must not wait on a directory call, and a directory
 * that disappears must not empty the screen. Each address was checked on 2026-12-11 and answered
 * `200` with `content-type: audio/mpeg` over https. The source is mp3quran.net's radio directory
 * (https://www.mp3quran.net/api/v3/radios?language=ar), which lists these streams; the app credits
 * it on the screen.
 *
 * Why the host allow-list exists: an Android app targeting 35 refuses cleartext http, so a station
 * whose address redirects to `http://` plays for nobody and looks like a broken button. The two
 * best-known live stations (إذاعة القرآن الكريم من القاهرة and the Saudi one) answer exactly that
 * way today - https in, 302 out to an http edge - so they are left out instead of shipped broken.
 * They go back in the day one of them serves https end to end, or when the app carries a network
 * security config that names them.
 */
data class RadioStation(
    /** Stable id, used as the stored "last station" and as the row's test tag. */
    val id: String,
    /** The reciter's name, in Arabic, as the directory spells it. */
    val nameAr: String,
    /** What this stream is, in one line: مرتل / مجوّد / برواية ورش, or a whole-mushaf loop. */
    val kindAr: String,
    /** The https stream address, played as it stands. */
    val url: String,
) {
    /** "عبد الباسط عبد الصمد - مجوّد" */
    val titleAr: String get() = "$nameAr - $kindAr"
}

object QuranRadioStations {

    /** The one host every bundled stream is served from. */
    const val STREAM_HOST = "backup.qurango.net"

    /** Where the directory is, shown on the screen as the source of the list. */
    const val DIRECTORY_URL = "https://www.mp3quran.net/api/v3/radios?language=ar"

    /**
     * Eleven stations, chosen for range rather than for count: the Egyptian and Saudi reciters a
     * person here is most likely to look for, the two readings that differ from حفص (ورش وقالون),
     * and a مجوّد and a مرتل of the same reciter where both exist.
     */
    val all: List<RadioStation> = listOf(
        RadioStation(
            id = "abdulbasit",
            nameAr = "عبد الباسط عبد الصمد",
            kindAr = "مرتل",
            url = "https://backup.qurango.net/radio/abdulbasit_abdulsamad",
        ),
        RadioStation(
            id = "abdulbasit_mojawwad",
            nameAr = "عبد الباسط عبد الصمد",
            kindAr = "مجوّد",
            url = "https://backup.qurango.net/radio/abdulbasit_abdulsamad_mojawwad",
        ),
        RadioStation(
            id = "abdulbasit_warsh",
            nameAr = "عبد الباسط عبد الصمد",
            kindAr = "برواية ورش",
            url = "https://backup.qurango.net/radio/abdulbasit_abdulsamad_warsh",
        ),
        RadioStation(
            id = "hussary",
            nameAr = "محمود خليل الحصري",
            kindAr = "مرتل",
            url = "https://backup.qurango.net/radio/mahmoud_khalil_alhussary",
        ),
        RadioStation(
            id = "minshawi_mojawwad",
            nameAr = "محمد صديق المنشاوي",
            kindAr = "مجوّد",
            url = "https://backup.qurango.net/radio/mohammed_siddiq_alminshawi_mojawwad",
        ),
        RadioStation(
            id = "mustafa_ismail",
            nameAr = "مصطفى إسماعيل",
            kindAr = "مرتل",
            url = "https://backup.qurango.net/radio/mustafa_ismail",
        ),
        RadioStation(
            id = "jibreel",
            nameAr = "محمد جبريل",
            kindAr = "مرتل",
            url = "https://backup.qurango.net/radio/mohammed_jibreel",
        ),
        RadioStation(
            id = "alhuthaifi_qalon",
            nameAr = "علي الحذيفي",
            kindAr = "برواية قالون",
            url = "https://backup.qurango.net/radio/ali_alhuthaifi_qalon",
        ),
        RadioStation(
            id = "maher",
            nameAr = "ماهر المعيقلي",
            kindAr = "مرتل",
            url = "https://backup.qurango.net/radio/maher",
        ),
        RadioStation(
            id = "sudais",
            nameAr = "عبد الرحمن السديس",
            kindAr = "مرتل",
            url = "https://backup.qurango.net/radio/abdulrahman_alsudaes",
        ),
        RadioStation(
            id = "afasy",
            nameAr = "مشاري العفاسي",
            kindAr = "مرتل",
            url = "https://backup.qurango.net/radio/mishary_alafasi",
        ),
    )

    fun byId(id: String?): RadioStation? = all.firstOrNull { it.id == id }

    /** The station to open on: the stored one when it still exists, else the first. */
    fun starting(id: String?): RadioStation = byId(id) ?: all.first()

    /**
     * Whether [url] is an address this app is willing to hand to the player.
     *
     * https only, and only from the directory's own host: an address from anywhere else would be
     * an unvetted third party in the app's audio path, and http would be refused by the platform
     * anyway, so accepting it would only produce a button that does nothing.
     */
    fun isStreamUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://")) return false
        val withoutScheme = trimmed.removePrefix("https://")
        val host = withoutScheme.substringBefore('/').substringBefore(':').lowercase()
        if (host != STREAM_HOST) return false
        // A host with no path is the directory, not a station.
        return withoutScheme.contains('/') && withoutScheme.substringAfter('/').isNotBlank()
    }
}
