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
        val normalised = rows.map { normalise(it.first) to it.second }
        normalised.firstOrNull { it.first == wanted }?.let { return it.second }
        // Same opening, long enough to be the same dhikr: the site's long texts differ from the
        // recording's wording only past the first eighty letters.
        if (wanted.length >= PREFIX) {
            normalised.firstOrNull { it.first.length >= PREFIX && it.first.substring(0, PREFIX) == wanted.substring(0, PREFIX) }
                ?.let { return it.second }
        }
        return rows
            .filter { it.first.isNotEmpty() }
            .map { normalise(it.first) to it.second }
            .filter { wanted.contains(it.first) && it.first.length >= (wanted.length * COVER).toInt() }
            .maxByOrNull { it.first.length }
            ?.second
    }

    private const val COVER = 0.75
    private const val PREFIX = 80

    /**
     * The dhikr the morning and evening sessions read, in the site's own words.
     *
     * Copied from `DATA.morning` and `DATA.evening` in the site's `app.js` only to decide what to
     * download ahead of time. A stale entry costs one download later, never a wrong sound: the
     * lookup at play time still goes through [find] against the site's files.
     */
    val SESSION = listOf(
        "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ.",
        "اللَّهُمَّ بِكَ أَصْبَحْنَا، وَبِكَ أَمْسَيْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ النُّشُورُ.",
        "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ، وَأَبُوءُ بِذَنْبِي فَاغْفِرْ لِي.",
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ.",
        "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ.",
        "حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ، عَلَيْهِ تَوَكَّلْتُ، وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ.",
        "رَضِيتُ بِاللَّهِ رَبًّا، وَبِالْإِسْلَامِ دِينًا، وَبِمُحَمَّدٍ ﷺ نَبِيًّا.",
        // the evening session
        "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ.",
        "اللَّهُمَّ بِكَ أَمْسَيْنَا، وَبِكَ أَصْبَحْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ الْمَصِيرُ.",
        "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ، وَأَبُوءُ بِذَنْبِي فَاغْفِرْ لِي.",
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ.",
        "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ.",
        "اللَّهُمَّ عَافِنِي فِي بَدَنِي، اللَّهُمَّ عَافِنِي فِي سَمْعِي، اللَّهُمَّ عَافِنِي فِي بَصَرِي، لَا إِلَهَ إِلَّا أَنْتَ.",
        "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ، وَهُوَ السَّمِيعُ الْعَلِيمُ.",
    )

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
    /** The recording for this url if it is already on the phone. */
    fun cachedFile(context: android.content.Context, url: String): java.io.File? {
        val file = java.io.File(java.io.File(context.filesDir, "dhikr-audio"), Integer.toHexString(url.hashCode()) + ".mp3")
        return if (file.length() > 0L) file else null
    }

    /**
     * The recording, downloaded once and kept under the app's own files. Null when it cannot be had.
     *
     * Blocking: callers are the service's download thread and the prefetch thread, never the main one.
     */
    fun fetch(context: android.content.Context, url: String): java.io.File? {
        cachedFile(context, url)?.let { return it }
        return try {
            val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            try {
                if (connection.responseCode !in 200..299) {
                    android.util.Log.w("RamadanPlusDhikr", "the recording answered " + connection.responseCode + ": " + url)
                    return null
                }
                val bytes = connection.inputStream.use { it.readBytes() }
                if (bytes.isEmpty()) return null
                val target = java.io.File(java.io.File(context.filesDir, "dhikr-audio"), Integer.toHexString(url.hashCode()) + ".mp3")
                target.parentFile?.mkdirs()
                val partial = java.io.File(target.parentFile, target.name + ".part")
                partial.writeBytes(bytes)
                if (!partial.renameTo(target)) {
                    partial.delete()
                    return null
                }
                target
            } finally {
                connection.disconnect()
            }
        } catch (failure: Exception) {
            android.util.Log.w("RamadanPlusDhikr", "the recording did not download: " + failure.message)
            null
        }
    }

    /** Every recording the morning and evening sessions need, once each. */
    fun sessionUrls(context: android.content.Context): List<String> =
        SESSION.mapNotNull { find(context, it)?.remote }.distinct()

    /**
     * The session dhikr the app has no sound for at all.
     *
     * These are not a download that failed: the site has no recording of them, so the session is
     * silent on them and the person sees the site's own note. Counted out loud because a download
     * log that divides by the number of recordings it found can never say one is missing - it reads
     * complete no matter how many were never there.
     */
    fun sessionWithoutSound(context: android.content.Context): List<String> =
        SESSION.filter { find(context, it) == null }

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
        // Punctuation too: the site's texts end in a full stop and carry Arabic commas, and an
        // exact match that fails on a comma is a match that never happens.
        return stripped.toString()
            .replace(Regex("[^\\u0621-\\u064A0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
