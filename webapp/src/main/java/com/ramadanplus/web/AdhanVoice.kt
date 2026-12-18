package com.ramadanplus.web

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Which adhan recording rings.
 *
 * The site already publishes its recordings under `sounds/`, and the page names them. This keeps the
 * one it asks for on the phone, in a file the notification service can read, and gives that file its
 * own notification channel - a channel's sound is fixed when it is created, so a different voice is a
 * different channel, not an edited one.
 *
 * Nothing is downloaded until the page asks for it, and a failed download leaves the default adhan
 * exactly as it was: the choice can never silence the adhan.
 */
object AdhanVoice {

    private const val TAG = "RamadanPlusAdhan"
    private const val PREFS = "adhan_voice"
    const val AUTHORITY = "com.ramadanplus.web.sounds"
    private const val BASE = "https://ramadan-plus.hmoo-al-king.workers.dev/sounds/"

    fun name(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("name", null)

    fun json(context: Context): String {
        val name = name(context) ?: return "null"
        return JSONObject().put("name", name).toString()
    }

    /** The channel the adhan rings on: the default recording's, or the chosen voice's own. */
    fun channelId(context: Context): String {
        val name = name(context) ?: return AdhanScheduler.CHANNEL_ID
        val file = fileFor(context, name)
        if (!file.exists()) return AdhanScheduler.CHANNEL_ID
        return "adhan_v_" + name.replace(Regex("[^A-Za-z0-9]"), "_")
    }

    /**
     * Keeps the named recording and makes it the one that rings. A name that is not a plain file
     * name, a download that fails, or a file that arrives empty all answer false and change nothing.
     */
    fun set(context: Context, requested: String): Boolean {
        val name = requested.trim()
        if (!name.matches(Regex("[A-Za-z0-9._-]{1,80}"))) {
            Log.w(TAG, "adhan voice refused: " + name)
            return false
        }
        val file = fileFor(context, name)
        if (!file.exists() || file.length() == 0L) {
            if (!download(name, file)) return false
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("name", name).apply()
        ensureChannel(context)
        Log.i(TAG, "adhan voice is now " + name + " (" + file.length() + " bytes)")
        return true
    }

    fun fileFor(context: Context, name: String): File = File(File(context.filesDir, "adhan"), name)

    private fun download(name: String, destination: File): Boolean {
        return try {
            val connection = (URL(BASE + name).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            try {
                if (connection.responseCode !in 200..299) {
                    Log.w(TAG, "adhan voice " + name + " answered " + connection.responseCode)
                    return false
                }
                val bytes = connection.inputStream.use { it.readBytes() }
                if (bytes.isEmpty()) return false
                destination.parentFile?.mkdirs()
                destination.writeBytes(bytes)
                true
            } finally {
                connection.disconnect()
            }
        } catch (failure: Exception) {
            Log.w(TAG, "adhan voice " + name + " did not download: " + failure.message)
            false
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val name = name(context) ?: return
        val file = fileFor(context, name)
        if (!file.exists()) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val id = "adhan_v_" + name.replace(Regex("[^A-Za-z0-9]"), "_")
        if (manager.getNotificationChannel(id) != null) return
        // The file lives inside the app; the notification service reads it through the app's own
        // provider, because a channel cannot carry a file:// path.
        val sound = Uri.parse("content://" + AUTHORITY + "/adhan/" + name)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        manager.createNotificationChannel(
            NotificationChannel(id, "الأذان — " + name, NotificationManager.IMPORTANCE_HIGH).apply {
                description = "صوت الأذان المختار"
                setSound(sound, attributes)
                enableVibration(true)
            },
        )
        Log.i(TAG, "channel " + id + " carries " + sound)
    }
}
