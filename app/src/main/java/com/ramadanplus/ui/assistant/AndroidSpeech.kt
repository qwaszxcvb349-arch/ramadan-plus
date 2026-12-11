package com.ramadanplus.ui.assistant

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * The phone's own speech recogniser.
 *
 * `SpeechRecognizer` is part of Android: no key, no account, no card. On a phone whose recogniser
 * runs on the device it works offline; on one that streams to Google's service it needs a
 * connection, and that failure is reported as itself (`ERROR_NETWORK`) rather than as silence.
 */
class AndroidSpeechInput(context: Context) : SpeechInput {

    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var listener: SpeechInput.Listener? = null

    override fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    override fun start(listener: SpeechInput.Listener) {
        this.listener = listener
        if (!isAvailable()) {
            listener.onError(ERROR_NO_RECOGNISER)
            return
        }
        // A recogniser cannot be reused after it has delivered a result, so each question gets a
        // fresh one and the old one is destroyed first.
        destroy()
        val created = SpeechRecognizer.createSpeechRecognizer(appContext)
        recognizer = created
        created.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = this@AndroidSpeechInput.listener?.onReady() ?: Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = this@AndroidSpeechInput.listener?.onEnd() ?: Unit

            override fun onPartialResults(partialResults: Bundle?) {
                firstMatch(partialResults)?.let { this@AndroidSpeechInput.listener?.onPartial(it) }
            }

            override fun onResults(results: Bundle?) {
                val text = firstMatch(results).orEmpty()
                this@AndroidSpeechInput.listener?.onResult(text)
            }

            override fun onError(error: Int) = this@AndroidSpeechInput.listener?.onError(error) ?: Unit

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        created.startListening(intent())
    }

    override fun stop() {
        recognizer?.stopListening()
    }

    override fun cancel() {
        destroy()
        listener = null
    }

    private fun destroy() {
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private fun intent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        // The app is Arabic-only, so the recogniser is asked for Arabic and the phone's own
        // locale is only the fallback when it has no Arabic model.
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, ARABIC_TAG)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, ARABIC_TAG)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
        }
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
    }

    private fun firstMatch(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()

    private companion object {
        const val ARABIC_TAG = "ar"

        /** `SpeechRecognizer.ERROR_CLIENT`, the code for "there is no recogniser on this phone". */
        const val ERROR_NO_RECOGNISER = 5
    }
}

/**
 * The phone's own text-to-speech, in Arabic.
 *
 * On-device and free. [isArabicAvailable] is asked before every utterance rather than once at
 * start-up: a phone with only an English voice installed must say it has no Arabic voice, not read
 * Arabic letters out with an English engine.
 */
class AndroidSpeechOutput(context: Context) : SpeechOutput {

    private val appContext = context.applicationContext
    private var engine: TextToSpeech? = null
    private var ready = false

    private fun engine(): TextToSpeech? {
        engine?.let { return it }
        val created = TextToSpeech(appContext) { status ->
            ready = status == TextToSpeech.SUCCESS
        }
        engine = created
        return created
    }

    override fun isArabicAvailable(): Boolean {
        val tts = engine() ?: return false
        if (!ready) return false
        val result = tts.isLanguageAvailable(Locale("ar"))
        return result == TextToSpeech.LANG_AVAILABLE ||
            result == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            result == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
    }

    override fun speak(text: String) {
        val tts = engine() ?: return
        if (!ready) return
        tts.language = Locale("ar")
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
    }

    override fun stop() {
        engine?.stop()
    }

    private companion object {
        const val UTTERANCE_ID = "ramadan-plus-answer"
    }
}
