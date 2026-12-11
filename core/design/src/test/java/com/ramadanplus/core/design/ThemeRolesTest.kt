package com.ramadanplus.core.design

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Both schemes, checked against Material's own baseline.
 *
 * The bug this exists for: `FilterChip` draws its selected fill from `secondaryContainer`, neither
 * scheme set `secondaryContainer`, and Material filled it with its baseline purple. Nothing in a
 * diff, a compile or a unit test said a word; the first chips in the app came out lavender on a
 * cream screen and the only way to find out was to look at a picture of it.
 *
 * So: every role of both schemes is compared with the value Material would have used, and any role
 * still equal to it fails the build by name. [ALLOWED] is the short list where matching the
 * baseline is the deliberate choice, and each entry says why.
 */
class ThemeRolesTest {

    /**
     * Roles where matching the baseline is the deliberate choice, and why.
     *
     * - `scrim`: a scrim is black in every Material app; a cream scrim would not dim anything.
     * - `onPrimary`, `onError`, `onTertiary`, `surfaceContainerLowest` in the cream scheme: white,
     *   because that is what belongs there (light text on a dark fill, and the palest container on
     *   cream paper). The baseline is white too, so the values coincide. None of them is a role
     *   Material would have painted purple.
     */
    private val allowed = setOf(
        "scrim",
        "onPrimary",
        "onError",
        "onTertiary",
        "surfaceContainerLowest",
    )

    private fun rolesOf(scheme: ColorScheme): List<Pair<String, Color>> = listOf(
        "primary" to scheme.primary,
        "onPrimary" to scheme.onPrimary,
        "primaryContainer" to scheme.primaryContainer,
        "onPrimaryContainer" to scheme.onPrimaryContainer,
        "inversePrimary" to scheme.inversePrimary,
        "secondary" to scheme.secondary,
        "onSecondary" to scheme.onSecondary,
        "secondaryContainer" to scheme.secondaryContainer,
        "onSecondaryContainer" to scheme.onSecondaryContainer,
        "tertiary" to scheme.tertiary,
        "onTertiary" to scheme.onTertiary,
        "tertiaryContainer" to scheme.tertiaryContainer,
        "onTertiaryContainer" to scheme.onTertiaryContainer,
        "background" to scheme.background,
        "onBackground" to scheme.onBackground,
        "surface" to scheme.surface,
        "onSurface" to scheme.onSurface,
        "surfaceVariant" to scheme.surfaceVariant,
        "onSurfaceVariant" to scheme.onSurfaceVariant,
        "surfaceTint" to scheme.surfaceTint,
        "inverseSurface" to scheme.inverseSurface,
        "inverseOnSurface" to scheme.inverseOnSurface,
        "error" to scheme.error,
        "onError" to scheme.onError,
        "errorContainer" to scheme.errorContainer,
        "onErrorContainer" to scheme.onErrorContainer,
        "outline" to scheme.outline,
        "outlineVariant" to scheme.outlineVariant,
        "scrim" to scheme.scrim,
        "surfaceBright" to scheme.surfaceBright,
        "surfaceDim" to scheme.surfaceDim,
        "surfaceContainer" to scheme.surfaceContainer,
        "surfaceContainerLow" to scheme.surfaceContainerLow,
        "surfaceContainerLowest" to scheme.surfaceContainerLowest,
        "surfaceContainerHigh" to scheme.surfaceContainerHigh,
        "surfaceContainerHighest" to scheme.surfaceContainerHighest,
    )

    private fun rolesStillAtBaseline(scheme: ColorScheme, baseline: ColorScheme): List<String> {
        val defaults = rolesOf(baseline).toMap()
        return rolesOf(scheme)
            .filter { (name, value) -> name !in allowed && defaults[name] == value }
            .map { it.first }
    }

    @Test
    fun `no role in the cream scheme is still Material's baseline colour`() {
        val holes = rolesStillAtBaseline(CreamScheme, lightColorScheme())
        assertTrue(
            "these roles are unset, so Material is drawing its own baseline (purple) in them: $holes",
            holes.isEmpty(),
        )
    }

    @Test
    fun `no role in the night scheme is still Material's baseline colour`() {
        val holes = rolesStillAtBaseline(NightScheme, darkColorScheme())
        assertTrue(
            "these roles are unset, so Material is drawing its own baseline (purple) in them: $holes",
            holes.isEmpty(),
        )
    }

    @Test
    fun `a chip's label can be read on the chip in both schemes`() {
        // FilterChip and every other chip draw their selected fill from secondaryContainer and the
        // label from onSecondaryContainer. This is the pair the lavender chip failed.
        assertTrue(
            "cream chip label ${contrast(CreamScheme.onSecondaryContainer, CreamScheme.secondaryContainer)}:1",
            contrast(CreamScheme.onSecondaryContainer, CreamScheme.secondaryContainer) >= 4.5,
        )
        assertTrue(
            "night chip label ${contrast(NightScheme.onSecondaryContainer, NightScheme.secondaryContainer)}:1",
            contrast(NightScheme.onSecondaryContainer, NightScheme.secondaryContainer) >= 4.5,
        )
    }

    /**
     * `primary` is the role the screens draw text in: the next-prayer name, the points total, the
     * small "done" label under the deed. On cream it was GoldDeep, which measures 2.95:1 - readable
     * on a phone in a dark room and not readable in daylight. This is the pair that has to hold now.
     */
    @Test
    fun `text gold is readable on both papers and behind its own label`() {
        listOf(
            "cream primary on the cream background" to
                (CreamScheme.primary to CreamScheme.background),
            "cream primary on a white card" to
                (CreamScheme.primary to CreamScheme.surface),
            "cream white on the primary fill" to
                (CreamScheme.onPrimary to CreamScheme.primary),
            "night primary on the navy background" to
                (NightScheme.primary to NightScheme.background),
        ).forEach { (name, pair) ->
            val ratio = contrast(pair.first, pair.second)
            assertTrue("$name reads at $ratio:1, under 4.5:1", ratio >= 4.5)
        }
    }

    @Test
    fun `every container pair carries its label at 4_5 to 1 or better`() {
        listOf(
            "cream primaryContainer" to
                (CreamScheme.onPrimaryContainer to CreamScheme.primaryContainer),
            "night primaryContainer" to
                (NightScheme.onPrimaryContainer to NightScheme.primaryContainer),
            "cream secondaryContainer" to
                (CreamScheme.onSecondaryContainer to CreamScheme.secondaryContainer),
            "night secondaryContainer" to
                (NightScheme.onSecondaryContainer to NightScheme.secondaryContainer),
            "cream tertiaryContainer" to
                (CreamScheme.onTertiaryContainer to CreamScheme.tertiaryContainer),
            "night tertiaryContainer" to
                (NightScheme.onTertiaryContainer to NightScheme.tertiaryContainer),
            "cream errorContainer" to
                (CreamScheme.onErrorContainer to CreamScheme.errorContainer),
            "night errorContainer" to
                (NightScheme.onErrorContainer to NightScheme.errorContainer),
        ).forEach { (name, pair) ->
            val ratio = contrast(pair.first, pair.second)
            assertTrue("$name reads at $ratio:1, under 4.5:1", ratio >= 4.5)
        }
    }

    private fun channel(value: Int): Double {
        val c = value / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(color: Color): Double {
        val argb = color.toArgb()
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    private fun contrast(first: Color, second: Color): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }
}
