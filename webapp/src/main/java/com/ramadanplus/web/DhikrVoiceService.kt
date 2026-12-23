package com.ramadanplus.web

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

/**
 * The dhikr, read aloud with the app closed.
 *
 * A service and not the activity, because the reminder fires when nobody has the app open; a
 * foreground service with a notification that carries «قف», so stopping it never needs the app.
 *
 * The voice is a real recording: the fourteen the app ships (`DhikrClips`), or the per-dua recording
 * the site already points at in `data-duas-audio.json`, fetched once and kept. This path used to use
 * the phone's text-to-speech instead, which Ahmed heard on 24 Dec and called a cheap woman's voice he
 * does not want - so a dhikr with no recording now stays quiet and says so in the log rather than
 * being read in a voice the person has already refused.
 */
class DhikrVoiceService : Service() {

    companion object {
        const val ACTION_SPEAK = "com.ramadanplus.web.DHIKR_SPEAK"
        const val ACTION_STOP = "com.ramadanplus.web.DHIKR_STOP"
        private const val TAG = "RamadanPlusDhikr"
        private const val CHANNEL_ID = Channels.DHIKR_RUNNING
        private const val NOTIFICATION_ID = 4301
        private const val UTTERANCE = "dhikr"
    }

    private var engine: TextToSpeech? = null
    private var player: MediaPlayer? = null
    private var stopped = false
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Log.i(TAG, "dhikr read stopped by the person")
            stopEverything()
            return START_NOT_STICKY
        }
        val text = intent?.getStringExtra("text")?.takeIf { it.isNotBlank() } ?: DhikrVoice.text(this)
        val title = intent?.getStringExtra("title")?.takeIf { it.isNotBlank() } ?: DhikrVoice.title(this)
        startForeground(NOTIFICATION_ID, notification(title.ifBlank { "أذكارك" }, text))
        if (text.isBlank()) {
            Log.w(TAG, "no dhikr text to read")
            stopEverything()
            return START_NOT_STICKY
        }
        play(text)
        return START_NOT_STICKY
    }

    /** A real recording, fetched once if it is one of the site's per-dua files; otherwise silence. */
    private fun play(text: String) {
        val clip = DhikrClips.find(this, text)
        if (clip == null) {
            Log.i(TAG, "no recording for this dhikr; staying quiet instead of reading it in a voice that is not wanted")
            stopEverything()
            return
        }
        val asset = clip.asset
        if (asset != null) {
            playAsset(asset)
            return
        }
        playRemote(clip.remote ?: return stopEverything())
    }

    private fun playAsset(asset: String) {
        try {
            val descriptor = assets.openFd(asset)
            val media = MediaPlayer()
            media.setAudioAttributes(attributes())
            media.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
            descriptor.close()
            finish(media, asset)
            media.prepare()
            media.start()
            player = media
            Log.i(TAG, "playing the recorded dhikr " + asset)
        } catch (failure: Exception) {
            Log.w(TAG, "could not play " + asset + ": " + failure.message + "; staying quiet")
            stopEverything()
        }
    }

    /**
     * The site's per-dua recording: downloaded once, kept in the app's own files, played from there.
     *
     * The download runs off the main thread - a service that blocks its own thread while a phone
     * waits on a network call is an ANR - and the player is started back on the main thread.
     */
    private fun playRemote(url: String) {
        Thread {
            val file = cached(url)
            if (file == null) {
                Log.w(TAG, "the per-dua recording did not download: " + url + "; staying quiet")
                stopEverything()
                return@Thread
            }
            main.post {
                if (stopped) return@post
                try {
                    val media = MediaPlayer()
                    media.setAudioAttributes(attributes())
                    media.setDataSource(file.absolutePath)
                    finish(media, file.name)
                    media.prepare()
                    media.start()
                    player = media
                    Log.i(TAG, "playing the downloaded dhikr " + file.name)
                } catch (failure: Exception) {
                    Log.w(TAG, "could not play " + file.name + ": " + failure.message + "; staying quiet")
                    stopEverything()
                }
            }
        }.start()
    }

    private fun attributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private fun finish(media: MediaPlayer, label: String) {
        media.setOnCompletionListener {
            Log.i(TAG, "the recorded dhikr finished: " + label)
            stopEverything()
        }
        media.setOnErrorListener { _, what, extra ->
            Log.w(TAG, "the recording failed (" + what + "/" + extra + "): " + label)
            stopEverything()
            true
        }
    }

    /** The recording, downloaded once and kept under the app's own files. Null when it cannot be had. */
    private fun cached(url: String): java.io.File? {
        val name = Integer.toHexString(url.hashCode()) + ".mp3"
        val target = java.io.File(java.io.File(filesDir, "dhikr-audio"), name)
        if (target.length() > 0L) return target
        return try {
            val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            try {
                if (connection.responseCode !in 200..299) {
                    Log.w(TAG, "the recording answered " + connection.responseCode + ": " + url)
                    return null
                }
                val bytes = connection.inputStream.use { it.readBytes() }
                if (bytes.isEmpty()) return null
                target.parentFile?.mkdirs()
                val partial = java.io.File(target.parentFile, name + ".part")
                partial.writeBytes(bytes)
                if (!partial.renameTo(target)) {
                    partial.delete()
                    return null
                }
                target
            } finally {
                connection.disconnect()
            }
        } catch (failure: Exception) {
            Log.w(TAG, "the recording did not download: " + failure.message)
            null
        }
    }

    private fun speak(text: String) {
        engine = TextToSpeech(this) { status ->
            if (status != TextToSpeech.SUCCESS) {
                Log.w(TAG, "no text-to-speech engine on this phone (" + status + ")")
                stopEverything()
                return@TextToSpeech
            }
            val ready = engine ?: return@TextToSpeech
            val arabic = pickArabic(ready)
            if (arabic == null) {
                Log.w(TAG, "the phone has no Arabic voice; nothing was read")
                stopEverything()
                return@TextToSpeech
            }
            ready.language = arabic
            Log.i(TAG, "reading the dhikr with " + arabic.toLanguageTag() + ", " + text.length + " characters")
            ready.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) {
                    Log.i(TAG, "the dhikr was read to the end")
                    stopEverything()
                }

                @Deprecated("The platform still calls this one on older phones")
                override fun onError(utteranceId: String?) {
                    Log.w(TAG, "the voice failed mid-dhikr")
                    stopEverything()
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    Log.w(TAG, "the voice failed mid-dhikr (" + errorCode + ")")
                    stopEverything()
                }
            })
            val queued = ready.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE)
            if (queued != TextToSpeech.SUCCESS) {
                Log.w(TAG, "the engine refused to speak (" + queued + ")")
                stopEverything()
            }
        }
    }

    /** Arabic by preference, and null when this phone has none - the caller reports it. */
    private fun pickArabic(ready: TextToSpeech): Locale? {
        for (tag in listOf("ar-EG", "ar-SA", "ar")) {
            val locale = Locale.forLanguageTag(tag)
            val result = runCatching { ready.isLanguageAvailable(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (result == TextToSpeech.LANG_AVAILABLE ||
                result == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
                result == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
            ) {
                return locale
            }
        }
        return null
    }

    private fun notification(title: String, text: String): Notification {
        val stop = PendingIntent.getService(
            this,
            4302,
            Intent(this, DhikrVoiceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val open = PendingIntent.getActivity(
            this,
            4303,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(title)
            .setContentText(text.take(80))
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "قف", stop).build())
            .setOngoing(true)
            .build()
    }

    private fun stopEverything() {
        // The download path finishes on a background thread; the notification and stopSelf belong to
        // the main thread, so a stop from anywhere lands there first.
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            main.post { stopEverything() }
            return
        }
        if (stopped) return
        stopped = true
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        engine = null
        runCatching { stopForeground(true) }
        stopSelf()
    }

    override fun onDestroy() {
        stopped = true
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        engine = null
        super.onDestroy()
    }
}
