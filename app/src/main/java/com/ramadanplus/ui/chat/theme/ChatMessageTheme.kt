package com.ramadanplus.ui.chat.theme

import androidx.compose.ui.graphics.Color

/**
 * §1.2 — the four message themes, each a paired light and dark palette.
 *
 * The spec's reason for four instead of one is in the sentence that introduces them: they are all
 * low-chroma, so the accent stays the one saturated thing on the screen. That is the rule this file
 * keeps. Nothing here is brighter than a sheet of paper, and the WhatsApp mint (#D9FDD3) and its dark
 * teal (#005C4B) are absent on purpose: those two are the colours that would make the app look like
 * a skin of another app instead of its own thing.
 *
 * The model is plain data and a pure lookup, so the contrast rule can be tested without a screen.
 * `ChatColorsTheming` is what turns a palette into the colours the thread draws with.
 */
enum class ChatMessageTheme(val id: String) {
    /** §1.2's default: the colour of a page of a mushaf. */
    PARCHMENT("parchment"),

    /** A cool, blue-leaning dark: the night the Qur'an was first read. */
    NIGHT_VIGIL("night_vigil"),

    /** Warm olive, the paper of Andalusian manuscripts. */
    OLIVE("olive"),

    /** Neutral greys, for a page that stays out of the way. */
    INK("ink"),
    ;

    companion object {
        val Default: ChatMessageTheme = PARCHMENT

        /** The stored id, or the default when the file holds one this build does not know. */
        fun byId(id: String?): ChatMessageTheme = entries.firstOrNull { it.id == id } ?: Default
    }
}

/**
 * One theme in one mode: the canvas, the two bubbles, and the two text colours.
 *
 * [incomingBorder] is §1.2's 1dp edge on the incoming bubble, which exists because an incoming
 * bubble and the canvas are both near-white in the light palettes and the edge is what separates
 * them. Null means the pair already separates itself and no line is drawn.
 */
data class ChatThemePalette(
    val canvas: Color,
    val outgoing: Color,
    val incoming: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val incomingBorder: Color? = null,
)

/** §1.2's table, written once, as colours. */
object ChatMessageThemes {

    private val LIGHT_PRIMARY = Color(0xFF141A17)
    private val LIGHT_SECONDARY = Color(0xFF4E5B54)
    private val DARK_PRIMARY = Color(0xFFEEF2EF)
    private val DARK_SECONDARY = Color(0xFF9BA8A1)

    fun palette(theme: ChatMessageTheme, night: Boolean): ChatThemePalette = when (theme) {
        ChatMessageTheme.PARCHMENT -> if (night) {
            ChatThemePalette(
                canvas = Color(0xFF0D1110),
                outgoing = Color(0xFF1C2A24),
                incoming = Color(0xFF171C1A),
                primaryText = DARK_PRIMARY,
                secondaryText = DARK_SECONDARY,
                incomingBorder = Color(0xFF262E2B),
            )
        } else {
            ChatThemePalette(
                canvas = Color(0xFFF5F2EB),
                outgoing = Color(0xFFE3ECE6),
                incoming = Color(0xFFFFFFFF),
                primaryText = LIGHT_PRIMARY,
                secondaryText = LIGHT_SECONDARY,
                incomingBorder = Color(0xFFE2DDD2),
            )
        }

        ChatMessageTheme.NIGHT_VIGIL -> if (night) {
            ChatThemePalette(
                canvas = Color(0xFF0C0F14),
                outgoing = Color(0xFF1B2332),
                incoming = Color(0xFF151922),
                primaryText = DARK_PRIMARY,
                secondaryText = DARK_SECONDARY,
            )
        } else {
            ChatThemePalette(
                canvas = Color(0xFFF1F3F7),
                outgoing = Color(0xFFE1E7F0),
                incoming = Color(0xFFFFFFFF),
                primaryText = LIGHT_PRIMARY,
                secondaryText = LIGHT_SECONDARY,
            )
        }

        ChatMessageTheme.OLIVE -> if (night) {
            ChatThemePalette(
                canvas = Color(0xFF11110E),
                outgoing = Color(0xFF25251D),
                incoming = Color(0xFF1A1A16),
                primaryText = DARK_PRIMARY,
                secondaryText = DARK_SECONDARY,
            )
        } else {
            ChatThemePalette(
                canvas = Color(0xFFF4F1EA),
                outgoing = Color(0xFFE7E5D8),
                incoming = Color(0xFFFCFBF8),
                primaryText = LIGHT_PRIMARY,
                secondaryText = LIGHT_SECONDARY,
            )
        }

        ChatMessageTheme.INK -> if (night) {
            ChatThemePalette(
                canvas = Color(0xFF0A0A0A),
                outgoing = Color(0xFF222224),
                incoming = Color(0xFF161618),
                primaryText = DARK_PRIMARY,
                secondaryText = DARK_SECONDARY,
            )
        } else {
            ChatThemePalette(
                canvas = Color(0xFFF2F2F2),
                outgoing = Color(0xFFE4E4E6),
                incoming = Color(0xFFFFFFFF),
                primaryText = LIGHT_PRIMARY,
                secondaryText = LIGHT_SECONDARY,
            )
        }
    }

    /** The eight palettes, in the order the picker draws them: the theme, then its two modes. */
    fun all(): List<Pair<ChatMessageTheme, Boolean>> =
        ChatMessageTheme.entries.flatMap { theme -> listOf(theme to false, theme to true) }

    /** §1.2's two forbidden colours, kept as a value so a test can name them rather than retype them. */
    val FORBIDDEN: List<Color> = listOf(Color(0xFFD9FDD3), Color(0xFF005C4B))
}
