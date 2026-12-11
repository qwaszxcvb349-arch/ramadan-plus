package com.ramadanplus.prayer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.notifications.AndroidNotificationPrefs
import com.ramadanplus.notifications.NotificationKind
import com.ramadanplus.notifications.NotificationSettingsStore

/**
 * A reminder the person asked for, arriving.
 *
 * It checks the switch again before it posts: an alarm can outlive the setting that made it - the
 * person turns the wird reminder off while the alarm is already set - and a notification for
 * something they turned off is worse than a missing one.
 *
 * The notification is silent and short. The adhan has its own path and its own sound; these are
 * reminders to do something, not a call to prayer, and they must not ring like one.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kind = NotificationKind.fromKey(intent.getStringExtra(EXTRA_KIND) ?: "") ?: return
        val settings = NotificationSettingsStore(AndroidNotificationPrefs(context))
        if (!settings.isOn(kind)) {
            Log.i(TAG, "${kind.key} fired but is switched off; nothing shown")
            return
        }
        val name = prayerFor(kind)
        if (name != null) {
            AdhanNotifier.show(context, name, silent = true)
        } else {
            AdhanNotifier.showReminder(context, kind)
        }
        // One alarm per kind means this one is now spent. The next one goes in immediately, so a
        // phone that is never opened again still gets tomorrow's suhoor and iftar.
        MealReminders.scheduleAll(context)
        Reminders.scheduleAll(context)
        QadrReminders.scheduleAll(context)
    }

    /** The reminder kinds that are really a prayer notification in disguise. */
    private fun prayerFor(kind: NotificationKind): PrayerName? = when (kind) {
        NotificationKind.Iftar -> PrayerName.MAGHRIB
        NotificationKind.Fajr -> PrayerName.FAJR
        else -> null
    }

    companion object {
        private const val TAG = "RamadanReminders"
        const val EXTRA_KIND = "reminder_kind"
    }
}
