package com.ramadanplus.prayer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ramadanplus.adhan.AdhanChoice
import com.ramadanplus.adhan.AdhanSettingsStore

/**
 * The prayer alarm. It posts the notification and then puts the next alarm in, so the chain
 * survives without anything staying awake between prayers.
 */
class AdhanReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val name = PrayerNames.fromKey(intent.getStringExtra(AdhanScheduler.EXTRA_NAME))
        if (name == null) {
            Log.w(TAG, "alarm fired with no prayer name; nothing shown")
            return
        }
        // Written before anything else: if posting the notification or starting the player throws,
        // the record of when the alarm arrived is still there, which is the fact a late adhan is
        // diagnosed from.
        AdhanFireLog.record(
            context = context,
            name = name,
            scheduledAt = intent.getLongExtra(AdhanScheduler.EXTRA_AT, 0L),
            firedAt = System.currentTimeMillis(),
        )
        val choice = AdhanSettingsStore(context).load().choiceFor(name)
        Log.i(TAG, "adhan fired for ${name.name} ($choice)")
        if (choice == AdhanChoice.RING) {
            // The chosen sound is played by the app itself, because a notification channel cannot
            // point at a recording in the app's private storage and cannot change its sound later.
            AdhanPlaybackService.start(context, name)
        } else if (choice == AdhanChoice.NOTIFY) {
            AdhanNotifier.show(context, name, silent = true)
        }
        AdhanScheduler.scheduleNext(context)
    }

    private companion object {
        const val TAG = "RamadanAdhan"
    }
}

/**
 * After a restart the alarms are gone, so the chain is rebuilt. Without this the adhan stops for
 * good the first time the phone reboots, which is the quiet failure this receiver exists to stop.
 */
class PrayerBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        Log.i("RamadanAdhan", "boot completed; rebuilding the adhan chain")
        AdhanScheduler.scheduleNext(context)
        MealReminders.scheduleAll(context)
        Reminders.scheduleAll(context)
        QadrReminders.scheduleAll(context)
    }
}
