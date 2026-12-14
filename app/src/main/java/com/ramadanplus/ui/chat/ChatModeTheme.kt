package com.ramadanplus.ui.chat

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.ramadanplus.core.design.RamadanTypography

/**
 * The palette the messaging mode draws with.
 *
 * The mode is its own app: a device frame of the calls tab showed the religious gold on every
 * control that was not a list row - the back label, the «+», the filter chip, the link row, and the
 * initials in the avatars - on a white page. Gold on a messaging screen is the thing that reads as
 * "this is not WhatsApp", and the fix is not a colour per control: it is the scheme the controls
 * already ask the theme for.
 *
 * So every role the mode's screens use is set here, by day and by night, from the two approved
 * skins. Nothing outside the mode sees it: the religious side keeps the cream and the navy.
 */
private val ModeGreen = Color(0xFF25D366)
private val ModeGreenDeep = Color(0xFF128C7E)
private val ModeInk = Color(0xFF111B21)
private val ModeInkSoft = Color(0xFF667781)
private val ModeLine = Color(0xFFE9EDEF)
private val ModePaper = Color(0xFFFFFFFF)
private val ModePill = Color(0xFFF0F2F5)
private val NightPaper = Color(0xFF0B141A)
private val NightSurface = Color(0xFF202C33)
private val NightLine = Color(0xFF2A3942)
private val NightInk = Color(0xFFE9EDEF)
private val NightInkSoft = Color(0xFF8696A0)

/** Day: white page, grey pill and hairlines, ink for text, the green for anything that acts. */
val ModeDayScheme = lightColorScheme(
    primary = ModeGreenDeep,
    onPrimary = Color.White,
    primaryContainer = ModePill,
    onPrimaryContainer = ModeGreenDeep,
    secondary = ModeGreen,
    onSecondary = ModeInk,
    secondaryContainer = ModePill,
    onSecondaryContainer = ModeInk,
    tertiary = ModeInkSoft,
    onTertiary = Color.White,
    background = ModePaper,
    onBackground = ModeInk,
    surface = ModePaper,
    onSurface = ModeInk,
    surfaceVariant = ModePill,
    onSurfaceVariant = ModeInkSoft,
    surfaceTint = ModeGreen,
    inverseSurface = ModeInk,
    inverseOnSurface = ModePaper,
    error = Color(0xFFEA5A47),
    onError = Color.White,
    errorContainer = Color(0xFFFDE7E4),
    onErrorContainer = Color(0xFF7A1C12),
    outline = ModeLine,
    outlineVariant = ModeLine,
    scrim = Color.Black,
    surfaceBright = ModePaper,
    surfaceDim = ModePill,
    surfaceContainer = ModePill,
    surfaceContainerLow = ModePaper,
    surfaceContainerLowest = ModePaper,
    surfaceContainerHigh = ModePill,
    surfaceContainerHighest = ModePill,
)

/** Night: the near-black of the approved night skin, its own grey surfaces, light text. */
val ModeNightScheme = darkColorScheme(
    primary = ModeGreen,
    onPrimary = NightPaper,
    primaryContainer = NightSurface,
    onPrimaryContainer = ModeGreen,
    secondary = ModeGreen,
    onSecondary = NightPaper,
    secondaryContainer = NightSurface,
    onSecondaryContainer = NightInk,
    tertiary = NightInkSoft,
    onTertiary = NightPaper,
    background = NightPaper,
    onBackground = NightInk,
    surface = NightPaper,
    onSurface = NightInk,
    surfaceVariant = NightSurface,
    onSurfaceVariant = NightInkSoft,
    surfaceTint = ModeGreen,
    inverseSurface = NightInk,
    inverseOnSurface = NightPaper,
    error = Color(0xFFF15C6D),
    onError = NightPaper,
    errorContainer = Color(0xFF5C1B22),
    onErrorContainer = NightInk,
    outline = NightLine,
    outlineVariant = NightLine,
    scrim = Color.Black,
    surfaceBright = NightSurface,
    surfaceDim = NightPaper,
    surfaceContainer = NightSurface,
    surfaceContainerLow = NightPaper,
    surfaceContainerLowest = NightPaper,
    surfaceContainerHigh = NightSurface,
    surfaceContainerHighest = NightSurface,
)

/**
 * Draws [content] in the messaging palette.
 *
 * Wrapped around a mode screen, not around the whole app: the religious side keeps its own theme,
 * and a screen added to the mode later gets the right colours by being inside the same wrapper.
 */
@Composable
fun ChatModeTheme(enabled: Boolean = true, content: @Composable () -> Unit) {
    // Some of these routes are drawn on both sides: the chat list and the account tab exist in the
    // religious shell too, and they must keep the cream and the navy. Only the mode repaints them.
    if (!enabled) {
        content()
        return
    }
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) ModeNightScheme else ModeDayScheme,
        typography = RamadanTypography,
        content = content,
    )
}
