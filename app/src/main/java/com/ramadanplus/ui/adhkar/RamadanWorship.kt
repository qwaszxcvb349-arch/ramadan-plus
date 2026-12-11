package com.ramadanplus.ui.adhkar

import android.content.Context

/** A sourced Ramadan supplication shown separately from transmitted hadith. */
data class RamadanDua(
    val id: String,
    val title: String,
    val text: String,
    val source: String,
    val url: String,
)

/** A browseable hadith record with a source and an explicit grading. */
data class SourcedHadith(
    val id: String,
    val title: String,
    val text: String,
    val source: String,
    val grading: String,
    val url: String,
)

/** The duas are either Quranic supplications or sourced reports; their provenance is shown in the UI. */
object RamadanWorshipCatalog {
    val duas = listOf(
        RamadanDua(
            id = "dua_qadr",
            title = "دعاء ليلة القدر",
            text = "اللَّهُمَّ إِنَّكَ عَفُوٌّ كَرِيمٌ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي",
            source = "جامع الترمذي ٣٥١٣، قال الترمذي: حسن صحيح",
            url = "https://sunnah.com/tirmidhi:3513",
        ),
        RamadanDua(
            id = "dua_iftar",
            title = "دعاء عند الإفطار",
            text = "اللَّهُمَّ إِنِّي أَسْأَلُكَ بِرَحْمَتِكَ الَّتِي وَسِعَتْ كُلَّ شَيْءٍ أَنْ تَغْفِرَ لِي",
            source = "سنن ابن ماجه ١٧٥٣، حسن (دار السلام). الدعاء من قول عبد الله بن عمرو عند الإفطار",
            url = "https://sunnah.com/ibnmajah:1753",
        ),
        RamadanDua(
            id = "dua_rabbana_atina",
            title = "دعاء من القرآن",
            text = "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
            source = "سورة البقرة، الآية ٢٠١. وروى البخاري ٦٣٨٩ أن هذا من أكثر دعاء النبي ﷺ",
            url = "https://sunnah.com/bukhari:6389",
        ),
    )

    val hadiths = listOf(
        SourcedHadith(
            id = "hadith_ramadan_merit",
            title = "فضل صيام رمضان",
            text = "مَنْ صَامَ رَمَضَانَ إِيمَانًا وَاحْتِسَابًا غُفِرَ لَهُ مَا تَقَدَّمَ مِنْ ذَنْبِهِ",
            source = "صحيح البخاري ١٩٠١",
            grading = "صحيح",
            url = "https://sunnah.com/bukhari:1901",
        ),
        SourcedHadith(
            id = "hadith_ramadan_gates",
            title = "إذا جاء رمضان",
            text = "إِذَا جَاءَ رَمَضَانُ فُتِّحَتْ أَبْوَابُ الْجَنَّةِ وَغُلِّقَتْ أَبْوَابُ النَّارِ وَصُفِّدَتِ الشَّيَاطِينُ",
            source = "صحيح مسلم ١٠٧٩أ",
            grading = "صحيح",
            url = "https://sunnah.com/muslim:1079a",
        ),
        SourcedHadith(
            id = "hadith_prayer_after_salam",
            title = "ما يقال بعد السلام",
            text = "كَانَ رَسُولُ اللَّهِ ﷺ إِذَا انْصَرَفَ مِنْ صَلَاتِهِ اسْتَغْفَرَ ثَلَاثًا وَقَالَ: اللَّهُمَّ أَنْتَ السَّلَامُ وَمِنْكَ السَّلَامُ تَبَارَكْتَ ذَا الْجَلَالِ وَالْإِكْرَامِ",
            source = "صحيح مسلم ٥٩١",
            grading = "صحيح",
            url = "https://sunnah.com/muslim:591",
        ),
        SourcedHadith(
            id = "hadith_prayer_remembrance",
            title = "الذكر بعد الصلاة",
            text = "مُعَقِّبَاتٌ لَا يَخِيبُ قَائِلُهُنَّ أَوْ فَاعِلُهُنَّ دُبُرَ كُلِّ صَلَاةٍ مَكْتُوبَةٍ: ثَلَاثٌ وَثَلَاثُونَ تَسْبِيحَةً وَثَلَاثٌ وَثَلَاثُونَ تَحْمِيدَةً وَأَرْبَعٌ وَثَلَاثُونَ تَكْبِيرَةً",
            source = "صحيح مسلم ٥٩٦أ",
            grading = "صحيح",
            url = "https://sunnah.com/muslim:596a",
        ),
        SourcedHadith(
            id = "hadith_prayer_33_completing_100",
            title = "التسبيح والتحميد والتكبير بعد الصلاة",
            text = "مَنْ سَبَّحَ اللَّهَ فِي دُبُرِ كُلِّ صَلَاةٍ ثَلَاثًا وَثَلَاثِينَ وَحَمِدَ اللَّهَ ثَلَاثًا وَثَلَاثِينَ وَكَبَّرَ اللَّهَ ثَلَاثًا وَثَلَاثِينَ فَتِلْكَ تِسْعَةٌ وَتِسْعُونَ، وَقَالَ تَمَامَ الْمِائَةِ: لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ",
            source = "صحيح مسلم ٥٩٧أ",
            grading = "صحيح",
            url = "https://sunnah.com/muslim:597a",
        ),
        SourcedHadith(
            id = "hadith_fast_supplication",
            title = "دعوة الصائم عند فطره",
            text = "إِنَّ لِلصَّائِمِ عِنْدَ فِطْرِهِ لَدَعْوَةً مَا تُرَدُّ",
            source = "سنن ابن ماجه ١٧٥٣",
            grading = "حسن (دار السلام)",
            url = "https://sunnah.com/ibnmajah:1753",
        ),
    )
}

/** Persistent, local-only favorites for dhikr, dua and hadith records. */
class AdhkarFavoritesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("adhkar_favorites", Context.MODE_PRIVATE)

    fun load(): Set<String> = prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().toSet()

    fun toggle(id: String): Set<String> {
        require(id.isNotBlank())
        val updated = load().let { current ->
            if (id in current) current - id else current + id
        }
        prefs.edit().putStringSet(KEY_IDS, updated).apply()
        return updated
    }

    private companion object {
        const val KEY_IDS = "ids"
    }
}

/** Tiny pure state operations keep the counter testable and prevent overflow from corrupting it. */
data class TasbihCount(val count: Long = 0) {
    init { require(count >= 0) }
    fun increment(): TasbihCount = if (count == Long.MAX_VALUE) this else copy(count = count + 1)
    fun reset(): TasbihCount = TasbihCount()
}

/** The tasbih count remains on this device after leaving or reopening the screen. */
class TasbihStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("tasbih_counter", Context.MODE_PRIVATE)

    fun load(): TasbihCount = TasbihCount(prefs.getLong(KEY_COUNT, 0L).coerceAtLeast(0L))
    fun save(value: TasbihCount) { prefs.edit().putLong(KEY_COUNT, value.count).apply() }

    private companion object {
        const val KEY_COUNT = "count"
    }
}
