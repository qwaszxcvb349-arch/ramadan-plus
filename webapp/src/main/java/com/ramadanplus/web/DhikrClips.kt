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
     * One dhikr's sound: a file inside the APK, or a recording the app fetches once and keeps.
     *
     * `asset` is preferred: it works with no network. `remote` is the fallback the site itself uses
     * (`data-duas-audio.json`), and it is a real recitation, not the phone's voice.
     */
    data class Clip(val asset: String?, val remote: String?) {
        val label: String get() = asset ?: remote ?: ""
    }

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

    /** The site's per-dua recordings: text to mp3 url. Read once, from the APK's own copy. */
    @Volatile
    private var fromDuas: List<Pair<String, String>>? = null

    private fun duaClips(context: android.content.Context): List<Pair<String, String>> {
        fromDuas?.let { return it }
        val parsed = try {
            val raw = context.assets.open("site/data-duas-audio.json").use { it.readBytes().toString(Charsets.UTF_8) }
            val rows = org.json.JSONArray(raw)
            val found = ArrayList<Pair<String, String>>()
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val text = row.optString("arabic")
                val url = row.optString("url")
                if (text.isEmpty() || url.isEmpty()) continue
                found.add(text to url)
            }
            found
        } catch (missing: Exception) {
            android.util.Log.i("RamadanPlusDhikr", "data-duas-audio.json is not readable: " + missing.message)
            emptyList()
        }
        fromDuas = parsed
        return parsed
    }

    /**
     * The sound for this dhikr, or null when the app has none.
     *
     * Null means stay quiet. It used to mean read it with the phone's voice, and Ahmed asked for
     * that voice to be gone on 24 Dec - a wrong-sounding dhikr is worse than a silent one when the
     * person has already said they do not want it.
     */
    fun find(context: android.content.Context, text: String): Clip? {
        val wanted = normalise(text)
        if (wanted.isEmpty()) return null
        val site = siteClips(context)
        if (site.isNotEmpty()) {
            exact(site, wanted)?.let { return Clip(it, null) }
        }
        val fallback = CLIPS.map { ("site/sounds/dhikr/dhikr-v1-" + it.first.toString().padStart(2, '0') + ".mp3") to it.second }
        exact(fallback, wanted)?.let { return Clip(it, null) }
        val duas = duaClips(context)
        if (duas.isNotEmpty()) {
            exact(duas, wanted)?.let { return Clip(null, it) }
        }
        return null
    }

    /**
     * The longest recording whose text is either the whole dhikr or most of it.
     *
     * Exact first, because the loose match this replaced answered a long morning dhikr with the
     * one-second "الحمد لله" whenever the long text happened to contain it. A partial match now has to
     * cover at least [COVER] of the dhikr, so a short phrase can never stand in for a long one.
     */
    private fun exact(rows: List<Pair<String, String>>, wanted: String): String? {
        rows.firstOrNull { normalise(it.first) == wanted }?.let { return it.second }
        return rows
            .filter { it.first.isNotEmpty() }
            .map { normalise(it.first) to it.second }
            .filter { wanted.contains(it.first) && it.first.length >= (wanted.length * COVER).toInt() }
            .maxByOrNull { it.first.length }
            ?.second
    }

    private const val COVER = 0.75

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
