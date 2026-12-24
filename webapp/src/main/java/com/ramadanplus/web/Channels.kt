package com.ramadanplus.web

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log

/**
 * Every channel the app rings on, and the pass that puts an old one right.
 *
 * A channel's sound and importance are fixed the moment it is created. An app that later learns to
 * put a sound on it cannot change it, and the phone then rings silently forever while every log line
 * still says the notification was posted. This app has been installed over itself dozens of times,
 * so a channel created by an older build is the first thing to suspect when somebody says the adhan
 * arrives with no sound. Deleting a channel and creating it again with the same id restores the
 * settings asked for here.
 *
 * The dhikr reminder is the one that was wrong by design: it was created silent, so the morning and
 * evening reminders never made a sound. It has a tone now.
 */
object Channels {
    private const val TAG = "RamadanPlusChannels"

    const val ADHAN = AdhanScheduler.CHANNEL_ID

    /** A prayer the person asked to be silent: the notification arrives, the phone says nothing. */
    const val ADHAN_SILENT = "adhan_silent"
    const val IQAMA = Reminders.IQAMA_CHANNEL
    const val SOON = Reminders.SOON_CHANNEL
    const val WIRD = WirdReminder.CHANNEL_ID
    const val DHIKR_VOICE = DhikrVoice.CHANNEL_ID

    /** The service's own notification while the dhikr is being read. Silent: the service plays the
     *  recording itself, so a tone here would ring over it. */
    const val DHIKR_RUNNING = "dhikr_running"

    /** The quiet progress line while the morning and evening recordings download. */
    const val DHIKR_DOWNLOAD = "dhikr_download"

    private fun sonification(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private fun phoneTone(): Uri? = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    private fun raw(context: Context, name: String): Uri? {
        val id = context.resources.getIdentifier(name, "raw", context.packageName)
        if (id == 0) return null
        return Uri.parse("android.resource://" + context.packageName + "/" + id)
    }

    private data class Want(
        val id: String,
        val title: String,
        val importance: Int,
        val sound: Uri?,
        val description: String,
        val vibrate: Boolean = true,
    )

    private fun wanted(context: Context): List<Want> = listOf(
        Want(ADHAN, "الأذان", NotificationManager.IMPORTANCE_HIGH, raw(context, "adhan"),
            "صوت الأذان عند دخول وقت الصلاة"),
        // «من غير صوت» for one prayer, or a recording that is no longer on the phone: the prayer
        // still shows, and the phone stays quiet. Its own channel, because a channel's sound is fixed
        // when it is created and the default one carries the adhan.
        Want(ADHAN_SILENT, "الأذان — صامت", NotificationManager.IMPORTANCE_DEFAULT, null,
            "صلاة اختار لها المستخدم «من غير صوت»", vibrate = false),
        Want(IQAMA, "الإقامة", NotificationManager.IMPORTANCE_HIGH, raw(context, "iqama"),
            "«قد قامت الصلاة» في وقت الإقامة"),
        Want(SOON, "تنبيه قبل الأذان", NotificationManager.IMPORTANCE_DEFAULT, phoneTone(),
            "إشعار قبل الأذان بدقايق"),
        Want(WIRD, "منبه الورد", NotificationManager.IMPORTANCE_DEFAULT, phoneTone(),
            "تنبيه يومي بورد القرآن"),
        // Was IMPORTANCE_LOW with no sound: the reminder arrived and said nothing.
        Want(DHIKR_VOICE, "أذكار بالصوت", NotificationManager.IMPORTANCE_DEFAULT, phoneTone(),
            "قراءة الأذكار بصوت الجهاز في وقتها"),
        // The reading in progress: a quiet, soundless notification, because the sound is the recording
        // the service is playing. Without it the phone rang a tone over the voice.
        Want(DHIKR_RUNNING, "جاري قراءة الذكر", NotificationManager.IMPORTANCE_LOW, null,
            "إشعار وقت قراءة الذكر، وفيه زر الإيقاف", vibrate = false),
    )

    /** The silent channel, made if this build has not made it yet: a notification posted on a
     *  channel that does not exist is dropped, which would lose the prayer as well as the sound. */
    fun ensureSilent(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(ADHAN_SILENT) != null) return
        manager.createNotificationChannel(
            NotificationChannel(ADHAN_SILENT, "الأذان — صامت", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "صلاة اختار لها المستخدم «من غير صوت»"
                setSound(null, null)
                enableVibration(false)
            },
        )
        Log.i(TAG, "channel " + ADHAN_SILENT + " ready: no sound")
    }

    /** Called on every open: cheap when everything is already right, and it fixes what is not. */
    fun repairAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val attrs = sonification()
        for (want in wanted(context)) {
            val existing = manager.getNotificationChannel(want.id)
            if (existing != null) {
                val tooQuiet = existing.importance < want.importance
                val missingSound = want.sound != null && existing.sound == null
                if (!tooQuiet && !missingSound) continue
                Log.i(TAG, "channel " + want.id + " is wrong (importance=" + existing.importance +
                    " sound=" + existing.sound + "), recreating it")
                manager.deleteNotificationChannel(want.id)
            }
            val channel = NotificationChannel(want.id, want.title, want.importance).apply {
                description = want.description
                if (want.sound != null) setSound(want.sound, attrs) else setSound(null, null)
                enableVibration(want.vibrate)
            }
            manager.createNotificationChannel(channel)
            Log.i(TAG, "channel " + want.id + " ready importance=" + want.importance + " sound=" + want.sound)
        }
    }

    /**
     * What the phone is doing to sound right now. A ring that arrives silent on a phone in Do Not
     * Disturb is the phone's answer, not a defect, and saying so is the difference between a bug
     * report and an explanation.
     */
    fun report(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return "no channels before Android 8"
        val manager = context.getSystemService(NotificationManager::class.java) ?: return "no notification manager"
        val parts = ArrayList<String>()
        parts.add("zen=" + manager.currentInterruptionFilter)
        for (want in wanted(context)) {
            val c = manager.getNotificationChannel(want.id)
            parts.add(
                want.id + "[importance=" + (c?.importance ?: -1) +
                    " sound=" + (c?.sound ?: "none") +
                    " vibration=" + (c?.shouldVibrate() ?: false) + "]",
            )
        }
        return parts.joinToString(" ")
    }
}
