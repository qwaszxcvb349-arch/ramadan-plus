package com.ramadanplus.web

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import org.json.JSONObject

/**
 * The two reminders that sit around the adhan: the iqama, and a warning a few minutes before.
 *
 * The adhan itself is [AdhanEngine]'s: it computes the times and arms the rings. This is the same
 * clock, read twice more for each prayer - once a little earlier for the warning, once after the
 * adhan for the iqama - and both are armed from inside [AdhanEngine.rearm], so a ring, a reboot or a
 * new place puts all three back together.
 *
 * Every sound here has a notification with «إيقاف» on it. That is a rule of the product, not a
 * courtesy: a sound the person cannot stop from the notification is a sound that owns the phone.
 *
 * The iqama recording is the app's own file. Until it is there the notification says what it is and
 * the log says the recording is missing, because a phone tone standing in for «قد قامت الصلاة» would
 * look finished while sounding like nothing in particular.
 */
object Reminders {

    private const val TAG = "RamadanPlusReminders"
    private const val PREFS = "reminders"
    const val IQAMA_CHANNEL = "iqama"
    const val SOON_CHANNEL = "adhan_soon"
    const val EXTRA_PRAYER = "prayer"
    const val EXTRA_NOTIFICATION = "notificationId"
    const val ACTION_STOP = "com.ramadanplus.web.STOP_RINGING"

    val PRAYERS = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

    /** The gaps the product ships with; every one of them is changed from the app's own settings. */
    private val DEFAULT_IQAMA = mapOf(
        "Fajr" to 20,
        "Dhuhr" to 15,
        "Asr" to 15,
        "Maghrib" to 5,
        "Isha" to 15,
    )

    /** The warning before the adhan: off until the person turns it on, ten minutes when they do. */
    private const val DEFAULT_SOON_MINUTES = 10

    data class Settings(
        val iqama: Map<String, Int>,
        val soonOn: Boolean,
        val soon: Map<String, Int>,
    )

    fun defaults(): Settings = Settings(
        iqama = DEFAULT_IQAMA,
        soonOn = false,
        soon = PRAYERS.associateWith { DEFAULT_SOON_MINUTES },
    )

    fun settings(context: Context): Settings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val base = defaults()
        val iqama = PRAYERS.associateWith { name ->
            prefs.getInt("iqama_" + name, base.iqama.getValue(name)).coerceIn(0, 90)
        }
        val soon = PRAYERS.associateWith { name ->
            prefs.getInt("soon_" + name, DEFAULT_SOON_MINUTES).coerceIn(1, 60)
        }
        return Settings(iqama = iqama, soonOn = prefs.getBoolean("soon_on", base.soonOn), soon = soon)
    }

    fun json(context: Context): String {
        val settings = settings(context)
        val out = JSONObject()
        val iqama = JSONObject()
        val soon = JSONObject()
        for (name in PRAYERS) {
            iqama.put(name, settings.iqama[name] ?: 0)
            soon.put(name, settings.soon[name] ?: DEFAULT_SOON_MINUTES)
        }
        out.put("iqama", iqama)
        out.put("soonOn", settings.soonOn)
        out.put("soon", soon)
        return out.toString()
    }

    /**
     * What the page sends: `{iqama:{Fajr:20,...}, soonOn:true, soon:{Fajr:10,...}}`.
     *
     * Anything missing keeps its current value and anything out of range is clamped, so a half-built
     * settings screen can never leave a prayer with no gap or a warning an hour and a half out.
     */
    fun set(context: Context, payload: String): Boolean {
        val parsed = JsonPayload.objectOf(payload)
        if (parsed == null) {
            Log.w(TAG, "the page sent reminders that are not JSON")
            return false
        }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        parsed.optJSONObject("iqama")?.let { object_ ->
            for (name in PRAYERS) {
                if (!object_.has(name)) continue
                prefs.putInt("iqama_" + name, object_.optInt(name, DEFAULT_IQAMA.getValue(name)).coerceIn(0, 90))
            }
        }
        parsed.optJSONObject("soon")?.let { object_ ->
            for (name in PRAYERS) {
                if (!object_.has(name)) continue
                prefs.putInt("soon_" + name, object_.optInt(name, DEFAULT_SOON_MINUTES).coerceIn(1, 60))
            }
        }
        if (parsed.has("soonOn")) prefs.putBoolean("soon_on", parsed.optBoolean("soonOn", false))
        prefs.apply()
        val settings = settings(context)
        Log.i(
            TAG,
            "reminders saved: iqama=" + PRAYERS.joinToString(",") { it + ":" + settings.iqama[it] } +
                " soonOn=" + settings.soonOn +
                " soon=" + PRAYERS.joinToString(",") { it + ":" + settings.soon[it] },
        )
        AdhanEngine.rearm(context)
        return true
    }

    // ---------------------------------------------------------------- the two channels

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (manager.getNotificationChannel(IQAMA_CHANNEL) == null) {
            val recording = iqamaRecording(context)
            val channel = NotificationChannel(IQAMA_CHANNEL, "الإقامة", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "«قد قامت الصلاة» في وقت الإقامة"
                enableVibration(true)
            }
            if (recording != null) {
                AdhanVoice.grantSoundToSystem(context, recording)
                channel.setSound(recording, attributes)
            } else {
                // Nothing to play yet: a channel with no sound is silent rather than wrong.
                channel.setSound(null, null)
            }
            manager.createNotificationChannel(channel)
            Log.i(TAG, "channel " + IQAMA_CHANNEL + " carries " + (recording ?: "no recording yet"))
        }
        if (manager.getNotificationChannel(SOON_CHANNEL) == null) {
            // The phone's own notification tone: a warning is not a call to prayer.
            val tone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            manager.createNotificationChannel(
                NotificationChannel(SOON_CHANNEL, "تنبيه قبل الأذان", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "إشعار قبل الأذان بدقايق"
                    setSound(tone, attributes)
                    enableVibration(true)
                },
            )
        }
    }

    /** The iqama recording if the app was built with one, and null when it was not. */
    private fun iqamaRecording(context: Context): Uri? {
        val id = context.resources.getIdentifier("iqama", "raw", context.packageName)
        if (id == 0) return null
        return Uri.parse("android.resource://" + context.packageName + "/" + id)
    }

    // ---------------------------------------------------------------- the alarms

    /**
     * Arms the warning and the iqama that belong to one prayer, from the adhan's own instant.
     *
     * Called from inside [AdhanEngine.rearm] for every prayer it arms, so the three rings for a day
     * are always placed by the same pass over the same times.
     */
    fun arm(context: Context, alarm: AlarmManager, prayer: String, adhanAt: Long, slot: Int) {
        val settings = settings(context)
        val now = System.currentTimeMillis()
        val iqamaAt = adhanAt + (settings.iqama[prayer] ?: 0) * 60_000L
        if (iqamaAt > now) {
            place(context, alarm, iqamaAt, prayer, slot, IQAMA)
        }
        if (settings.soonOn) {
            val soonAt = adhanAt - (settings.soon[prayer] ?: DEFAULT_SOON_MINUTES) * 60_000L
            if (soonAt > now) {
                place(context, alarm, soonAt, prayer, slot, SOON)
            }
        }
    }

    private const val IQAMA = 1
    private const val SOON = 2

    private fun place(context: Context, alarm: AlarmManager, at: Long, prayer: String, slot: Int, kind: Int) {
        ensureChannels(context)
        val pending = pendingIntent(context, prayer, slot, kind)
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                Log.w(TAG, "no exact-alarm permission; " + label(kind) + " for " + prayer + " may be delayed")
            }
        } catch (refused: SecurityException) {
            Log.w(TAG, "the system refused the " + label(kind) + " alarm for " + prayer, refused)
        }
    }

    private fun label(kind: Int) = if (kind == IQAMA) "iqama" else "warning"

    fun cancelFor(context: Context, prayer: String, slot: Int) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        alarm.cancel(pendingIntent(context, prayer, slot, IQAMA))
        alarm.cancel(pendingIntent(context, prayer, slot, SOON))
    }

    private fun pendingIntent(context: Context, prayer: String, slot: Int, kind: Int): PendingIntent {
        val target = if (kind == IQAMA) IqamaReceiver::class.java else AdhanSoonReceiver::class.java
        val intent = Intent(context, target).putExtra(EXTRA_PRAYER, prayer)
        val code = if (kind == IQAMA) 5000 + slot else 6000 + slot
        return PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    // ---------------------------------------------------------------- the rings

    fun postIqama(context: Context, prayer: String) {
        ensureChannels(context)
        if (!allowed(context)) {
            Log.w(TAG, "iqama for " + prayer + " had no notification permission")
            return
        }
        val id = 5100 + PRAYERS.indexOf(prayer).coerceAtLeast(0)
        val recording = iqamaRecording(context)
        val body = if (recording == null) "رمضان بلس — وقت الإقامة" else "رمضان بلس — الإقامة"
        val notification = builder(context, IQAMA_CHANNEL, id)
            .setContentTitle("قد قامت الصلاة — " + AdhanEngine.arabicName(prayer))
            .setContentText(body)
            .build()
        notify(context, id, notification)
        Log.i(TAG, "iqama for " + prayer + " posted; recording=" + (recording != null))
    }

    fun postSoon(context: Context, prayer: String) {
        ensureChannels(context)
        if (!allowed(context)) {
            Log.w(TAG, "the warning for " + prayer + " had no notification permission")
            return
        }
        val settings = settings(context)
        val minutes = settings.soon[prayer] ?: DEFAULT_SOON_MINUTES
        val id = 6100 + PRAYERS.indexOf(prayer).coerceAtLeast(0)
        val notification = builder(context, SOON_CHANNEL, id)
            .setContentTitle("اقتربت صلاة " + AdhanEngine.arabicName(prayer))
            .setContentText("فاضل " + minutes + " دقايق على الأذان")
            .build()
        notify(context, id, notification)
        Log.i(TAG, "warning for " + prayer + " posted " + minutes + " minutes before")
    }

    /**
     * «إيقاف» on any of the app's notifications.
     *
     * The adhan and the wird reminder use it too: every sound the app makes has a way to stop it from
     * the notification itself, which is a rule of the product. Taking the notification away is what
     * stops a channel's sound, so the button's whole job is to cancel it.
     */
    fun stopAction(context: Context, notificationId: Int): Notification.Action {
        val stop = Intent(context, StopRingingReceiver::class.java).apply {
            action = ACTION_STOP
            putExtra(EXTRA_NOTIFICATION, notificationId)
        }
        val stopPending = PendingIntent.getBroadcast(
            context,
            8000 + notificationId,
            stop,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(null, "إيقاف", stopPending).build()
    }

    private fun builder(context: Context, channel: String, id: Int): Notification.Builder {
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val content = PendingIntent.getActivity(
            context,
            7000 + id,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPending = PendingIntent.getBroadcast(
            context,
            8000 + id,
            Intent(context, StopRingingReceiver::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_NOTIFICATION, id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, channel)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context).setPriority(Notification.PRIORITY_HIGH)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setAutoCancel(true)
            .setContentIntent(content)
            .addAction(
                Notification.Action.Builder(
                    null,
                    "إيقاف",
                    stopPending,
                ).build(),
            )
    }

    private fun notify(context: Context, id: Int, notification: Notification) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(id, notification)
    }

    private fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    // ---------------------------------------------------------------- test hooks

    /** One iqama a few seconds out, so the emulator can prove it with the screen off. */
    fun scheduleIqamaIn(context: Context, seconds: Int, prayer: String): Boolean {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return false
        ensureChannels(context)
        place(context, alarm, System.currentTimeMillis() + seconds * 1000L, prayer, 90 + PRAYERS.indexOf(prayer).coerceAtLeast(0), IQAMA)
        Log.i(TAG, "test iqama in " + seconds + "s for " + prayer)
        return true
    }

    /** One warning a few seconds out, on the same path the real one takes. */
    fun scheduleSoonIn(context: Context, seconds: Int, prayer: String): Boolean {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return false
        ensureChannels(context)
        place(context, alarm, System.currentTimeMillis() + seconds * 1000L, prayer, 90 + PRAYERS.indexOf(prayer).coerceAtLeast(0), SOON)
        Log.i(TAG, "test warning in " + seconds + "s for " + prayer)
        return true
    }
}

/** The iqama ringing: «قد قامت الصلاة», with «إيقاف» on it. */
class IqamaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra(Reminders.EXTRA_PRAYER) ?: "Fajr"
        Reminders.postIqama(context, prayer)
        // The window is re-armed on the way out, exactly as the adhan does it.
        AdhanEngine.rearm(context)
    }
}

/** The warning before the adhan, with «إيقاف» on it. */
class AdhanSoonReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra(Reminders.EXTRA_PRAYER) ?: "Fajr"
        Reminders.postSoon(context, prayer)
        AdhanEngine.rearm(context)
    }
}

/**
 * «إيقاف» on one of those notifications.
 *
 * Taking the notification away is what stops the sound: the system plays a channel's sound for as
 * long as the notification is there, so cancelling it is the stop.
 */
class StopRingingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(Reminders.EXTRA_NOTIFICATION, 0)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (id != 0) manager.cancel(id)
        Log.i("RamadanPlusReminders", "the person stopped the sound on notification " + id)
    }
}
