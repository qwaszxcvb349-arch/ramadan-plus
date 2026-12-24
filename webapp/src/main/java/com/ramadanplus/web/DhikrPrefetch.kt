package com.ramadanplus.web

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log

/**
 * Downloads the morning and evening recordings before they are needed.
 *
 * The site points each dhikr at its own recording in `data-duas-audio.json`, and the ones the daily
 * session reads are worth having on the phone: the session then runs with no network at all, which
 * is the case that matters - the phone on a table before Fajr. The rest of that file stays on demand,
 * because downloading two hundred recordings nobody opens would be size without a reason.
 *
 * Runs off the main thread, once per launch at most, and a failure costs nothing: the session plays
 * what it has, the dhikr with no file stays quiet, and the next launch tries again.
 */
object DhikrPrefetch {

    private const val TAG = "RamadanPlusDhikr"
    private const val PREFS = "dhikr_prefetch"
    private const val NOTIFICATION_ID = 4310
    private const val RETRY_MS = 6 * 60 * 60 * 1000L

    @Volatile
    private var running = false

    /** Called on every open. Cheap when everything is already on the phone. */
    fun startIfDue(context: Context) {
        if (running) return
        val app = context.applicationContext
        running = true
        Thread {
            try {
                run(app)
            } catch (failure: Exception) {
                Log.w(TAG, "the dhikr download stopped: " + failure.message)
            } finally {
                running = false
            }
        }.start()
    }

    private fun run(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val urls = DhikrClips.sessionUrls(context)
        // Said out loud on every pass: the sessions read fourteen dhikr, and the site has no
        // recording of some of them. A line that divides by the number of recordings it found
        // reads complete even when a third of the session was never there.
        val silent = DhikrClips.sessionWithoutSound(context).size
        val coverage = " (" + silent + " of " + DhikrClips.SESSION.size + " session dhikr have no recording on the site)"
        if (urls.isEmpty()) {
            Log.i(TAG, "no session recordings to fetch" + coverage)
            return
        }
        val missing = urls.filter { DhikrClips.cachedFile(context, it) == null }
        val last = prefs.getLong("lastTry", 0L)
        if (missing.isEmpty()) {
            prefs.edit().putInt("done", urls.size).putInt("total", urls.size).apply()
            Log.i(TAG, "all " + urls.size + " session recordings are already on the phone" + coverage)
            return
        }
        if (System.currentTimeMillis() - last < RETRY_MS && prefs.getInt("done", 0) > 0) {
            Log.i(TAG, "the session recordings wait for a later try (" + missing.size + " missing)" + coverage)
            return
        }
        prefs.edit().putLong("lastTry", System.currentTimeMillis()).apply()
        val manager = context.getSystemService(NotificationManager::class.java)
        var done = urls.size - missing.size
        var failed = 0
        for (url in missing) {
            val file = DhikrClips.fetch(context, url)
            if (file == null) {
                failed++
            } else {
                done++
            }
            // A quiet line in the shade while it works, so a person who sees the phone busy knows
            // what it is doing. Cancelled the moment the pass ends.
            manager?.notify(NOTIFICATION_ID, progress(context, done, urls.size))
        }
        prefs.edit().putInt("done", done).putInt("total", urls.size).putInt("failed", failed).apply()
        manager?.cancel(NOTIFICATION_ID)
        Log.i(TAG, "session recordings: " + done + " of " + urls.size + " on the phone, " + failed + " did not download" + coverage)
    }

    private fun progress(context: Context, done: Int, total: Int): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager?.getNotificationChannel(Channels.DHIKR_DOWNLOAD) == null) {
                manager?.createNotificationChannel(
                    NotificationChannel(Channels.DHIKR_DOWNLOAD, "تنزيل الأذكار", NotificationManager.IMPORTANCE_MIN).apply {
                        description = "تنزيل تسجيلات أذكار الصباح والمساء لتعمل بلا نت"
                        setSound(null, null)
                        enableVibration(false)
                    },
                )
            }
            return Notification.Builder(context, Channels.DHIKR_DOWNLOAD)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("بننزّل أذكار الصباح والمساء")
                .setContentText(done.toString() + " من " + total)
                .setProgress(total, done, false)
                .setOngoing(true)
                .build()
        }
        @Suppress("DEPRECATION")
        return Notification.Builder(context)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("بننزّل أذكار الصباح والمساء")
            .setContentText(done.toString() + " من " + total)
            .setProgress(total, done, false)
            .setOngoing(true)
            .build()
    }
}
