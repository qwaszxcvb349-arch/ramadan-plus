package com.ramadanplus.web

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * A reboot clears every alarm. The wrapper keeps the last times the page computed, so the adhan is
 * scheduled again on boot instead of waiting for someone to open the app.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val times = AdhanTimesStore.today(context)
        if (times.isNotEmpty()) {
            AdhanScheduler.scheduleToday(context, times)
        }
    }
}
