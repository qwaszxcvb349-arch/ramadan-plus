package com.ramadanplus.ui.chat.theme

import androidx.compose.ui.graphics.Color
import com.ramadanplus.ui.chat.ChatColors

/**
 * §14 X1 and X4 applied to the chat's own palette: the accent on the live marks, and the bubble the
 * accent derives.
 *
 * It takes the palette rather than building one, so §1 and §2 stay in one place - `ChatSurface`'s
 * token table - and this file only says what the customisation changes about it:
 *
 *  - the action colour becomes the accent, which is what draws the send circle, the mic, and the mic
 *    badge on a voice row;
 *  - the outgoing bubble becomes the derived shade, and stays WhatsApp's own bubble while the accent
 *    is the default;
 *  - the read tick stays blue in every case, because §14 says it is a meaning and not decoration.
 *
 * [night] is the theme that was actually resolved, not the phone's setting: a person who chose night
 * on a phone in day mode gets the night bubble.
 */
fun ChatColors.themed(customisation: ChatCustomisation, night: Boolean): ChatColors {
    // §1.2 first: the theme replaces the canvas, the two bubbles and both text colours together, so
    // a parchment thread never keeps one bubble from the WhatsApp palette it started life in.
    val palette = ChatMessageThemes.palette(customisation.theme, night)
    val base = copy(
        wallpaper = palette.canvas,
        incoming = palette.incoming,
        outgoing = palette.outgoing,
        primaryText = palette.primaryText,
        secondaryText = palette.secondaryText,
        tertiaryText = palette.secondaryText,
    )
    // Then §14's accent, which is allowed to change the outgoing bubble only while it is not the
    // default: the default bubble is the theme's own, and that is the point of having themes.
    val bubble = ChatContrast.bubbleFor(customisation.accent, night)?.let { Color(it) } ?: base.outgoing
    return base.copy(
        outgoing = bubble,
        action = customisation.accent.color,
    )
}
