package com.ramadanplus.prayer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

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
        Log.i(TAG, "adhan fired for ${name.name}")
        AdhanNotifier.show(context, name)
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
    }
}
