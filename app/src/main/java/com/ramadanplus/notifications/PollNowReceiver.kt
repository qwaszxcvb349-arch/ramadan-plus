package com.ramadanplus.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

/**
 * Runs one poll immediately, for a device proof.
 *
 * The periodic schedule is fifteen minutes, so a device run cannot wait for it. This receiver is
 * registered in the debug manifest only (app/src/debug/AndroidManifest.xml), which means a build a
 * person installs has no way to trigger it - the class exists, but nothing listens for it in a
 * release build.
 */
class PollNowReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        WorkManager.getInstance(context)
            .enqueue(OneTimeWorkRequestBuilder<PushPollWorker>().build())
    }

    companion object {
        const val ACTION = "com.ramadanplus.POLL_NOW"
    }
}
