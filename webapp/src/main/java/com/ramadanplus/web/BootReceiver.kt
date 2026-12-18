package com.ramadanplus.web

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * A reboot clears every alarm. The place and the angles are on the phone, so the whole window is
 * computed and registered again on boot instead of waiting for someone to open the app.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val scheduled = AdhanEngine.rearm(context)
        android.util.Log.i("RamadanPlusAdhan", "boot: rescheduled " + scheduled + " adhan alarms")
        // The wird reminder is one alarm, and a reboot clears it the same way.
        val wird = WirdReminder.rearm(context)
        android.util.Log.i("RamadanPlusWird", "boot: wird reminder re-armed=" + wird)
        // The dhikr read aloud is one alarm on the same clock, and the repeating one is another:
        // a reminder that dies on restart teaches the person to trust something that stops.
        val dhikr = DhikrVoice.rearm(context)
        android.util.Log.i("RamadanPlusDhikr", "boot: dhikr voice re-armed=" + dhikr)
        val repeat = DhikrVoice.rearmRepeat(context)
        android.util.Log.i("RamadanPlusDhikr", "boot: repeating dhikr re-armed=" + repeat)
        // The widget's minute hand is an alarm too, and a reboot clears it.
        PrayerWidgetProvider.refreshAll(context)
        PrayerWidgetTicker.arm(context)
        android.util.Log.i("RamadanPlusWidget", "boot: widget redrawn and its tick armed")
    }
}
