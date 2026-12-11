package com.ramadanplus.ui.extrasb

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AssistantApi
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.launch

/**
 * The assistant's own question and answer, with a microphone in front and a voice behind.
 *
 * The answer is the server's, unchanged: same endpoint, same sources, same disclaimer. What this
 * screen adds is the two ends - the question spoken instead of typed, and the answer read aloud -
 * and it reads the disclaimer too, because an answer that needs a specialist must not lose that
 * sentence on the way to being heard.
 */
class VoiceController(private val assistant: AssistantApi) {

    suspend fun ask(question: String): VoiceState {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return VoiceSpeech.failed(VoiceFailures.NO_SPEECH)
        return when (val result = assistant.ask(trimmed, screen = "assistant")) {
            is DataResult.Success -> {
                val answer = result.value
                VoiceSpeech.answered(
                    answer = answer.answer,
                    sources = answer.sources.map { source ->
                        source.referenceAr.ifBlank { source.text }
                    }.filter { it.isNotBlank() },
                    disclaimerAr = answer.disclaimerAr,
                    declined = answer.declined,
                )
            }
            is DataResult.Failure -> VoiceSpeech.failed(
                kind = if (result.error is DataError.Transport) VoiceFailures.OFFLINE else VoiceFailures.SERVER,
                question = trimmed,
            )
        }
    }
}

@Composable
fun VoiceAssistantScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val controller = remember { VoiceController(AppDeps.data(context).assistant) }
    val recognizer = remember { VoiceRecognizer(context) }
    val speaker = remember { VoiceSpeaker(context) }
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(VoiceState()) }
    var voiceNoteAr by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        speaker.start { available ->
            if (!available) voiceNoteAr = "لا يوجد صوت عربي على هذا الجهاز، لكن الإجابة مكتوبة أمامك."
        }
        onDispose {
            recognizer.stop()
            speaker.shutdown()
        }
    }

    fun speakAnswer(next: VoiceState) {
        val spoken = VoiceSpeech.toSpeak(next.answer, next.disclaimerAr)
        if (spoken.isNotBlank() && !speaker.speak(spoken)) {
            voiceNoteAr = "لا يوجد صوت عربي على هذا الجهاز، لكن الإجابة مكتوبة أمامك."
        }
        state = next
    }

    fun listen() {
        state = state.copy(phase = VoicePhase.Listening, errorAr = null, canRetry = false)
        recognizer.listen(
            onResult = { spoken ->
                state = state.copy(phase = VoicePhase.Thinking, question = spoken)
                scope.launch {
                    speakAnswer(controller.ask(spoken))
                }
            },
            onFailure = { kind ->
                state = VoiceSpeech.failed(kind, state.question)
            },
        )
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listen() else state = VoiceSpeech.failed(VoiceFailures.PERMISSION)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .testTag("screen_voice_assistant"),
    ) {
        Spacer(Modifier.height(Space.section))
        ScreenHeading(
            title = "المساعد الصوتي",
            subtitle = "اسأل بصوتك، واسمع الإجابة بمصادرها.",
        )
        Spacer(Modifier.height(Space.section))

        RamadanCard {
            Text(state.statusAr, style = MaterialTheme.typography.bodyLarge)
            if (state.question.isNotBlank()) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    "سؤالك: " + state.question,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Space.stack))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
                Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) listen() else permission.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    enabled = state.canListen,
                    modifier = Modifier.testTag("voice_listen"),
                ) {
                    Text(if (state.listening) "أستمع…" else "اسأل بصوتك")
                }
                OutlinedButton(
                    onClick = {
                        speaker.stop()
                        recognizer.stop()
                        state = state.copy(phase = VoicePhase.Idle)
                    },
                    enabled = state.listening || state.busy,
                ) { Text("إيقاف") }
            }
        }

        if (state.hasAnswer) {
            Spacer(Modifier.height(Space.section))
            RamadanCard {
                Text(state.answer, style = MaterialTheme.typography.bodyLarge)
                if (state.sourcesAr.isNotEmpty()) {
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        VoiceSpeech.sourcesAr(state.sourcesAr.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    state.sourcesAr.forEach { reference ->
                        Text(
                            "• " + reference,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val disclaimerAr = state.disclaimerAr
                if (disclaimerAr != null) {
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        disclaimerAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (voiceNoteAr != null) {
            Spacer(Modifier.height(Space.xs))
            Text(
                voiceNoteAr.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onBack != null) {
            TextButton(onClick = onBack) { Text("رجوع") }
        }
        Spacer(Modifier.height(Space.section))
    }
}
