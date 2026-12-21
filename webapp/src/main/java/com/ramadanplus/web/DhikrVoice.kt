package com.ramadanplus.web

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import org.json.JSONObject
import java.util.Calendar

/**
 * The dhikr read aloud: the page's setting, the phone's alarm, the phone's Arabic voice.
 *
 * The page owns what is said and when - it passes the reminder times, the current dhikr and whether
 * the voice is on. This stores that, puts the next ring in the alarm clock, and hands the text to
 * [DhikrVoiceService] when it fires, so the dhikr is read with the app closed and the screen off.
 * Every ring is re-armed on the way out and again at boot: a reminder that only lives while the app
 * runs is not a reminder.
 *
 * The switch is the page's key, `dhikrVoice`: while it is off nothing is stored, armed or spoken.
 */
object DhikrVoice {

    const val CHANNEL_ID = "dhikr_voice"
    private const val TAG = "RamadanPlusDhikr"
    private const val PREFS = "dhikr_voice"
    private const val EXTRA_ALARM = "dhikr_voice"

    fun json(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return JSONObject()
            .put("enabled", prefs.getBoolean("enabled", false))
            .put("slots", prefs.getString("slots", "") ?: "")
            .put("text", prefs.getString("text", "") ?: "")
            .put("title", prefs.getString("title", "") ?: "")
            .toString()
    }

    /**
     * The page's `dhikrVoice` object: `{enabled, slots:["06:30","18:00"], text, title}`. Storing it
     * with the switch off clears the alarm, so turning the voice off really turns it off.
     */
    fun set(context: Context, raw: String): Boolean {
        val parsed = JsonPayload.objectOf(raw) ?: return false
        val enabled = parsed.optBoolean("enabled", false)
        val slots = runCatching {
            val array = parsed.optJSONArray("slots") ?: return@runCatching ""
            (0 until array.length()).mapNotNull { array.optString(it).takeIf { s -> s.isNotBlank() } }
                .joinToString(",")
        }.getOrDefault("")
        val text = parsed.optString("text", "")
        val title = parsed.optString("title", "")
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", enabled)
            .putString("slots", slots)
            .putString("text", text)
            .putString("title", title)
            .apply()
        if (!enabled) {
            cancel(context)
            Log.i(TAG, "dhikr voice is off; nothing will be read")
            return true
        }
        ensureChannel(context)
        val at = nextSlotAt(slots)
        if (at == null) {
            Log.w(TAG, "dhikr voice is on but no readable time was given (" + slots + ")")
            return false
        }
        val placed = place(context, at)
        Log.i(TAG, "dhikr voice on, next read at " + at + " placed=" + placed + " text=" + text.take(24))
        return placed
    }

    /** After a ring or a reboot: the next time from the same list. */
    fun rearm(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("enabled", false)) return false
        val at = nextSlotAt(prefs.getString("slots", "") ?: "") ?: return false
        ensureChannel(context)
        return place(context, at)
    }

    fun enabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled", false)

    fun text(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("text", "") ?: ""

    fun title(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("title", "") ?: ""

    fun cancel(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        alarm?.cancel(pending(context))
    }

    // ------------------------------------------------------------------ the repeating dhikr

    /**
     * The repeating dhikr: `{enabled, text, everyMinutes}`.
     *
     * Same voice, different clock - a fixed interval rather than a time of day, so the person can ask
     * for "every 5 minutes" or "every 2 hours" and have it read with the app closed. The interval is
     * clamped to at least 5 minutes, which is the shortest the platform honours for a repeating exact
     * alarm without waking the phone continuously.
     */
    fun setRepeating(context: Context, raw: String): Boolean {
        val parsed = JsonPayload.objectOf(raw) ?: return false
        val enabled = parsed.optBoolean("enabled", false)
        val text = parsed.optString("text", "")
        val minutes = parsed.optInt("everyMinutes", 0).coerceAtLeast(5)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("repeat_enabled", enabled)
            .putString("repeat_text", text)
            .putInt("repeat_minutes", minutes)
            .apply()
        if (!enabled) {
            cancelRepeat(context)
            Log.i(TAG, "the repeating dhikr is off")
            return true
        }
        ensureChannel(context)
        val placed = armRepeat(context, minutes * 60_000L)
        Log.i(TAG, "repeating dhikr every " + minutes + " min placed=" + placed + " text=" + text.take(24))
        return placed
    }

    fun repeatingJson(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return JSONObject()
            .put("enabled", prefs.getBoolean("repeat_enabled", false))
            .put("text", prefs.getString("repeat_text", "") ?: "")
            .put("everyMinutes", prefs.getInt("repeat_minutes", 0))
            .toString()
    }

    fun stopRepeating(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("repeat_enabled", false).apply()
        cancelRepeat(context)
        stop(context)
        Log.i(TAG, "the repeating dhikr was stopped")
    }

    /** Called by the receiver after a ring, and at boot: the same interval again. */
    fun rearmRepeat(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("repeat_enabled", false)) return false
        val minutes = prefs.getInt("repeat_minutes", 0).coerceAtLeast(5)
        ensureChannel(context)
        return armRepeat(context, minutes * 60_000L)
    }

    fun repeatText(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("repeat_text", "") ?: ""

    fun repeatEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("repeat_enabled", false)

    private fun armRepeat(context: Context, delayMs: Long): Boolean {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return false
        val at = System.currentTimeMillis() + delayMs
        // Written down because the page's reminders list asks when the next one is, and an alarm in
        // the system's clock cannot be read back: without this the list could only guess.
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("repeat_next_at", at).apply()
        return try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, repeatPending(context))
            } else {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, repeatPending(context))
            }
            true
        } catch (refused: SecurityException) {
            Log.w(TAG, "the system refused the repeating dhikr alarm", refused)
            false
        }
    }

    private fun cancelRepeat(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("repeat_next_at", 0L).apply()
        context.getSystemService(AlarmManager::class.java)?.cancel(repeatPending(context))
    }

    private fun repeatPending(context: Context): PendingIntent {
        val intent = Intent(context, DhikrVoiceReceiver::class.java).putExtra("repeat", true)
        return PendingIntent.getBroadcast(
            context,
            4310,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** One repeat a few seconds out, so the emulator can prove the interval path. */
    fun scheduleRepeatIn(context: Context, seconds: Int, text: String): Boolean {
        ensureChannel(context)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("repeat_enabled", true)
            .putString("repeat_text", text)
            .putInt("repeat_minutes", 5)
            .apply()
        val placed = armRepeat(context, seconds * 1000L)
        Log.i(TAG, "test repeating dhikr in " + seconds + "s placed=" + placed)
        return placed
    }

    /** One ring a few seconds out, so the emulator can prove the path with the screen off. */
    fun scheduleIn(context: Context, seconds: Int, text: String): Boolean {
        ensureChannel(context)
        val at = System.currentTimeMillis() + seconds * 1000L
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", true)
            .putString("text", text)
            .apply()
        val placed = place(context, at)
        Log.i(TAG, "test dhikr read in " + seconds + "s placed=" + placed)
        return placed
    }

    /** Called when the person opens the app: reading stops the moment they arrive. */
    fun stop(context: Context) {
        val intent = Intent(context, DhikrVoiceService::class.java).setAction(DhikrVoiceService.ACTION_STOP)
        runCatching { context.startService(intent) }
            .onFailure { Log.w(TAG, "could not reach the voice service to stop it", it) }
    }

    private fun place(context: Context, at: Long): Boolean {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return false
        return try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context))
            } else {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context))
                Log.w(TAG, "no exact-alarm permission; the dhikr read may be late")
            }
            true
        } catch (refused: SecurityException) {
            Log.w(TAG, "the system refused the dhikr alarm", refused)
            false
        }
    }

    private fun pending(context: Context): PendingIntent {
        val intent = Intent(context, DhikrVoiceReceiver::class.java).putExtra(EXTRA_ALARM, true)
        return PendingIntent.getBroadcast(
            context,
            4300,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** The nearest `hh:mm` in the list, today or tomorrow. */
    fun nextSlotAt(slots: String): Long? {
        val times = slots.split(",").mapNotNull { nextAt(it) }
        return times.minOrNull()
    }

    /** The times of day the person chose, as stored ("06:00,18:00"). */
    fun slots(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("slots", "") ?: ""

    /** When the repeating dhikr was last armed for, so the page can list it. 0 when it is off. */
    fun repeatNextAt(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("repeat_next_at", 0L)

    fun nextAt(hhmm: String): Long? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        val now = Calendar.getInstance()
        val at = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        return at.timeInMillis
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        // One definition of every channel, in Channels: it was created silent here, so the morning
        // and evening reminders arrived and said nothing at all.
        Channels.repairAll(context)
    }
}
