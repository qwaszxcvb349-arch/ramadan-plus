package com.ramadanplus.core.design.theme

import androidx.compose.material3.ColorScheme

/**
 * What the person chose about the app's look, as one storable value.
 *
 * Two things are chosen and they are different in kind: a **palette**, which is a whole set of
 * surfaces and is the app's identity, and an **accent hue**, which is free and is only allowed when it
 * can be read on the paper that palette uses. Keeping them in one value means the stored string can
 * never describe a combination the app cannot draw, and [resolve] is the single place that decides
 * what a stored choice means today - including the case where the paper changed under a hue that was
 * fine yesterday.
 *
 * The halves are separate: the religious side and the messaging side each keep their own choice, so a
 * person can have the cream page for prayer and a dark paper for chats without either dragging the
 * other along.
 */
data class ThemeChoice(
    val paletteId: String,
    val accentHue: Double? = null,
) {

    /**
     * The scheme to draw with, or null when this choice names a palette this build does not have.
     *
     * A hue that no longer clears the floor is dropped rather than drawn: the palette's own accent is
     * used, which is the one combination that is always legible, and the picker says so when it opens.
     */
    fun resolve(dark: Boolean): ColorScheme? {
        val preset = Palettes.byId(paletteId) ?: return null
        return preset.scheme(dark, accentHue)
    }

    /** The stored form: `paletteId` or `paletteId#hue`, with the hue to one decimal. */
    fun encode(): String =
        accentHue?.let { "$paletteId#" + String.format(java.util.Locale.US, "%.1f", it) } ?: paletteId

    companion object {

        /** No choice made: the app draws exactly as it shipped. */
        val Default: ThemeChoice = ThemeChoice(Palettes.default.id)

        /**
         * Reads a stored value, falling back to [Default] rather than throwing.
         *
         * A stored string can be from an older build, a half-written write, or a palette that was
         * renamed; none of those should be able to stop the app drawing.
         */
        fun decode(stored: String?): ThemeChoice {
            if (stored.isNullOrBlank()) return Default
            val parts = stored.split("#", limit = 2)
            val paletteId = parts[0].trim()
            if (Palettes.byId(paletteId) == null) return Default
            val hue = parts.getOrNull(1)?.trim()?.toDoubleOrNull()
            // Wrapped only when it is actually outside the circle. Wrapping a value that is already
            // inside it was the bug the round-trip test caught: (212.4 % 360 + 360) % 360 is
            // 212.40000000000003, so a stored hue came back as a different number than the one that
            // was saved and a data-class comparison failed on a value nobody had changed.
            val wrapped = when {
                hue == null -> null
                hue < 0 -> ((hue % 360) + 360) % 360
                hue >= 360 -> hue % 360
                else -> hue
            }
            return ThemeChoice(paletteId, wrapped)
        }
    }
}
