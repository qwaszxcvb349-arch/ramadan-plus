package com.ramadanplus.core.quran

/**
 * Moving between ayahs while the recitation plays, and what a seek means.
 *
 * Per-ayah files make seeking the interesting case: dragging past the end of the current ayah
 * must carry on into the next ayah, which is where most Quran players stop instead.
 */
object AyahNavigation {

    /** The next ayah in the surah, or null at the end. */
    fun next(ayahs: List<Ayah>, current: Ayah): Ayah? = ayahs.firstOrNull { it.number > current.number }

    /** The previous ayah in the surah, or null at the start. */
    fun previous(ayahs: List<Ayah>, current: Ayah): Ayah? = ayahs.lastOrNull { it.number < current.number }

    sealed interface Seek {
        /** Stay in this ayah, at [positionMs]. */
        data class Within(val positionMs: Int) : Seek

        /** Move to [ayah] and play it; [fromStart] is false when coming back from the very start. */
        data class MoveTo(val ayah: Ayah, val fromStart: Boolean = true) : Seek

        /** Past the last ayah of the surah: playback ends. */
        data object End : Seek
    }

    /**
     * What a drag on the progress line means.
     *
     * [targetMs] is the position the user dragged to inside the current ayah's file, whose length
     * is [durationMs]. A target at or past the end carries into the next ayah; a target before the
     * start carries back into the previous one.
     */
    fun resolveSeek(ayahs: List<Ayah>, current: Ayah, targetMs: Int, durationMs: Int): Seek {
        if (durationMs <= 0) return Seek.Within(targetMs.coerceAtLeast(0))
        if (targetMs >= durationMs - END_TOLERANCE_MS) {
            val following = next(ayahs, current) ?: return Seek.End
            return Seek.MoveTo(following)
        }
        if (targetMs < 0) {
            val before = previous(ayahs, current) ?: return Seek.Within(0)
            return Seek.MoveTo(before, fromStart = false)
        }
        return Seek.Within(targetMs)
    }

    /** Within this many milliseconds of the end, a seek is treated as "next ayah". */
    const val END_TOLERANCE_MS = 150
}
