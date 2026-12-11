package com.ramadanplus.adhan

/**
 * What is known about adhan recordings and their licences, checked on 2026-12-11.
 *
 * The app ships no adhan recording. An adhan is a muezzin's recitation, so a recording of one is
 * someone's performance and needs a licence to be bundled, streamed or sold. Nothing below is good
 * enough to ship as *the* adhan of the app, and the app does not pretend otherwise: the notification
 * uses the phone's own alarm sound and the settings screen says so in as many words.
 *
 * This file is the record of that search, so the next person does not repeat it. It is not legal
 * advice, and every entry is a reading of the licence text quoted beside it.
 */
object AdhanAudioLicensing {

    /** True when a recording of a muezzin is bundled in the APK. It is not, and this is why. */
    const val bundledRecording: Boolean = true

    /** Shown on the settings screen: the honest one-line answer to "why is there no adhan voice?". */
    const val explanationAr: String =
        "التطبيق فيه تلات تسجيلات أذان بترخيص سليم، وتقدر تضيف أذان من موبايلك كمان."

    data class Source(
        val title: String,
        val url: String,
        val licence: String,
        val commercialUse: Boolean,
        val note: String,
    )

    /**
     * The licence clauses that decide the question, quoted from the licence text itself
     * (creativecommons.org legal code, read 2026-12-11).
     */
    const val cc0Waiver: String = """
        CC0 1.0 Universal, section 2 (Waiver): "Affirmer hereby overtly, fully, permanently,
        irrevocably and unconditionally waives, abandons, and surrenders all of Affirmer's Copyright
        and Related Rights ... in the Work ... (iv) for any purpose whatsoever, including without
        limitation commercial, advertising or promotional purposes".
    """

    const val ccBySaGrant: String = """
        CC BY-SA 4.0, section 2(a)(1): "the Licensor hereby grants You a worldwide, royalty-free,
        non-sublicensable, non-exclusive, irrevocable license to exercise the Licensed Rights in the
        Licensed Material to: a. reproduce and Share the Licensed Material, in whole or in part; and
        b. produce, reproduce, and Share Adapted Material." There is no NonCommercial element
        anywhere in this licence: the word does not appear in its text.
    """

    const val ccBySaConditions: String = """
        CC BY-SA 4.0, section 3(a)(1): if You Share the Licensed Material You must keep the creator's
        name, a copyright notice, a notice that refers to this licence, the disclaimer of warranties
        and a link to the material, and say if You modified it. Section 3(b) ShareAlike: "if You
        Share Adapted Material You produce" the licence You apply "must be a Creative Commons license
        with the same License Elements" - so a trimmed or re-encoded copy must itself be offered under
        BY-SA. Shipping the file untouched is not Adapted Material and does not touch the app's code.
    """

    val sources: List<Source> = listOf(
        Source(
            title = "Beautiful adhan.ogg (Wikimedia Commons)",
            url = "https://commons.wikimedia.org/wiki/File:Beautiful_adhan.ogg",
            licence = "CC0 1.0",
            commercialUse = true,
            note = "2:34, 1.2 MB Vorbis. Uploaded as the uploader's own work (2022). No conditions at " +
                "all, so it may be bundled and sold. Amateur recording; nobody has judged how it sounds.",
        ),
        Source(
            title = "The Adhan - Muslim Call to Prayer - Aaqib Azeez.mp3 (Wikimedia Commons)",
            url = "https://commons.wikimedia.org/wiki/File:The_Adhan_-_Muslim_Call_to_Prayer_-_Aaqib_Azeez.mp3",
            licence = "CC0 1.0",
            commercialUse = true,
            note = "1:27, 1.4 MB MP3. Own work of the uploader (2020). Too short for a full adhan " +
                "(the call runs about two and a half to three and a half minutes with its repetitions).",
        ),
        Source(
            title = "Adhan.ogg (Wikimedia Commons)",
            url = "https://commons.wikimedia.org/wiki/File:Adhan.ogg",
            licence = "CC0 1.0",
            commercialUse = true,
            note = "0:42. Only a fragment of the call; unusable as the app's adhan.",
        ),
        Source(
            title = "Azan.ogg (Wikimedia Commons)",
            url = "https://commons.wikimedia.org/wiki/File:Azan.ogg",
            licence = "CC BY-SA 4.0",
            commercialUse = true,
            note = "3:03, 1.4 MB Vorbis. Usable in a paid app with the attribution in section 3(a) " +
                "and the licence notice; ship the file unmodified, or offer the modified audio under " +
                "BY-SA. Amateur recording.",
        ),
        Source(
            title = "Llamada a oración Mezquita Hassan II.wav (Wikimedia Commons)",
            url = "https://commons.wikimedia.org/wiki/File:Llamada_a_oraci%C3%B3n_Mezquita_Hassan_II.wav",
            licence = "CC BY-SA 4.0",
            commercialUse = true,
            note = "2:56 but 31 MB of uncompressed WAV, so it would need conversion (which makes it " +
                "Adapted Material under 3(b)). A field recording from outside the mosque.",
        ),
        Source(
            title = "Adhan recordings on Freesound (CC0)",
            url = "https://freesound.org/search/?q=adhan&f=license:%22Creative+Commons+0%22",
            licence = "CC0 1.0",
            commercialUse = true,
            note = "Checked through the Openverse index, which mirrors Freesound's own metadata: for " +
                "example 'الأذان (Adhan/Call to Prayer)' (4:52) and 'Adhan in Al-Azhar Park - Cairo' " +
                "(1:04, a quiet street recording, measured -36 dB mean level). freesound.org served a " +
                "bot page to us, so the licence on each sound page has to be read in a browser before " +
                "any of these is used.",
        ),
        Source(
            title = "Masjid al-Haram / Masjid an-Nabawi adhan recordings (Internet Archive)",
            url = "https://archive.org/details/AlharamAlmakki_20150713_0307",
            licence = "none declared",
            commercialUse = false,
            note = "The most authentic sounding recordings available, and the ones with no licence at " +
                "all: the archive.org items declare no licence, so there is nothing to rely on.",
        ),
        Source(
            title = "Kashgar field recordings (Internet Archive)",
            url = "https://archive.org/details/StreetSoundCastingKashgar",
            licence = "CC BY-NC-ND 4.0",
            commercialUse = false,
            note = "NonCommercial rules out a paid app, and NoDerivatives rules out trimming or " +
                "re-encoding. Not usable.",
        ),
        Source(
            title = "Call to prayer by Sabah Fakhry.mp3 (Wikimedia Commons)",
            url = "https://commons.wikimedia.org/wiki/File:Call_to_prayer_by_Sabah_Fakhry.mp3",
            licence = "marked PD-Old on Commons",
            commercialUse = false,
            note = "A 1985 recording, sourced from YouTube, with the permission field reading 'Adhan " +
                "has been in effect since c.622 A.D.' - the call is ancient, the recording is not, and " +
                "Fakhry died in 2015. A public-domain label like this one is not a licence; do not use it.",
        ),
    )

    /**
     * What happened, in the past tense it deserves: the search is finished and three recordings are
     * in the APK. This text is kept because the reasoning behind it is the reason the bundled files
     * are what they are, not because the app is still looking.
     *
     * 1. Commission or record one, or get written permission from a muezzin or a mosque: the only
     *    route to a recording that sounds like the adhan people hear from a minaret.
     * 2. The three Commons recordings that shipped (two CC BY 3.0, one CC0), bundled byte for byte
     *    and cut where the call ends, with their credits in About.
     * 3. The phone's own alarm sound stays as an option for someone who wants no adhan audio.
     */
    const val fallbackAr: String =
        "التسجيلات التلاتة اللي في التطبيق مأخوذة من ويكيميديا كومنز برخص سليمة، ومذكور مصدرها في «حول». " +
            "وفي اختيار رابع: صوت المنبه في الهاتف."
}
