package com.ramadanplus.core.recitation

/**
 * Where each Quran.com recitation's per-ayah files live, resolved without asking anybody.
 *
 * Quran.com publishes word-by-word timings per recitation, and those timings only fit the
 * recording they were measured against. The old code asked their API for the file's URL on every
 * ayah, which meant playback depended on an endpoint that the current documentation has already
 * moved for new apps. The location turns out to be fixed: a per-recitation folder plus the surah
 * and ayah zero-padded to three digits each.
 *
 * Checked on 2026-12-10 for all twelve recitations by asking the API for 1:1, 2:255 and 114:6 and
 * confirming the same folder and the same 3+3 digit file name every time. The API is still asked
 * for the timings themselves, because those are per-ayah data that cannot be bundled, but the
 * audio no longer waits on it and a timing outage cannot swap in a different recording.
 */
internal val TIMING_AUDIO_BASE: Map<Int, String> = mapOf(
    1 to "https://audio.qurancdn.com/AbdulBaset/Mujawwad/mp3",
    2 to "https://audio.qurancdn.com/AbdulBaset/Murattal/mp3",
    3 to "https://audio.qurancdn.com/Sudais/mp3",
    4 to "https://audio.qurancdn.com/Shatri/mp3",
    5 to "https://audio.qurancdn.com/Rifai/mp3",
    6 to "https://mirrors.quranicaudio.com/everyayah/Husary_64kbps",
    7 to "https://audio.qurancdn.com/Alafasy/mp3",
    8 to "https://audio.qurancdn.com/Minshawi/Mujawwad/mp3",
    9 to "https://audio.qurancdn.com/Minshawi/Murattal/mp3",
    10 to "https://audio.qurancdn.com/Shuraym/mp3",
    11 to "https://mirrors.quranicaudio.com/everyayah/Mohammad_al_Tablaway_128kbps",
    12 to "https://mirrors.quranicaudio.com/everyayah/Husary_Muallim_128kbps",
)

/** The file the timings for this recitation belong to, or null when the recitation has none. */
fun timingAudioUrl(recitationId: Int, surah: Int, ayah: Int): String? =
    TIMING_AUDIO_BASE[recitationId]?.let { base -> "$base/" + "%03d%03d".format(surah, ayah) + ".mp3" }
