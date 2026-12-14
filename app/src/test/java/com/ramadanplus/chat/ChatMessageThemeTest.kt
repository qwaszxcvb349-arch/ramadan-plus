package com.ramadanplus.chat

import androidx.compose.ui.graphics.Color
import com.ramadanplus.ui.chat.theme.ChatMessageTheme
import com.ramadanplus.ui.chat.theme.ChatMessageThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * §1.2's four themes, checked as numbers rather than looked at.
 *
 * Three things can go wrong in a palette and none of them is visible in a screenshot taken in one
 * mode on one phone: a text colour that stops being legible on one of the two bubbles, a bubble that
 * quietly becomes WhatsApp's mint, and a stored id that no longer resolves so the app falls back to
 * parchment without saying so. Each of those is a test here.
 */
class ChatMessageThemeTest {

    private fun luminance(color: Color): Double {
        fun channel(v: Float): Double {
            val c = v.toDouble()
            return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun everyThemeAndModeKeepsItsTextLegibleOnTheCanvasAndOnBothBubbles() {
        val failures = mutableListOf<String>()
        for ((theme, night) in ChatMessageThemes.all()) {
            val p = ChatMessageThemes.palette(theme, night)
            val where = "${theme.id} ${if (night) "night" else "light"}"
            listOf("canvas" to p.canvas, "outgoing" to p.outgoing, "incoming" to p.incoming).forEach { (name, background) ->
                val primary = contrast(p.primaryText, background)
                val secondary = contrast(p.secondaryText, background)
                if (primary < 4.5) failures += "$where primary on $name is ${"%.2f".format(primary)}:1"
                if (secondary < 4.5) failures += "$where secondary on $name is ${"%.2f".format(secondary)}:1"
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun noThemeIsWhatsAppsMintOrItsDarkTeal() {
        val forbidden = ChatMessageThemes.FORBIDDEN.toSet()
        val found = mutableListOf<String>()
        for ((theme, night) in ChatMessageThemes.all()) {
            val p = ChatMessageThemes.palette(theme, night)
            listOf("canvas" to p.canvas, "outgoing" to p.outgoing, "incoming" to p.incoming).forEach { (name, color) ->
                if (color in forbidden) found += "${theme.id} ${if (night) "night" else "light"} $name"
            }
        }
        assertTrue("a bubble or canvas uses the forbidden colour: $found", found.isEmpty())
    }

    @Test
    fun aStoredIdComesBackAsItselfAndAnUnknownOneAsParchment() {
        ChatMessageTheme.entries.forEach { theme ->
            assertEquals(theme, ChatMessageTheme.byId(theme.id))
        }
        assertEquals(ChatMessageTheme.PARCHMENT, ChatMessageTheme.byId("no_such_theme"))
        assertEquals(ChatMessageTheme.PARCHMENT, ChatMessageTheme.byId(null))
    }

    @Test
    fun theDefaultIsTheOneTheSpecNamesAndTheTwoModesAreNeverTheSamePalette() {
        assertEquals(ChatMessageTheme.PARCHMENT, ChatMessageTheme.Default)
        for (theme in ChatMessageTheme.entries) {
            val light = ChatMessageThemes.palette(theme, night = false)
            val night = ChatMessageThemes.palette(theme, night = true)
            assertTrue("${theme.id} draws the same canvas in both modes", light.canvas != night.canvas)
            assertTrue("${theme.id} draws the same outgoing bubble in both modes", light.outgoing != night.outgoing)
            assertTrue("${theme.id} draws the same incoming bubble in both modes", light.incoming != night.incoming)
        }
    }

    @Test
    fun theEightPalettesThePickerDrawsAreEightDistinctCanvases() {
        val canvases = ChatMessageThemes.all().map { (theme, night) ->
            ChatMessageThemes.palette(theme, night).canvas
        }
        assertEquals(8, canvases.size)
        assertEquals(8, canvases.toSet().size)
    }
}
