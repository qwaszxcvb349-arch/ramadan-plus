package com.ramadanplus.web

/**
 * The dhikr phrases the app has a real recording of.
 *
 * Fourteen recordings of one reciter (Hamad Al-Duraihim, from the Hisn al-Muslim audiobook) ship
 * inside the APK at `assets/site/sounds/dhikr/`, and they are what the tasbih screen plays. The
 * reminder used to read the dhikr with the phone's own text-to-speech voice instead, which Ahmed
 * described on 24 Dec as a cheap woman's voice he does not want: the recordings were already on the
 * phone and unused by that path.
 *
 * The match is deliberately forgiving - a person's reminder text may carry diacritics, a repeat count
 * or extra words - so both sides are reduced to bare letters first, and the longest phrase that fits
 * wins ("أستغفر الله العظيم" must not be answered with the shorter "أستغفر الله").
 */
object DhikrClips {

    /**
     * What the site says it has, read from the copy of `sounds.json` inside the APK.
     *
     * The list below was written by hand from that file, and a hand-written copy of a file the site
     * republishes is a list that goes stale the moment the site adds or regroups a recording - the
     * morning and evening adhkar were being split into two sets while this was written. Reading the
     * asset first means the next build follows the site without anybody remembering to edit Kotlin,
     * and the hand-written list stays as the fallback for an APK whose asset is missing or unreadable.
     */
    @Volatile
    private var fromSite: List<Pair<String, String>>? = null

    private fun siteClips(context: android.content.Context): List<Pair<String, String>> {
        fromSite?.let { return it }
        val parsed = try {
            val raw = context.assets.open("site/sounds.json").use { it.readBytes().toString(Charsets.UTF_8) }
            val sounds = org.json.JSONObject(raw).optJSONArray("sounds") ?: org.json.JSONArray()
            val found = ArrayList<Pair<String, String>>()
            for (index in 0 until sounds.length()) {
                val row = sounds.optJSONObject(index) ?: continue
                if (row.optString("kind") != "dhikr_phrase") continue
                val text = row.optString("text")
                val url = row.optString("url")
                if (text.isEmpty() || url.isEmpty()) continue
                found.add(text to "site/" + url)
            }
            found
        } catch (missing: Exception) {
            android.util.Log.i("RamadanPlusDhikr", "sounds.json is not readable: " + missing.message)
            emptyList()
        }
        fromSite = parsed
        return parsed
    }

    /** phrase number in `sounds.json` to its text; the file is `dhikr-v1-NN.mp3`. */
    private val CLIPS = listOf(
        5 to "أَسْتَغْفِرُ اللَّهَ",
        11 to "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ",
        1 to "سُبْحَانَ اللَّهِ",
        6 to "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",
        7 to "سُبْحَانَ اللَّهِ الْعَظِيمِ",
        2 to "الْحَمْدُ لِلَّهِ",
        12 to "الْحَمْدُ لِلَّهِ عَلَى كُلِّ حَالٍ",
        3 to "اللَّهُ أَكْبَرُ",
        4 to "لَا إِلَهَ إِلَّا اللَّهُ",
        8 to "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",
        9 to "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ",
        13 to "لَا إِلَهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ",
        14 to "اللَّهُمَّ اغْفِرْ لِي",
        15 to "يَا حَيُّ يَا قَيُّومُ بِرَحْمَتِكَ أَسْتَغِيثُ",
    )

    /**
     * The asset path for the text, or null when the app has no recording of it.
     *
     * Null is not a failure: the caller falls back to the phone's voice and says so in the log, so a
     * person's own dhikr is still read out.
     */
    fun assetFor(context: android.content.Context, text: String): String? {
        val wanted = normalise(text)
        if (wanted.isEmpty()) return null
        val site = siteClips(context)
        if (site.isNotEmpty()) {
            val hit = site
                .sortedByDescending { normalise(it.first).length }
                .firstOrNull { wanted.contains(normalise(it.first)) }
            if (hit != null) return hit.second
        }
        val match = CLIPS
            .sortedByDescending { normalise(it.second).length }
            .firstOrNull { wanted.contains(normalise(it.second)) }
            ?: return null
        val number = match.first.toString().padStart(2, '0')
        return "site/sounds/dhikr/dhikr-v1-$number.mp3"
    }

    /** Bare letters: no diacritics, no tatweel, and the letter shapes people write interchangeably. */
    fun normalise(text: String): String {
        val stripped = StringBuilder(text.length)
        for (character in text) {
            when (character) {
                in '\u064B'..'\u0652', '\u0670', '\u0640', '\u0653', '\u0654', '\u0655' -> Unit
                'أ', 'إ', 'آ', 'ٱ' -> stripped.append('ا')
                'ى' -> stripped.append('ي')
                'ة' -> stripped.append('ه')
                else -> stripped.append(character)
            }
        }
        return stripped.toString().replace(Regex("\\s+"), " ").trim()
    }
}
