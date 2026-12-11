package com.ramadanplus.ui.assistant

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.api.AssistantApi
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.flow.StateFlow

/**
 * Holds the assistant's state for as long as the screen is on the back stack, so a rotation does
 * not lose a question that is already in flight or an answer already on screen. All the decisions
 * are in [AssistantController] and [VoiceAssistant], which are plain Kotlin and have their own
 * tests.
 *
 * The assistant is reached through [AppDeps], never by constructing a client or a URL here: that is
 * the navigation contract's rule, and it is what keeps one session and one wiring in the process.
 *
 * Voice is a second way into the same question box, not a second assistant: [askByVoice] hands the
 * recognised words to the same [AssistantController.ask] the button calls, and only that path is
 * read back aloud.
 */
class AssistantViewModel(
    assistant: AssistantApi,
    val voice: VoiceAssistant,
) : ViewModel() {

    private val controller = AssistantController(assistant, viewModelScope)

    val state: StateFlow<AssistantUiState> = controller.state
    val draft: StateFlow<String> = controller.draft

    val listening: StateFlow<Boolean> = voice.listening
    val speaking: StateFlow<Boolean> = voice.speaking
    val voiceError: StateFlow<String?> = voice.error

    /** True while the answer on screen came from a spoken question, so it is read back once. */
    private var answerShouldBeRead = false

    fun editDraft(text: String) = controller.editDraft(text)

    /** The button: asks what is typed, and does not read the answer aloud. */
    fun askTyped() {
        answerShouldBeRead = false
        controller.ask()
    }

    fun retry() {
        answerShouldBeRead = false
        controller.retry()
    }

    /** Opens the microphone; the recognised words go into the box and are asked immediately. */
    fun startListening() {
        voice.start { question ->
            controller.editDraft(question)
            answerShouldBeRead = true
            controller.ask(question)
        }
    }

    fun stopListening() = voice.stop()

    /**
     * Called once when an answer arrives. Reads it back only when the question was spoken, and
     * clears the flag so a recomposition cannot read the same answer twice.
     */
    fun onAnswerShown(answer: com.ramadanplus.data.model.AssistantAnswer) {
        val wasSpoken = answerShouldBeRead
        answerShouldBeRead = false
        voice.onAnswer(answer, wasSpoken)
    }

    fun speakAnswer(answer: com.ramadanplus.data.model.AssistantAnswer) {
        voice.speak(answer)
    }

    fun stopSpeaking() = voice.stopSpeaking()

    fun clearVoiceError() = voice.clearError()

    override fun onCleared() {
        voice.release()
        super.onCleared()
    }

    /** The registration's factory: the real wiring, one per process, from [AppDeps]. */
    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AssistantViewModel(
            assistant = AppDeps.data(context).assistant,
            voice = VoiceAssistant(AndroidSpeechInput(context), AndroidSpeechOutput(context)),
        ) as T
    }

    /**
     * The same screen over a given interface, for a preview or a test with the in-memory backend.
     * Its microphone reports that the phone has no recogniser, which is the honest answer when
     * there is no phone.
     */
    class ForApi(private val assistant: AssistantApi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AssistantViewModel(
            assistant = assistant,
            voice = VoiceAssistant(NoSpeechInput, NoSpeechOutput),
        ) as T
    }
}

/** A phone with no recogniser: every attempt answers with the Arabic sentence that says so. */
private object NoSpeechInput : SpeechInput {
    override fun isAvailable(): Boolean = false
    override fun start(listener: SpeechInput.Listener) = listener.onError(5)
    override fun stop() = Unit
    override fun cancel() = Unit
}

/** A phone with no voice: nothing is spoken, and the screen says why. */
private object NoSpeechOutput : SpeechOutput {
    override fun isArabicAvailable(): Boolean = false
    override fun speak(text: String) = Unit
    override fun stop() = Unit
}
