package com.ramadanplus.core.recitation

/**
 * Where a reciter's per-ayah audio comes from.
 *
 * [CDN] is cdn.islamic.network (AlQuran Cloud). Its terms were read on 2026-12-10: free, no key,
 * per-ayah audio, personal and educational use, recitations stay the reciters' copyright.
 * [EVERYAYAH] is everyayah.com, which publishes no terms at all, so those entries are catalogued
 * but kept out of the picker until the product owner accepts that.
 */
enum class AudioSource { CDN, EVERYAYAH }

/**
 * One reciter. Every entry was verified on 2026-12-10 by fetching real per-ayah audio and
 * confirming it was audio/mpeg; [verifiedAyah] is the file that was fetched.
 *
 * [quranComRecitationId] is set when Quran.com publishes word-by-word timings for this recitation.
 * Those entries get word-level highlighting; everything else is ayah-level only.
 */
data class Reciter(
    val id: String,
    val nameArabic: String,
    /** Null when no source grounds this reciter's country. The picker then shows no country. */
    val countryArabic: String? = null,
    val source: AudioSource,
    val folder: String,
    val bitrateKbps: Int,
    val verifiedAyah: String,
    val quranComRecitationId: Int? = null,
) {
    val hasWordTimings: Boolean get() = quranComRecitationId != null

    /**
     * The ayah's audio for this reciter. When the reciter has word timings this is the recording
     * those timings belong to, worked out locally; otherwise it is the reciter's own source.
     */
    fun ayahAudioUrl(surah: Int, ayah: Int): String {
        val timingUrl = quranComRecitationId?.let { timingAudioUrl(it, surah, ayah) }
        return timingUrl ?: audioUrl(globalAyahNumber(surah, ayah))
    }

    /** Per-ayah audio URL from this reciter's own source. */
    fun audioUrl(ayahNumber: Int): String = when (source) {
        AudioSource.CDN -> "https://cdn.islamic.network/quran/audio/$bitrateKbps/$folder/$ayahNumber.mp3"
        AudioSource.EVERYAYAH -> "https://everyayah.com/data/$folder/" + ayahPath(ayahNumber) + ".mp3"
    }
}

/** everyayah file naming: surah and ayah zero-padded to three digits, e.g. 2:255 is 002255. */
fun ayahPath(ayahNumber: Int): String {
    val surah = SURAH_START_AYAH.indexOfLast { it <= ayahNumber } + 1
    val ayah = ayahNumber - SURAH_START_AYAH[surah - 1] + 1
    return "%03d%03d".format(surah, ayah)
}

/** First ayah number of each surah, derived from the standard ayah counts. */
val SURAH_START_AYAH: IntArray = run {
    val counts = intArrayOf(
        7,286,200,176,120,165,206,75,129,109,123,111,43,52,99,128,111,110,98,135,112,78,118,64,77,
        227,93,88,69,60,34,30,73,54,45,83,182,88,75,85,54,53,89,59,37,35,38,29,18,45,60,49,62,55,78,
        96,29,22,24,13,14,11,11,18,12,12,30,52,52,44,28,28,20,56,40,31,50,40,46,42,29,19,36,25,22,17,
        19,26,30,20,15,21,11,8,8,19,5,8,8,11,11,8,3,9,5,4,7,3,6,3,5,4,5,6,
    )
    IntArray(counts.size) { i -> if (i == 0) 1 else 1 + counts.take(i).sum() }
}

/** Global ayah number (1..6236) for a surah and an ayah inside it. */
fun globalAyahNumber(surah: Int, ayah: Int): Int = SURAH_START_AYAH[surah - 1] + ayah - 1

object ReciterCatalogue {
    val all: List<Reciter> = listOf(
        Reciter("alafasy", "مشاري العفاسي", "الكويت", AudioSource.CDN, "ar.alafasy", 128, "262", 7),
        Reciter("abdulbasit_murattal", "عبد الباسط عبد الصمد (مرتل)", "مصر", AudioSource.CDN, "ar.abdulbasitmurattal", 64, "262", 2),
        Reciter("abdulbasit_mujawwad", "عبد الباسط عبد الصمد (مجود)", "مصر", AudioSource.CDN, "ar.abdulsamad", 64, "262", 1),
        Reciter("sudais", "عبد الرحمن السديس", "السعودية", AudioSource.CDN, "ar.abdurrahmaansudais", 64, "262", 3),
        Reciter("basfar", "عبد الله بصفر", "السعودية", AudioSource.CDN, "ar.abdullahbasfar", 64, "262", null),
        Reciter("shaatree", "أبو بكر الشاطري", "اليمن", AudioSource.CDN, "ar.shaatree", 128, "262", 4),
        Reciter("ajamy", "أحمد بن علي العجمي", "السعودية", AudioSource.CDN, "ar.ahmedajamy", 128, "262", null),
        Reciter("husary", "محمود خليل الحصري", "مصر", AudioSource.CDN, "ar.husary", 128, "262", 6),
        Reciter("husary_mujawwad", "محمود خليل الحصري (مجود)", "مصر", AudioSource.CDN, "ar.husarymujawwad", 128, "262", null),
        Reciter("hudhaify", "علي الحذيفي", "السعودية", AudioSource.CDN, "ar.hudhaify", 128, "262", null),
        Reciter("maher", "ماهر المعيقلي", "السعودية", AudioSource.CDN, "ar.mahermuaiqly", 128, "262", null),
        Reciter("minshawi", "محمد صديق المنشاوي (مرتل)", "مصر", AudioSource.CDN, "ar.minshawi", 128, "262", 9),
        Reciter("minshawi_mujawwad", "محمد صديق المنشاوي (مجود)", "مصر", AudioSource.CDN, "ar.minshawimujawwad", 64, "262", 8),
        Reciter("ayyoub", "محمد أيوب", "السعودية", AudioSource.CDN, "ar.muhammadayyoub", 128, "262", null),
        Reciter("jibreel", "محمد جبريل", "مصر", AudioSource.CDN, "ar.muhammadjibreel", 128, "262", null),
        Reciter("shuraym", "سعود الشريم", "السعودية", AudioSource.CDN, "ar.saoodshuraym", 64, "262", 10),
        Reciter("sowaid", "أيمن سويد", "سوريا", AudioSource.CDN, "ar.aymanswoaid", 64, "262", null),
        Reciter("dosari", "ياسر الدوسري", "السعودية", AudioSource.EVERYAYAH, "Yasser_Ad-Dussary_128kbps", 128, "002255", null),
        Reciter("qatami", "ناصر القطامي", "السعودية", AudioSource.EVERYAYAH, "Nasser_Alqatami_128kbps", 128, "002255", null),
        Reciter("juhaynee", "عبد الله عواد الجهني", "السعودية", AudioSource.EVERYAYAH, "Abdullaah_3awwaad_Al-Juhaynee_128kbps", 128, "002255", null),
        Reciter("ghamdi", "سعد الغامدي", "السعودية", AudioSource.EVERYAYAH, "Ghamadi_40kbps", 40, "002255", null),
        Reciter("sahl_yassin", "سهل ياسين", "السعودية", AudioSource.EVERYAYAH, "Sahl_Yassin_128kbps", 128, "002255", null),
        Reciter("budair", "صلاح البدير", "السعودية", AudioSource.EVERYAYAH, "Salah_Al_Budair_128kbps", 128, "002255", null),
        Reciter("matroud", "عبد الله المطرود", "السعودية", AudioSource.EVERYAYAH, "Abdullah_Matroud_128kbps", 128, "002255", null),
        Reciter("qasim", "محسن القاسم", "السعودية", AudioSource.EVERYAYAH, "Muhsin_Al_Qasim_192kbps", 192, "002255", null),
        Reciter("akhdar", "إبراهيم الأخضر", "السعودية", AudioSource.EVERYAYAH, "Ibrahim_Akhdar_32kbps", 32, "002255", null),
        Reciter("fares", "فارس عباد", "اليمن", AudioSource.EVERYAYAH, "Fares_Abbad_64kbps", 64, "002255", null),
        Reciter("tablawy", "محمد الطبلاوي", "مصر", AudioSource.EVERYAYAH, "Mohammad_al_Tablaway_128kbps", 128, "002255", 11),
        Reciter("mustafa_ismail", "مصطفى إسماعيل", "مصر", AudioSource.EVERYAYAH, "Mustafa_Ismail_48kbps", 48, "002255", null),
        Reciter("banna", "محمود علي البنا", "مصر", AudioSource.EVERYAYAH, "mahmoud_ali_al_banna_32kbps", 32, "002255", null),
        Reciter("neana", "أحمد نعينع", "مصر", AudioSource.EVERYAYAH, "Ahmed_Neana_128kbps", 128, "002255", null),
        Reciter("suesy", "علي حجاج السويسي", "مصر", AudioSource.EVERYAYAH, "Ali_Hajjaj_AlSuesy_128kbps", 128, "002255", null),
        Reciter("mansoori", "كريم منصوري", "إيران", AudioSource.EVERYAYAH, "Karim_Mansoori_40kbps", 40, "002255", null),
        Reciter("parhizgar", "شهريار پرهيزكار", "إيران", AudioSource.EVERYAYAH, "Parhizgar_48kbps", 48, "002255", null),
        Reciter("husary_muallim", "محمود خليل الحصري (المعلم)", "مصر", AudioSource.EVERYAYAH, "Husary_Muallim_128kbps", 128, "002255", 12),
        // Verified audio, but no source grounds the country, so it stays null rather than guessed.
        Reciter("rifai", "هاني الرفاعي", null, AudioSource.CDN, "ar.hanirifai", 64, "262", 5),
        Reciter("ali_jaber", "علي جابر", null, AudioSource.EVERYAYAH, "Ali_Jaber_64kbps", 64, "002255"),
        Reciter("tunaiji", "خليفة الطنيجي", null, AudioSource.EVERYAYAH, "khalefa_al_tunaiji_64kbps", 64, "002255"),
        Reciter("bukhatir", "صلاح بوخاطر", null, AudioSource.EVERYAYAH, "Salaah_AbdulRahman_Bukhatir_128kbps", 128, "002255"),
        Reciter("alili", "عزيز عليلي", null, AudioSource.EVERYAYAH, "aziz_alili_128kbps", 128, "002255"),
        Reciter("salamah", "ياسر سلامة", null, AudioSource.EVERYAYAH, "Yaser_Salamah_128kbps", 128, "002255"),
        Reciter("alaqimy", "أكرم العلاقمي", null, AudioSource.EVERYAYAH, "Akram_AlAlaqimy_128kbps", 128, "002255"),
        Reciter("qahtanee", "خالد القحطاني", null, AudioSource.EVERYAYAH, "Khaalid_Abdullaah_al-Qahtaanee_192kbps", 192, "002255"),
        Reciter("warsh_dosary", "إبراهيم الدوسري (ورش)", null, AudioSource.EVERYAYAH, "warsh/warsh_ibrahim_aldosary_128kbps", 128, "002255"),
    )

    /**
     * Everything the picker offers.
     *
     * The everyayah entries are here because the product owner explicitly approved them after
     * being told that source publishes no terms (docs/DECISIONS.md, 2026-12-10). That is a
     * decision, not a licence: if the app ever becomes commercial, the audio layer is revisited.
     */
    val usable: List<Reciter> = all

    /** Entries whose source publishes terms that were actually read. */
    val termsRead: List<Reciter> = all.filter { it.source == AudioSource.CDN }

    fun byId(id: String): Reciter? = all.firstOrNull { it.id == id }
}
