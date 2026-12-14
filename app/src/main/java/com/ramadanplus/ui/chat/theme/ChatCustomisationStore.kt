package com.ramadanplus.ui.chat.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext

/**
 * Where the customisation is kept: the same file the wall paper already uses, with three more keys.
 *
 * §18 put the wall paper's choice in `chat_wallpaper`, and §14 X5 says the customisation is local
 * the same way - not a server setting, not synced between devices. So this extends that one file
 * instead of opening a second one beside it: one place on the phone holds the chat's whole look, and
 * a backup or a wipe of it takes the theme with it.
 *
 * The wall paper's own key is untouched here; `ChatWallpaperStore` still owns it.
 */
class ChatCustomisationStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(): ChatCustomisation = ChatCustomisation(
        followSystem = prefs.getBoolean(KEY_FOLLOW_SYSTEM, true),
        night = prefs.getBoolean(KEY_NIGHT, false),
        accent = ChatAccent.parse(prefs.getString(KEY_ACCENT, null)),
        bubble = ChatBubbleStyle.byId(prefs.getString(KEY_BUBBLE, null)),
        theme = ChatMessageTheme.byId(prefs.getString(KEY_THEME, null)),
    )

    fun save(customisation: ChatCustomisation) {
        prefs.edit()
            .putBoolean(KEY_FOLLOW_SYSTEM, customisation.followSystem)
            .putBoolean(KEY_NIGHT, customisation.night)
            .putString(KEY_ACCENT, customisation.accent.encode())
            .putString(KEY_BUBBLE, customisation.bubble.id)
            .putString(KEY_THEME, customisation.theme.id)
            .apply()
    }

    companion object {
        /** §18's file, extended rather than duplicated. */
        const val FILE = "chat_wallpaper"

        private const val KEY_FOLLOW_SYSTEM = "appearance_follow_system"
        private const val KEY_NIGHT = "appearance_night"
        private const val KEY_ACCENT = "appearance_accent"
        private const val KEY_BUBBLE = "appearance_bubble"
        private const val KEY_THEME = "appearance_theme"
    }
}

/**
 * The choice, readable from anywhere in the process and observable from a composable.
 *
 * The wall paper sheet got away with reading the store once per screen, because only that screen
 * drew the wall paper. A theme and an accent are drawn by every chat surface at once, so the choice
 * lives in one snapshot state: a tap in the picker redraws the conversation behind it without a
 * restart, and without every screen having to remember to re-read the file.
 *
 * Written and read on the main thread only, which is where a tap and a composition both happen.
 */
object ChatCustomisationMemory {

    private var state: MutableState<ChatCustomisation>? = null

    fun of(context: Context): MutableState<ChatCustomisation> {
        state?.let { return it }
        val fresh = mutableStateOf(ChatCustomisationStore(context).load())
        state = fresh
        return fresh
    }

    /** Saves and publishes in one step, so the file and the screen cannot disagree. */
    fun write(context: Context, customisation: ChatCustomisation) {
        ChatCustomisationStore(context).save(customisation)
        of(context).value = customisation
    }
}

/** §14 X5: the choice as it stands, for any screen that draws a chat surface. */
@Composable
fun rememberChatCustomisation(): ChatCustomisation =
    ChatCustomisationMemory.of(LocalContext.current).value

/** The theme the app draws in: the phone's, unless the person chose one. */
@Composable
fun rememberChatNight(systemNight: Boolean = isSystemInDarkTheme()): Boolean =
    rememberChatCustomisation().isNight(systemNight)
