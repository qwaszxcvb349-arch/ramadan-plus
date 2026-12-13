package com.ramadanplus.notifications

import android.content.Context

/**
 * Every kind of notification the prompt asks for, and what it takes to deliver each one.
 *
 * The distinction is the point of the enum. A kind with [needsPush] false is scheduled by the app
 * itself, from data it already has on the phone: prayer times, the Fajr record, the deed plan, the
 * adhkar. A kind that needs push has to arrive from outside - a message, a gift, a group reminder -
 * and whether the phone can receive it depends on a channel existing at all, which is a fact about
 * the build and not a preference.
 *
 * So deliverability is a function of the channel, not a hardcoded flag: [deliverable] answers the
 * question for the channel this build actually has. The day a real channel is wired, every push
 * kind becomes deliverable at once and no screen has to be edited.
 */
enum class NotificationKind(
    val key: String,
    val labelAr: String,
    val needsPush: Boolean,
    val defaultOn: Boolean,
) {
    Prayer("prayer", "مواقيت الصلاة والأذان", needsPush = false, defaultOn = true),
    Suhoor("suhoor", "السحور", needsPush = false, defaultOn = true),
    Imsak("imsak", "الإمساك", needsPush = false, defaultOn = false),
    Iftar("iftar", "الإفطار", needsPush = false, defaultOn = true),
    Adhkar("adhkar", "أذكار الصباح والمساء", needsPush = false, defaultOn = true),
    Wird("wird", "الورد القرآني", needsPush = false, defaultOn = false),
    Fajr("fajr", "رجال الفجر", needsPush = false, defaultOn = true),
    DailyDeed("daily_deed", "عمل اليوم", needsPush = false, defaultOn = true),
    // The odd nights of the last ten. It has its own kind rather than riding on another one because
    // a person may want to be reminded of Laylat al-Qadr without wanting any other reminder.
    Qadr("qadr", "ليلة القدر", needsPush = false, defaultOn = true),
    // Messages became deliverable with the realtime socket: a pushed message now reaches a
    // notification from the foreground service, so this switch changes something real.
    Messages("messages", "الرسائل", needsPush = false, defaultOn = true),
    Gifts("gifts", "الهدايا", needsPush = true, defaultOn = true),
    GroupReminders("group_reminders", "تذكيرات المجموعات", needsPush = true, defaultOn = true),
    ;

    /**
     * Whether this app can deliver this kind, given [channel]. A kind the app schedules itself
     * needs nothing from outside; a push kind needs a channel that is actually configured.
     */
    fun deliverable(channel: PushChannel): Boolean = !needsPush || channel.configured

    companion object {
        fun fromKey(key: String): NotificationKind? = entries.firstOrNull { it.key == key }
    }
}

/** The two operations the settings need, so the rules can be tested without Android. */
interface NotificationPrefs {
    fun getBoolean(key: String, fallback: Boolean): Boolean
    fun setBoolean(key: String, value: Boolean)
}

/** The phone's own storage. One file, one key per kind. */
class AndroidNotificationPrefs(context: Context) : NotificationPrefs {

    private val prefs = context.applicationContext
        .getSharedPreferences("notification_settings", Context.MODE_PRIVATE)

    override fun getBoolean(key: String, fallback: Boolean): Boolean = prefs.getBoolean(key, fallback)

    override fun setBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }
}

/**
 * Which kinds the person wants, one switch each, kept on the phone.
 *
 * Absent means "whatever the kind's default is", so a kind added in a later version arrives with a
 * sensible state rather than silently off. Nothing here is server state: a notification preference
 * belongs to this phone, and a second phone may reasonably want different ones.
 */
class NotificationSettingsStore(private val prefs: NotificationPrefs) {

    fun isOn(kind: NotificationKind): Boolean = prefs.getBoolean(keyOf(kind), kind.defaultOn)

    fun set(kind: NotificationKind, on: Boolean) = prefs.setBoolean(keyOf(kind), on)

    /** Every kind and its current state, in the order the screen draws them. */
    fun snapshot(): Map<NotificationKind, Boolean> =
        NotificationKind.entries.associateWith { isOn(it) }

    private fun keyOf(kind: NotificationKind) = "on_" + kind.key
}
