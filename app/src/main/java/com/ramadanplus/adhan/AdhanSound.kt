package com.ramadanplus.adhan

/**
 * Which sound the adhan plays, on this phone.
 *
 * One choice, used by the prayer notification and by the in-app player, so the two cannot disagree
 * on the first Fajr. The three bundled recordings are the ones the owner picked; his own file is a
 * fourth; the phone's own alarm sound is the last fallback for someone who wants no adhan audio.
 *
 * The class is deliberately plain Kotlin: whether a chosen file still exists is asked through a
 * function, so the fallback rules can be checked without a device.
 */
sealed interface AdhanSound {

    /** One of the recordings that ship inside the APK. */
    data class Bundled(val key: String) : AdhanSound

    /** A file the person chose from their own phone, copied into the app's private storage. */
    data class Own(val path: String) : AdhanSound

    /** The phone's alarm sound, for someone who wants a notification and no adhan audio. */
    data object SystemAlarm : AdhanSound

    fun encode(): String = when (this) {
        is Bundled -> "$PREFIX_BUNDLED$key"
        is Own -> "$PREFIX_OWN$path"
        is SystemAlarm -> TOKEN_SYSTEM
    }

    companion object {

        /** Makkah Maghrib, February 2012: the recording the owner chose as the default. */
        const val DEFAULT_KEY = "makkah_maghrib"

        /** The bundled recordings, in the order the picker shows them. */
        val bundledKeys: List<String> = listOf("makkah_maghrib", "cc0_beautiful", "makkah_2013")

        val default: AdhanSound = Bundled(DEFAULT_KEY)

        private const val PREFIX_BUNDLED = "bundled:"
        private const val PREFIX_OWN = "own:"
        private const val TOKEN_SYSTEM = "system"

        /**
         * The stored choice, or the default. An unknown key is not an error to show anyone: it means
         * the stored value came from a version that had a recording this one does not, and the
         * default is the honest answer.
         */
        fun decode(raw: String?): AdhanSound {
            val value = raw?.trim().orEmpty()
            return when {
                value.isEmpty() -> default
                value == TOKEN_SYSTEM -> SystemAlarm
                value.startsWith(PREFIX_OWN) -> Own(value.removePrefix(PREFIX_OWN))
                value.startsWith(PREFIX_BUNDLED) ->
                    value.removePrefix(PREFIX_BUNDLED)
                        .takeIf { it in bundledKeys }
                        ?.let { Bundled(it) }
                        ?: default
                else -> default
            }
        }
    }
}

/**
 * The sound that will actually play, and - when the choice could not be honoured - the Arabic
 * sentence that says why.
 *
 * A fallback is never silent and never a crash: a person who picked a file and then deleted it gets
 * the default adhan and one line telling them what happened.
 */
data class ResolvedSound(val sound: AdhanSound, val fellBackAr: String? = null)

/** The largest file the app will keep as an adhan. Long enough for a full call, small enough to copy. */
const val MAX_OWN_ADHAN_BYTES: Long = 12L * 1024 * 1024

/**
 * Turns the stored choice into the sound that plays.
 *
 * [exists] and [sizeOf] are the two facts about the file that the rule needs. A file that is gone,
 * unreadable or larger than [MAX_OWN_ADHAN_BYTES] falls back to the default with the sentence that
 * says which of those happened.
 */
fun resolveAdhanSound(
    stored: AdhanSound,
    exists: (String) -> Boolean,
    sizeOf: (String) -> Long,
): ResolvedSound = when (stored) {
    is AdhanSound.Bundled -> ResolvedSound(stored)
    is AdhanSound.SystemAlarm -> ResolvedSound(stored)
    is AdhanSound.Own -> when {
        !exists(stored.path) -> ResolvedSound(
            AdhanSound.default,
            "الملف اللي اخترته مش موجود على الموبايل، فهيرن أذان مكة.",
        )
        sizeOf(stored.path) > MAX_OWN_ADHAN_BYTES -> ResolvedSound(
            AdhanSound.default,
            "الملف اللي اخترته أكبر من المسموح، فهيرن أذان مكة.",
        )
        else -> ResolvedSound(stored)
    }
}
