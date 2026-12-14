package com.ramadanplus.core.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import com.ramadanplus.core.design.CreamScheme
import com.ramadanplus.core.design.NightScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The default palette has to be the scheme the approved screens were built on, role for role.
 *
 * This is the test that makes "a fresh install looks exactly like the screens he approved" a fact
 * rather than a hope. It compares every role, not the four obvious ones, because the bug this whole
 * area exists for was a role nobody looked at: a chip drawing from `secondaryContainer`.
 */
class PaletteIdentityTest {

    private fun roles(scheme: ColorScheme): List<Pair<String, Int>> = listOf(
        "background" to scheme.background.toArgb(),
        "onBackground" to scheme.onBackground.toArgb(),
        "surface" to scheme.surface.toArgb(),
        "onSurface" to scheme.onSurface.toArgb(),
        "surfaceVariant" to scheme.surfaceVariant.toArgb(),
        "onSurfaceVariant" to scheme.onSurfaceVariant.toArgb(),
        "primary" to scheme.primary.toArgb(),
        "onPrimary" to scheme.onPrimary.toArgb(),
        "primaryContainer" to scheme.primaryContainer.toArgb(),
        "onPrimaryContainer" to scheme.onPrimaryContainer.toArgb(),
        "inversePrimary" to scheme.inversePrimary.toArgb(),
        "secondary" to scheme.secondary.toArgb(),
        "onSecondary" to scheme.onSecondary.toArgb(),
        "secondaryContainer" to scheme.secondaryContainer.toArgb(),
        "onSecondaryContainer" to scheme.onSecondaryContainer.toArgb(),
        "tertiary" to scheme.tertiary.toArgb(),
        "onTertiary" to scheme.onTertiary.toArgb(),
        "tertiaryContainer" to scheme.tertiaryContainer.toArgb(),
        "onTertiaryContainer" to scheme.onTertiaryContainer.toArgb(),
        "surfaceTint" to scheme.surfaceTint.toArgb(),
        "inverseSurface" to scheme.inverseSurface.toArgb(),
        "inverseOnSurface" to scheme.inverseOnSurface.toArgb(),
        "error" to scheme.error.toArgb(),
        "onError" to scheme.onError.toArgb(),
        "errorContainer" to scheme.errorContainer.toArgb(),
        "onErrorContainer" to scheme.onErrorContainer.toArgb(),
        "outline" to scheme.outline.toArgb(),
        "outlineVariant" to scheme.outlineVariant.toArgb(),
        "scrim" to scheme.scrim.toArgb(),
        "surfaceBright" to scheme.surfaceBright.toArgb(),
        "surfaceDim" to scheme.surfaceDim.toArgb(),
        "surfaceContainer" to scheme.surfaceContainer.toArgb(),
        "surfaceContainerLow" to scheme.surfaceContainerLow.toArgb(),
        "surfaceContainerLowest" to scheme.surfaceContainerLowest.toArgb(),
        "surfaceContainerHigh" to scheme.surfaceContainerHigh.toArgb(),
        "surfaceContainerHighest" to scheme.surfaceContainerHighest.toArgb(),
    )

    private fun assertSameRoles(expected: ColorScheme, actual: ColorScheme, label: String) {
        val want = roles(expected)
        val got = roles(actual)
        assertEquals("$label: role count", want.size, got.size)
        for (i in want.indices) {
            assertEquals(
                "$label: ${want[i].first}",
                want[i].second.toUInt().toString(16),
                got[i].second.toUInt().toString(16),
            )
        }
    }

    @Test
    fun theDefaultPalettesDayIsTheApprovedCreamSchemeRoleForRole() {
        assertSameRoles(CreamScheme, Palettes.default.scheme(dark = false), "paper & gold, day")
    }

    @Test
    fun theDefaultPalettesNightIsTheApprovedNightSchemeRoleForRole() {
        assertSameRoles(NightScheme, Palettes.default.scheme(dark = true), "paper & gold, night")
    }

    @Test
    fun everyShippedPaletteBuildsASchemeThatMatchesWhatItDeclares() {
        // Each half is checked against its own declared ground, not against the half's name: a palette
        // like «ليل» is dark in both halves on purpose, and the first version of this test called that
        // a failure because it assumed day means light.
        for (palette in Palettes.all) {
            for (dark in listOf(false, true)) {
                val tokens = palette.tokens(dark)
                val ground = palette.scheme(dark).background.luminance()
                if (tokens.dark) {
                    assertTrue("${palette.id} declares a dark half but draws a light ground", ground < 0.25)
                } else {
                    assertTrue("${palette.id} declares a light half but draws a dark ground", ground > 0.5)
                }
            }
        }
    }

    private fun androidx.compose.ui.graphics.Color.luminance(): Double =
        AccentMath.luminance(toArgb())

    @Test
    fun aNightPaletteIsActuallyDarkAndADayPaletteIsActuallyLight() {
        // Guards a copy-paste: a night palette whose background is the cream value would pass every
        // other test in this file and be unreadable on the phone.
        assertTrue(Palettes.default.scheme(dark = true).background.luminance() < 0.2)
        assertTrue(Palettes.default.scheme(dark = false).background.luminance() > 0.5)
    }
}
