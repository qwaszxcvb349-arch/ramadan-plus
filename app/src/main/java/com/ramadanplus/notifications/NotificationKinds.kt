package com.ramadanplus.notifications

import android.content.Context

/**
 * Every kind of notification the prompt asks for, and whether this app can actually deliver it
 * today.
 *
 * The distinction is the point of the enum. A kind marked [deliverable] is one the app schedules
 * itself, from data it already has on the phone: prayer times, the Fajr record, the deed plan, the
 * adhkar. A kind that is not deliverable needs something to arrive from outside - a message, a gift,
 * a group reminder - and there is no push channel in this app yet, so a switch for it would be a
 * switch that changes nothing.
 *
 * The prompt asks for independent control of each kind. That control exists for every kind below;
 * what differs is whether flipping it has an effect today, and the screen says which.
 */
enum class NotificationKind(
    val key: String,
    val labelAr: String,
    val deliverable: Boolean,
    val defaultOn: Boolean,
) {
    Prayer("prayer", "مواقيت الصلاة والأذان", deliverable = true, defaultOn = true),
    Suhoor("suhoor", "السحور", deliverable = true, defaultOn = true),
    Imsak("imsak", "الإمساك", deliverable = true, defaultOn = false),
    Iftar("iftar", "الإفطار", deliverable = true, defaultOn = true),
    Adhkar("adhkar", "أذكار الصباح والمساء", deliverable = true, defaultOn = true),
    Wird("wird", "الورد القرآني", deliverable = true, defaultOn = false),
    Fajr("fajr", "رجال الفجر", deliverable = true, defaultOn = true),
    DailyDeed("daily_deed", "عمل اليوم", deliverable = true, defaultOn = true),
    // The odd nights of the last ten. It has its own kind rather than riding on another one because
    // a person may want to be reminded of Laylat al-Qadr without wanting any other reminder.
    Qadr("qadr", "ليلة القدر", deliverable = true, defaultOn = true),
    // Messages became deliverable with the realtime socket: a pushed message now reaches a
    // notification from the foreground service, so this switch changes something real.
    Messages("messages", "الرسائل", deliverable = true, defaultOn = true),
    Gifts("gifts", "الهدايا", deliverable = false, defaultOn = true),
    GroupReminders("group_reminders", "تذكيرات المجموعات", deliverable = false, defaultOn = true),
    ;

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
