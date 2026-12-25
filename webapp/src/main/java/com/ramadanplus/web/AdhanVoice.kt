package com.ramadanplus.web

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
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

    /* ------------------------------------------------------------------------------------------
     * The recording each prayer rings with.
     *
     * The page keeps one choice per prayer: "" for the voice above, "off" for silent, "file" for a
     * recording from the person's own phone, or a name from the site's list. Until this existed the
     * phone rang the one voice above for all five prayers, so "a different adhan for Fajr" was a
     * setting that changed a screen and nothing else.
     *
     * The map is read from the page on every schedule push, so a change arrives without a restart.
     * ------------------------------------------------------------------------------------------ */

    private const val PER_PRAYER = "adhan_per_prayer"
    private val SAFE_NAME = Regex("[A-Za-z0-9._-]{1,80}")

    /** What one prayer should do when its time comes. */
    enum class Choice { GLOBAL, NAMED, OWN, SILENT, MISSING }

    fun perPrayerJson(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PER_PRAYER, "{}") ?: "{}"

    fun perPrayerValue(context: Context, prayer: String): String = try {
        JSONObject(perPrayerJson(context)).optString(prayer, "")
    } catch (broken: Exception) {
        ""
    }

    /**
     * Takes the page's map as it is, keeps only values this app can honour, and makes sure a named
     * recording is on the phone before the prayer comes rather than at the moment it rings.
     */
    fun setPerPrayer(context: Context, json: String?) {
        val incoming = runCatching { JSONObject(json ?: "{}") }.getOrNull() ?: return
        val kept = JSONObject()
        for (prayer in AdhanScheduler.PRAYERS) {
            val value = incoming.optString(prayer, "").trim()
            val clean = when {
                value.isEmpty() -> ""
                value == "off" -> "off"
                value == "file" -> "file"
                value.matches(SAFE_NAME) -> value
                else -> ""
            }
            if (clean.isNotEmpty()) kept.put(prayer, clean)
        }
        // A push can arrive before the page has loaded its own state, and then the map is empty
        // because the page has nothing to say yet - not because the person cleared every choice. The
        // run of 00:16 showed what treating it as a real answer costs: the recording the person picked
        // was deleted at the next cold start and its prayer rang silent.
        if (kept.length() == 0) {
            Log.i(TAG, "per prayer sounds: the page sent an empty map, so nothing is changed")
            return
        }
        val before = perPrayerJson(context)
        if (before == kept.toString()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(PER_PRAYER, kept.toString()).apply()
        Log.i(TAG, "per prayer sounds: " + kept)
        // A named recording has to be a file before its prayer arrives: copy or download it now,
        // on a thread of its own, and a name that cannot be fetched simply leaves that prayer with
        // nothing to play, which is the same answer the page gives for a lost file.
        Thread {
            for (prayer in AdhanScheduler.PRAYERS) {
                val value = kept.optString(prayer, "")
                if (value == "file") continue
                // Not "file" any more: the copy of the person's own recording is dead weight and,
                // worse, would ring if the choice came back to "file" with nothing chosen.
                ownFileFor(context, prayer)?.let { stale ->
                    if (stale.delete()) Log.i(TAG, "own recording for " + prayer + " removed with the choice")
                }
                if (value.isEmpty() || value == "off") continue
                val file = fileFor(context, value)
                if (file.exists() && file.length() > 0L) continue
                if (!copyBundled(context, value, file) && !download(value, file)) {
                    Log.w(TAG, "per prayer sound " + value + " for " + prayer + " is not on the phone")
                }
            }
        }.start()
    }

    /** The file a prayer plays when the choice is a recording from the person's own phone. */
    fun ownFileFor(context: Context, prayer: String): File? {
        val folder = File(context.filesDir, "adhan")
        val files = folder.listFiles() ?: return null
        return files.firstOrNull { it.isFile && it.name.startsWith("user_" + prayer + ".") && it.length() > 0L }
    }

    fun choiceFor(context: Context, prayer: String): Choice = when (val value = perPrayerValue(context, prayer)) {
        "" -> Choice.GLOBAL
        "off" -> Choice.SILENT
        "file" -> if (ownFileFor(context, prayer) != null) Choice.OWN else Choice.MISSING
        else -> if (fileFor(context, value).exists()) Choice.NAMED else Choice.MISSING
    }

    /** What the prayer plays, or null for a prayer that must stay quiet. */
    fun soundFor(context: Context, prayer: String): Uri? = when (choiceFor(context, prayer)) {
        Choice.SILENT, Choice.MISSING -> null
        Choice.OWN -> ownFileFor(context, prayer)?.let { Uri.parse("content://" + AUTHORITY + "/adhan/" + it.name) }
        Choice.NAMED -> {
            val value = perPrayerValue(context, prayer)
            Uri.parse("content://" + AUTHORITY + "/adhan/" + value)
        }
        Choice.GLOBAL -> {
            val name = name(context)
            if (name != null && fileFor(context, name).exists()) {
                Uri.parse("content://" + AUTHORITY + "/adhan/" + name)
            } else {
                Uri.parse("android.resource://" + context.packageName + "/" + R.raw.adhan)
            }
        }
    }

    /** Why a prayer is quiet, in the log, so "no sound" is never a mystery. */
    fun whyQuiet(context: Context, prayer: String): String = when (choiceFor(context, prayer)) {
        Choice.SILENT -> "the person chose no sound for this prayer"
        Choice.MISSING -> "the chosen recording is not on the phone, so this prayer stays silent"
        else -> "nothing to play"
    }

    /** The channel that prayer rings on: its own recording's, the silent one, or the default. */
    fun channelFor(context: Context, prayer: String): String = when (choiceFor(context, prayer)) {
        Choice.SILENT, Choice.MISSING -> {
            Channels.ensureSilent(context)
            Channels.ADHAN_SILENT
        }
        Choice.OWN -> {
            val own = ownFileFor(context, prayer)
            if (own == null) Channels.ADHAN_SILENT else channelForFile(context, own.name, "الأذان — " + prayer)
        }
        Choice.NAMED -> channelForFile(context, perPrayerValue(context, prayer), "الأذان — " + perPrayerValue(context, prayer))
        Choice.GLOBAL -> channelId(context)
    }


    /**
     * The provider is not exported any more, so the process that plays a channel's sound has to be
     * handed the URI explicitly. SystemUI is the one that plays notification and channel sounds on
     * Android 8+; the grant is read-only and covers that one file. A failure here is logged, not
     * swallowed: a silently revoked grant is exactly how an adhan stops ringing.
     */
    fun grantSoundToSystem(context: Context, sound: Uri) {
        if (!"content".equals(sound.scheme, ignoreCase = true)) return
        for (target in arrayOf("com.android.systemui", "com.android.settings")) {
            try {
                context.grantUriPermission(target, sound, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) {
                Log.w(TAG, "could not hand " + sound + " to " + target + ": " + e.message)
            }
        }
    }

    /** A channel whose sound is one file, created once: a channel's sound cannot be edited later. */
    fun channelForFile(context: Context, fileName: String, title: String): String {
        val id = "adhan_v_" + fileName.replace(Regex("[^A-Za-z0-9]"), "_")
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return id
        val manager = context.getSystemService(NotificationManager::class.java) ?: return id
        if (manager.getNotificationChannel(id) != null) return id
        val sound = Uri.parse("content://" + AUTHORITY + "/adhan/" + fileName)
        grantSoundToSystem(context, sound)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        manager.createNotificationChannel(
            NotificationChannel(id, title, NotificationManager.IMPORTANCE_HIGH).apply {
                description = "صوت أذان مختار"
                setSound(sound, attributes)
                enableVibration(true)
            },
        )
        Log.i(TAG, "channel " + id + " carries " + sound)
        return id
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
            // The APK carries the voices the page offers, so a choice made with no network still
            // rings. The download stays as the second way, for a name that is not bundled.
            if (!copyBundled(context, name, file) && !download(name, file)) return false
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("name", name).apply()
        ensureChannel(context)
        Log.i(TAG, "adhan voice is now " + name + " (" + file.length() + " bytes)")
        return true
    }

    fun fileFor(context: Context, name: String): File = File(File(context.filesDir, "adhan"), name)

    /**
     * The recording that shipped inside the APK, copied where the notification channel can read it.
     *
     * A channel's sound has to be a URI the system can open, and [SoundsProvider] serves the app's own
     * `adhan/` folder - so a file in `assets` is not usable until it is copied out. Doing it here, on
     * the pick itself, is what makes "choose a voice with no network" work instead of leaving the
     * person with a voice that only rings once there is internet.
     */
    private fun copyBundled(context: Context, name: String, destination: File): Boolean {
        return try {
            val bytes = context.assets.open("site/sounds/" + name).use { it.readBytes() }
            if (bytes.isEmpty()) return false
            destination.parentFile?.mkdirs()
            destination.writeBytes(bytes)
            Log.i(TAG, "adhan voice " + name + " copied out of the APK (" + bytes.size + " bytes)")
            true
        } catch (notBundled: Exception) {
            Log.i(TAG, "adhan voice " + name + " is not in the APK, trying the network")
            false
        }
    }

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
