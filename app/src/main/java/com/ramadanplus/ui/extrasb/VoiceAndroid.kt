package com.ramadanplus.ui.extrasb

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/**
 * The phone's speech recogniser, wrapped so the screen never touches a platform constant.
 *
 * It maps every error the recogniser can report onto one of [VoiceFailures]' keys, so the Arabic
 * sentence a person reads is decided in one place and can be tested without a microphone.
 */
class VoiceRecognizer(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null

    fun available(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    /**
     * Listens for one utterance. [onResult] gets the best transcription; [onFailure] gets a
     * [VoiceFailures] key. Exactly one of them is called per [listen].
     */
    fun listen(onResult: (String) -> Unit, onFailure: (String) -> Unit) {
        if (!available()) {
            onFailure(VoiceFailures.UNAVAILABLE)
            return
        }
        stop()
        val engine = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = engine
        engine.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                onFailure(kindOf(error))
            }

            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isEmpty()) onFailure(VoiceFailures.NO_SPEECH) else onResult(spoken)
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            engine.startListening(intent)
        } catch (failed: Exception) {
            Log.w(TAG, "could not start listening: ${failed.message}")
            onFailure(VoiceFailures.CLIENT)
        }
    }

    fun stop() {
        val engine = recognizer ?: return
        try {
            engine.stopListening()
        } catch (ignored: Exception) {
            // A recogniser that is already gone has nothing to stop.
        }
        engine.destroy()
        recognizer = null
    }

    private fun kindOf(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH -> VoiceFailures.NO_MATCH
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceFailures.NO_SPEECH
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> VoiceFailures.NETWORK
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> VoiceFailures.BUSY
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceFailures.PERMISSION
        SpeechRecognizer.ERROR_AUDIO -> VoiceFailures.AUDIO
        SpeechRecognizer.ERROR_CLIENT -> VoiceFailures.CLIENT
        SpeechRecognizer.ERROR_SERVER -> VoiceFailures.SERVER
        else -> VoiceFailures.UNAVAILABLE
    }

    private companion object {
        const val TAG = "RamadanVoice"
    }
}

/**
 * The phone's own text-to-speech, in Arabic.
 *
 * It says one thing at a time: a new answer stops the previous one rather than queueing behind it,
 * because an answer to a question that has been replaced is noise. Arabic is asked for explicitly;
 * when the phone has no Arabic voice the screen says so instead of reading Arabic in another
 * language's sounds.
 */
class VoiceSpeaker(private val context: Context) {

    private var engine: TextToSpeech? = null
    private var ready = false
    private var arabic = false
    private var configured = false
    private var pending: String? = null

    /** Starts the engine. [onReady] runs once, on the main thread. */
    fun start(onReady: (arabicAvailable: Boolean) -> Unit) {
        if (engine != null) {
            onReady(arabic)
            return
        }
        // The engine's own callback can fire before the constructor's result is assigned, so the
        // callback only records that the engine is up. The Arabic voice is chosen on the first
        // speak(), when the field is certainly set.
        val created = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (!ready) Log.w(TAG, "text-to-speech did not start")
            val queued = pending
            pending = null
            val spoke = queued != null && speak(queued)
            onReady(spoke || arabic)
        }
        engine = created
    }

    /** Reads [text]. Returns false when the phone cannot speak Arabic, so the screen can say so. */
    fun speak(text: String): Boolean {
        if (text.isBlank()) return false
        if (!ready) {
            pending = text
            return true
        }
        if (!configured) {
            val chosen = engine?.setLanguage(Locale("ar"))
            arabic = chosen != null && chosen >= TextToSpeech.LANG_AVAILABLE
            configured = true
            if (!arabic) Log.w(TAG, "Arabic text-to-speech is not available on this phone")
        }
        if (!arabic) return false
        speakNow(text)
        return true
    }

    private fun speakNow(text: String) {
        val engine = engine ?: return
        engine.stop()
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
    }

    fun stop() {
        engine?.stop()
    }

    fun shutdown() {
        pending = null
        engine?.stop()
        engine?.shutdown()
        engine = null
        ready = false
        configured = false
        arabic = false
    }

    private companion object {
        const val TAG = "RamadanVoice"
        const val UTTERANCE_ID = "ramadan-voice-answer"
    }
}
