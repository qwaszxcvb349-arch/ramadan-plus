package com.ramadanplus.ui.nav

import android.content.Context
import com.ramadanplus.core.model.TopDestination

/**
 * Which half of the app the shell is showing.
 *
 * One root state, not two navigation stacks. The religious side is what the app opens on and what
 * its back stack holds; the WhatsApp side is a mode over the same graph whose bottom bar is a
 * different five slots. The routes do not change, so a chat opened in the mode is the same chat
 * screen, reached the same way.
 */
enum class AppMode { Religious, WhatsApp }

/**
 * The five slots of the messaging bar, in the order the mode shows them, with the route each one
 * opens. Chats is the landing tab: it is the surface a person opens a messenger for.
 */
enum class WhatsAppTab(val route: String, val labelAr: String, val tag: String) {
    Updates(Routes.Statuses, "التحديثات", "wa_tab_updates"),
    Calls(Routes.Calls, "المكالمات", "wa_tab_calls"),
    Contacts(Routes.ContactsList, "جهات الاتصال", "wa_tab_contacts"),
    Chats(Routes.ChatList, "المحادثات", "wa_tab_chats"),
    You(Routes.ModeYou, "حسابي", "wa_tab_you"),
    ;

    companion object {
        val landing: WhatsAppTab = Chats

        fun forRoute(route: String?): WhatsAppTab? = entries.firstOrNull { it.route == route }
    }
}

/**
 * The mode survives the process, and it survives it in a state a person can leave.
 *
 * A stored mode that cannot be read falls back to [AppMode.Religious] rather than to the mode: the
 * failure a person must never meet is opening the app inside WhatsApp on a screen with no way back.
 */
object AppModeStore {

    private const val PREFS = "shell_mode"
    private const val KEY = "mode"

    fun read(context: Context): AppMode {
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return if (stored == AppMode.WhatsApp.name) AppMode.WhatsApp else AppMode.Religious
    }

    fun write(context: Context, mode: AppMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, mode.name).apply()
        // Published as well as stored: the theme above the shell draws per half, and a mode change
        // that only reached the file would leave the messaging side wearing the religious side's
        // palette until the next launch.
        memory(context).value = mode
    }

    /** The mode as a snapshot, for anything above the shell that has to follow it. */
    fun memory(context: Context): androidx.compose.runtime.MutableState<AppMode> =
        state ?: androidx.compose.runtime.mutableStateOf(read(context)).also { state = it }

    private var state: androidx.compose.runtime.MutableState<AppMode>? = null
}
