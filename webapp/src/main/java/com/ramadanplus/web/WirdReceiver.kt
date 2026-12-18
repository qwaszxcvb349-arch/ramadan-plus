package com.ramadanplus.web

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * The wird reminder ringing: a notification naming today's pages, and the next day's alarm on the
 * way out, so one ring is enough to keep the plan alive.
 */
class WirdReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        WirdReminder.ensureChannel(context)
        val plan = WirdReminder.plan(context)
        post(context, plan?.optInt("pages") ?: 0)
        val rearmed = WirdReminder.rearm(context)
        android.util.Log.i(
            "RamadanPlusWird",
            "wird reminder posted (" + (plan?.optInt("pages") ?: 0) + " pages); rearmed=" + rearmed,
        )
    }

    private fun post(context: Context, pages: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            android.util.Log.w("RamadanPlusWird", "the wird reminder had no notification permission")
            return
        }
        val open = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val content = PendingIntent.getActivity(
            context,
            4201,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (pages > 0) "ورد النهارده " + pages + " صفحة" else "وقت ورد القرآن"
        val notification = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, WirdReminder.CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        })
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("وردك مستنيك")
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(content)
            .addAction(Reminders.stopAction(context, 4201))
            .build()
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(4201, notification)
    }
}
