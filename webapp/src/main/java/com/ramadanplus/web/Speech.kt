package com.ramadanplus.web

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * The voice half of the assistant: the microphone and the speaker.
 *
 * Both are Android's own engines, so the reply is read in the phone's Arabic voice and the question
 * is recognised by whatever the phone already ships. Neither is guaranteed to exist - a phone with no
 * speech service has neither - so every method answers "no" instead of failing, and the page keeps
 * working with its keyboard.
 */
object Speech {

    private const val TAG = "RamadanPlusSpeech"
    private val sequence = AtomicInteger(0)

    private var engine: TextToSpeech? = null
    private var engineReady = false
    private var pendingText: String? = null
    private var pendingId = -1

    /** Either half is enough for the page to offer the voice; neither is a promise it will work. */
    fun available(activity: Activity): Boolean =
        SpeechRecognizer.isRecognitionAvailable(activity) || engine != null || engineReady

    /**
     * Says the text and calls [onDone] on the main thread with the id when the voice finishes.
     * Answers the id immediately; -1 means this phone has no voice to speak with.
     */
    fun speak(activity: Activity, text: String, onDone: (Int) -> Unit): Int {
        if (text.isBlank()) return -1
        val id = sequence.incrementAndGet()
        activity.runOnUiThread {
            val ready = engine
            if (ready != null && engineReady) {
                utter(ready, id, text, onDone)
                return@runOnUiThread
            }
            // First use: the engine takes a moment to start. The text waits for it rather than
            // being dropped, which is what a person would expect from pressing play.
            pendingText = text
            pendingId = id
            startEngine(activity, onDone)
        }
        return id
    }

    private fun startEngine(activity: Activity, onDone: (Int) -> Unit) {
        if (engine != null) return
        engine = TextToSpeech(activity) { status ->
            engineReady = status == TextToSpeech.SUCCESS
            if (!engineReady) {
                Log.w(TAG, "no text-to-speech engine (" + status + ")")
                pendingText = null
                pendingId = -1
                return@TextToSpeech
            }
            val arabic = Locale("ar")
            val result = engine?.setLanguage(arabic)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.w(TAG, "this phone has no Arabic voice; speaking in its own language")
                engine?.setLanguage(Locale.getDefault())
            }
            engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    val id = utteranceId?.toIntOrNull() ?: return
                    activity.runOnUiThread { onDone(id) }
                }

                @Deprecated("the engine still calls this on older phones")
                override fun onError(utteranceId: String?) {
                    val id = utteranceId?.toIntOrNull() ?: return
                    activity.runOnUiThread { onDone(id) }
                }
            })
            val waiting = pendingText
            val waitingId = pendingId
            pendingText = null
            pendingId = -1
            if (waiting != null && waitingId > 0) utter(engine, waitingId, waiting, onDone)
        }
    }

    private fun utter(target: TextToSpeech?, id: Int, text: String, onDone: (Int) -> Unit) {
        val mode = TextToSpeech.QUEUE_FLUSH
        val result = target?.speak(text, mode, Bundle(), id.toString())
        if (result != TextToSpeech.SUCCESS) {
            Log.w(TAG, "the voice refused to speak")
            onDone(id)
        }
    }

    /**
     * Listens once and answers what was heard, or an empty string.
     *
     * Called from a WebView thread, so it can wait; the recogniser itself has to run on the main
     * thread. A phone with no recogniser, no permission, or no answer in time all answer "" - the
     * page shows its keyboard and nothing pretends to have heard something.
     */
    fun listenOnce(activity: Activity, timeoutMs: Long = 12_000): String {
        if (activity.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "listenOnce: no microphone permission")
            return ""
        }
        if (!SpeechRecognizer.isRecognitionAvailable(activity)) {
            Log.w(TAG, "listenOnce: this phone has no speech recogniser")
            return ""
        }
        val latch = CountDownLatch(1)
        val heard = arrayOf("")
        activity.runOnUiThread {
            val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(activity) }.getOrNull()
            if (recognizer == null) {
                latch.countDown()
                return@runOnUiThread
            }
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    heard[0] = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    runCatching { recognizer.destroy() }
                    latch.countDown()
                }

                override fun onError(error: Int) {
                    Log.w(TAG, "listenOnce: error " + error)
                    runCatching { recognizer.destroy() }
                    latch.countDown()
                }

                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            runCatching { recognizer.startListening(intent) }
            Handler(Looper.getMainLooper()).postDelayed(
                { runCatching { recognizer.stopListening() } },
                timeoutMs,
            )
        }
        latch.await(timeoutMs + 3_000, TimeUnit.MILLISECONDS)
        Log.i(TAG, "listenOnce heard " + heard[0].length + " characters")
        return heard[0]
    }

    /** «قف» while a reply is being read: the voice stops where it is. */
    fun stop(activity: Activity) {
        activity.runOnUiThread {
            pendingText = null
            pendingId = -1
            runCatching { engine?.stop() }
        }
        Log.i(TAG, "the voice was stopped by the person")
    }

    fun shutdown() {
        runCatching { engine?.shutdown() }
        engine = null
        engineReady = false
    }
}
