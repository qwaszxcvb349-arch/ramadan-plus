package com.ramadanplus.ui.chat.media

import android.content.Context
import android.content.SharedPreferences

/**
 * What this phone remembers about a view-once message it received.
 *
 * The server owns the rule (the message is marked, a second download is refused, and the sender is
 * told when it was opened). This is the half the phone has to hold on its own: M11 says the row
 * cannot be opened again "حتى لو قفل الشات وفتحه", so the open is written down before the file is
 * shown and read back the next time the row is drawn.
 *
 * Two facts per message: when it was opened, and the first time this phone drew it. The second one
 * exists only because the row needs an age for the fourteen days and `ChatBubble` carries a
 * formatted time label rather than an instant.
 */
class ViewOnceLedger private constructor(private val prefs: SharedPreferences) {

    /** When the recipient opened this message, or null while it is still sealed. */
    fun openedAt(key: String): Long? = prefs.getLong(OPENED + key, 0L).takeIf { it > 0L }

    fun isOpened(key: String): Boolean = openedAt(key) != null

    /** The first time this phone drew the row. Recorded once and never moved afterwards. */
    fun firstSeenAt(key: String, nowMillis: Long): Long {
        val known = prefs.getLong(SEEN + key, 0L)
        if (known > 0L) return known
        prefs.edit().putLong(SEEN + key, nowMillis).apply()
        return nowMillis
    }

    /**
     * Records the open. Called before the file is shown, so a crash in the viewer cannot leave a
     * message that can be opened a second time.
     */
    fun markOpened(key: String, atMillis: Long) {
        prefs.edit().putLong(OPENED + key, atMillis).apply()
    }

    fun forget(key: String) {
        prefs.edit().remove(OPENED + key).remove(SEEN + key).apply()
    }

    /** For a sign-out: nothing here should outlive the account that received it. */
    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val FILE = "chat_media_view_once"
        private const val OPENED = "opened:"
        private const val SEEN = "seen:"

        @Volatile
        private var shared: ViewOnceLedger? = null

        fun of(context: Context): ViewOnceLedger {
            shared?.let { return it }
            return synchronized(this) {
                val existing = shared
                if (existing != null) {
                    existing
                } else {
                    val created = ViewOnceLedger(
                        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE),
                    )
                    shared = created
                    created
                }
            }
        }
    }
}

/**
 * §13's view-once rules as arithmetic, so the row and the viewer cannot disagree about them.
 *
 * The validity is the report's: fourteen days without an open, then "منتهية". The open is one
 * attempt for the recipient and none at all for the sender, which the report calls a strict
 * client-side check (M12).
 */
object ViewOnceRules {

    const val VALIDITY_DAYS = 14

    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    fun expiryAt(firstSeenMillis: Long): Long = firstSeenMillis + VALIDITY_DAYS * DAY_MILLIS

    /**
     * The phase, from both sides of the rule.
     *
     * [serverOpened] is the receipt the sender's copy carries, and [serverCanOpen] is the
     * recipient's `can_open`. A message the server says is spent is spent whatever this phone
     * thinks, and one the server says cannot be opened any more is expired even before the phone's
     * own fourteen days are up.
     */
    fun phase(
        openedAtMillis: Long?,
        firstSeenMillis: Long,
        nowMillis: Long,
        serverOpened: Boolean = false,
        serverCanOpen: Boolean? = null,
    ): ViewOncePhase = when {
        openedAtMillis != null || serverOpened -> ViewOncePhase.Opened
        serverCanOpen == false -> ViewOncePhase.Expired
        nowMillis >= expiryAt(firstSeenMillis) -> ViewOncePhase.Expired
        else -> ViewOncePhase.Sealed
    }

    /** M10 and M12: the recipient opens it once; the sender never opens what they sent. */
    fun canOpen(mine: Boolean, viewOnce: Boolean, phase: ViewOncePhase): Boolean =
        viewOnce && !mine && phase == ViewOncePhase.Sealed

    /** M15: nothing that was sent as view-once may be forwarded, saved or turned into a sticker. */
    fun survivesForwarding(viewOnce: Boolean): Boolean = !viewOnce

    /** A sticker is never view-once: the report says that combination does not exist. */
    fun allowsViewOnce(kind: MediaKind): Boolean = kind != MediaKind.Sticker
}
