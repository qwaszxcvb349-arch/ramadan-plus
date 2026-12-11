package com.ramadanplus.ui.assistant

import com.ramadanplus.data.model.AssistantAnswer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The two device capabilities the voice assistant needs, as interfaces so the decisions above them
 * can be tested on the JVM.
 *
 * The implementations are Android's own `SpeechRecognizer` and `TextToSpeech`: both are on the
 * phone, both are free, and neither needs a key, an account or a card. When a phone has no
 * recogniser or no Arabic voice, the classes here say so in Arabic instead of pretending to listen
 * or reading Arabic letters out with an English voice.
 */
interface SpeechInput {

    /** Whether this phone has a speech recogniser at all. */
    fun isAvailable(): Boolean

    fun start(listener: Listener)

    fun stop()

    fun cancel()

    interface Listener {
        fun onReady()

        /** What the recogniser thinks it heard so far; drawn in the box, not sent. */
        fun onPartial(text: String)

        /** The final words. This is what becomes the question. */
        fun onResult(text: String)

        /** `SpeechRecognizer.ERROR_*`, passed through untranslated so the copy lives in one place. */
        fun onError(code: Int)

        fun onEnd()
    }
}

/** Speaking the answer back. */
interface SpeechOutput {

    /** Whether an Arabic voice is installed, which is the only voice this screen may use. */
    fun isArabicAvailable(): Boolean

    fun speak(text: String)

    fun stop()
}

/**
 * Voice in and voice out for the assistant.
 *
 * The rules it enforces, each one a test:
 * - The microphone only opens when nothing is being asked and nothing is being spoken.
 * - A recognised question goes into the same [AssistantController.ask] path as a typed one; voice
 *   is an input method, not a second assistant.
 * - An answer to a spoken question is read back, and an answer to a typed one is not: reading
 *   aloud to someone who did not speak is noise in a room.
 * - Every failure has an Arabic sentence. Silence with a dead microphone is the one outcome this
 *   class refuses to produce.
 */
class VoiceAssistant(
    private val input: SpeechInput,
    private val output: SpeechOutput,
) {

    private val _listening = MutableStateFlow(false)
    val listening: StateFlow<Boolean> = _listening.asStateFlow()

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    /** The Arabic sentence to draw under the box, or null. */
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** True when the last question came in by voice, so its answer is read back. */
    private var spokenQuestion = false

    /** Called with the recognised words. Set by [start]. */
    private var onQuestion: ((String) -> Unit)? = null

    private val listener = object : SpeechInput.Listener {
        override fun onReady() {
            _error.value = null
        }

        override fun onPartial(text: String) = Unit

        override fun onResult(text: String) {
            _listening.value = false
            val question = text.trim()
            if (question.isEmpty()) {
                _error.value = HEARD_NOTHING
                return
            }
            spokenQuestion = true
            onQuestion?.invoke(question)
        }

        override fun onError(code: Int) {
            _listening.value = false
            _error.value = messageFor(code)
        }

        override fun onEnd() {
            _listening.value = false
        }
    }

    /**
     * Opens the microphone. [onQuestion] receives the final words; the caller asks the assistant
     * with them exactly as it would with typed text.
     */
    fun start(onQuestion: (String) -> Unit) {
        if (_listening.value) return
        if (!input.isAvailable()) {
            _error.value = NO_RECOGNISER
            return
        }
        this.onQuestion = onQuestion
        _error.value = null
        _listening.value = true
        input.start(listener)
    }

    /** Stops listening without asking anything. */
    fun stop() {
        if (!_listening.value) return
        _listening.value = false
        input.stop()
    }

    /**
     * Reads an answer back, but only when the question was spoken. Returns whether it spoke, so the
     * screen can offer "اسمع الجواب" either way.
     */
    fun onAnswer(answer: AssistantAnswer, wasSpoken: Boolean = spokenQuestion): Boolean {
        spokenQuestion = false
        if (!wasSpoken) return false
        return speak(answer)
    }

    /** Reads an answer back on request, whether or not the question was spoken. */
    fun speak(answer: AssistantAnswer): Boolean {
        val text = spokenText(answer)
        if (text.isEmpty()) {
            _error.value = NOTHING_TO_READ
            return false
        }
        if (!output.isArabicAvailable()) {
            _error.value = NO_ARABIC_VOICE
            return false
        }
        _speaking.value = true
        output.speak(text)
        return true
    }

    fun stopSpeaking() {
        if (!_speaking.value) return
        _speaking.value = false
        output.stop()
    }

    /** Called when the screen goes away: the microphone and the voice are both released. */
    fun release() {
        _listening.value = false
        _speaking.value = false
        input.cancel()
        output.stop()
    }

    fun clearError() {
        _error.value = null
    }

    companion object {
        const val NO_RECOGNISER =
            "هذا الهاتف لا يوفّر التعرّف على الصوت. اكتب سؤالك وسيُجاب كما يُجاب الصوت."
        const val HEARD_NOTHING = "لم أسمع كلاماً. اضغط الزر وتكلّم مرة أخرى."
        const val NO_ARABIC_VOICE =
            "لا يوجد صوت عربي مثبّت على الهاتف. ثبّت صوتاً عربياً من إعدادات النطق ليُقرأ الجواب."
        const val NOTHING_TO_READ = "لا يوجد جواب يُقرأ."
        const val NEEDS_PERMISSION = "التطبيق يحتاج إذن المايكروفون ليسأل بصوتك."
        const val NEEDS_NETWORK =
            "التعرّف على الصوت على هذا الهاتف يحتاج اتصالاً بالإنترنت. اكتب سؤالك أو اتصل ثم أعد المحاولة."
        const val AUDIO_BUSY = "تعذّر تشغيل المايكروفون. أغلق التطبيقات التي تستخدمه وأعد المحاولة."
        const val DID_NOT_UNDERSTAND = "لم أفهم الكلام. أعد المحاولة بصوت أوضح."

        /**
         * The recogniser's own error codes (`SpeechRecognizer.ERROR_*`), in Arabic. The numbers are
         * repeated here rather than imported so this file stays plain Kotlin and testable.
         */
        fun messageFor(code: Int): String = when (code) {
            2 -> NEEDS_NETWORK                    // ERROR_NETWORK
            3 -> AUDIO_BUSY                       // ERROR_AUDIO
            6 -> HEARD_NOTHING                    // ERROR_SPEECH_TIMEOUT
            7 -> DID_NOT_UNDERSTAND               // ERROR_NO_MATCH
            9 -> NEEDS_PERMISSION                 // ERROR_INSUFFICIENT_PERMISSIONS
            12, 13 -> NO_RECOGNISER               // ERROR_LANGUAGE_NOT_SUPPORTED / _UNAVAILABLE
            else -> DID_NOT_UNDERSTAND
        }

        /**
         * What is read aloud: the answer's paragraphs, in order, with the display-only emphasis
         * markers removed, then the disclaimer the server sent. The sources are not read: a list of
         * collection names and page numbers is for the eye, and the disclaimer is the one sentence
         * that must not be lost when the answer is heard rather than read.
         */
        fun spokenText(answer: AssistantAnswer): String {
            val body = assistantParagraphs(answer.answer).joinToString("\n")
            val disclaimer = answer.disclaimerAr?.trim().orEmpty()
            return when {
                body.isEmpty() -> disclaimer
                disclaimer.isEmpty() -> body
                else -> body + "\n" + disclaimer
            }
        }
    }
}
