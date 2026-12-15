package com.ramadanplus.ui.theme

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.ramadanplus.core.design.theme.ThemeChoice
import com.ramadanplus.ui.nav.AppMode

/**
 * The look each half of the app draws with, kept on the phone.
 *
 * Two halves, two choices: the religious side and the messaging side are separate rooms and a person
 * may want the cream page for prayer and a dark paper for chats. The value stored is
 * [ThemeChoice]'s own string - a palette id and an optional accent hue - so the file can never hold a
 * combination the app cannot draw, and a value from an older build falls back instead of crashing.
 *
 * Nothing here decides what the colours are: `ThemeChoice.resolve` does that, and the theme reads it.
 * This file only remembers which choice belongs to which half.
 */
class ThemeChoiceStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(half: AppMode): ThemeChoice =
        ThemeChoice.decode(prefs.getString(key(half), null))

    fun save(half: AppMode, choice: ThemeChoice) {
        prefs.edit().putString(key(half), choice.encode()).apply()
    }

    private fun key(half: AppMode): String = when (half) {
        AppMode.Religious -> KEY_RELIGIOUS
        AppMode.WhatsApp -> KEY_MESSAGING
    }

    companion object {
        const val FILE = "appearance_theme"

        private const val KEY_RELIGIOUS = "theme_religious"
        private const val KEY_MESSAGING = "theme_messaging"
    }
}

/**
 * The choice as a snapshot, so a tap in the picker redraws the app without a restart.
 *
 * The same shape the chat's own customisation uses: read once, keep in one state, write through one
 * function so the file and the screen cannot disagree.
 */
object ThemeChoiceMemory {

    private val states = mutableMapOf<AppMode, MutableState<ThemeChoice>>()

    fun of(context: Context, half: AppMode): MutableState<ThemeChoice> =
        states.getOrPut(half) { mutableStateOf(ThemeChoiceStore(context).load(half)) }

    fun write(context: Context, half: AppMode, choice: ThemeChoice) {
        ThemeChoiceStore(context).save(half, choice)
        of(context, half).value = choice
    }
}
