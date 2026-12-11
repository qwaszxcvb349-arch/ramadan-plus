package com.ramadanplus.ui.assistant

import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.data.api.AssistantApi
import com.ramadanplus.data.model.AssistantAnswer

/** A question a person can send with one tap, so the first screen is not an empty box. */
internal const val EXAMPLE_QUESTION = "ما حكم من نسي صيام يوم من رمضان؟"

/**
 * The assistant screen.
 *
 * It renders exactly one of four states and never leaves a blank panel: idle with an example,
 * asking with a spinner and a sentence, answered with the Arabic text in its paragraphs, and
 * failed with the real error and a retry that is drawn only when retrying can help.
 *
 * The answer, the disclaimer, the confidence and the Arabic message the server sends when it
 * cannot answer all come from the server. The app adds no copy of its own to them.
 *
 * It reaches the server through [com.ramadanplus.ui.nav.AppDeps], as the navigation contract
 * requires, so the registration passes nothing but the back control.
 *
 * [onBack] is optional: when the shell wants a visible back control it passes
 * `navController::popBackStack`, otherwise the system back button handles it.
 */
@Composable
fun AssistantScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val viewModel: AssistantViewModel = viewModel(factory = AssistantViewModel.Factory(context))
    AssistantContent(viewModel, modifier, onBack)
}

/**
 * The same screen over a given [AssistantApi], for a preview or a test that runs the in-memory
 * backend. The registration uses [AssistantScreen]; this overload exists so the screen can be
 * exercised without the real wiring.
 */
@Composable
internal fun AssistantScreenWith(
    assistant: AssistantApi,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val viewModel: AssistantViewModel = viewModel(factory = AssistantViewModel.ForApi(assistant))
    AssistantContent(viewModel, modifier, onBack)
}

@Composable
private fun AssistantContent(
    viewModel: AssistantViewModel,
    modifier: Modifier,
    onBack: (() -> Unit)?,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("screen_assistant"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onBack != null) {
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onBack, modifier = Modifier.testTag("assistant_back")) {
                    Text("رجوع")
                }
            }
        }

        Text(
            text = "المساعد",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "اسأل عن الصيام والصلاة والقيام والأذكار. الإجابات إرشادية وليست فتوى.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = draft,
            onValueChange = viewModel::editDraft,
            modifier = Modifier.fillMaxWidth().testTag("assistant_question"),
            placeholder = { Text("اكتب سؤالك") },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val asking = state is AssistantUiState.Asking
            TextButton(
                onClick = { viewModel.ask() },
                enabled = !asking && draft.isNotBlank(),
                modifier = Modifier.testTag("assistant_ask"),
            ) {
                Text(if (asking) "جارٍ الإرسال" else "اسأل")
            }
            val current = state
            if (current is AssistantUiState.Failed && current.canRetry) {
                TextButton(onClick = { viewModel.retry() }, modifier = Modifier.testTag("assistant_retry")) {
                    Text("أعد المحاولة")
                }
            }
        }

        when (val current = state) {
            is AssistantUiState.Idle -> IdlePanel(onExample = viewModel::editDraft)
            is AssistantUiState.Asking -> AskingPanel()
            is AssistantUiState.Answered -> AnswerPanel(current.answer)
            is AssistantUiState.Failed -> FailurePanel(current.message)
        }
    }
}

@Composable
private fun IdlePanel(onExample: (String) -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("assistant_idle"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "مثال على ما يمكن أن يُسأل",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = EXAMPLE_QUESTION,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(
                onClick = { onExample(EXAMPLE_QUESTION) },
                modifier = Modifier.testTag("assistant_example"),
            ) {
                Text("استخدم هذا السؤال")
            }
        }
    }
}

@Composable
private fun AskingPanel() {
    Row(
        modifier = Modifier.fillMaxWidth().testTag("assistant_asking"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
        Text(
            text = "جارٍ البحث عن إجابة…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AnswerPanel(answer: AssistantAnswer) {
    val paragraphs = assistantParagraphs(answer.answer)
    Column(
        modifier = Modifier.fillMaxWidth().testTag("assistant_answer"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (paragraphs.isEmpty()) {
                    // An answer with no text is a failed answer, and it says so instead of drawing
                    // an empty card.
                    Text(
                        text = AssistantController.UNREADABLE_ANSWER,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    paragraphs.forEach { paragraph ->
                        Text(
                            text = paragraph,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                confidenceLabelAr(answer.confidence)?.let { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("assistant_confidence"),
                    )
                }
            }
        }

        // The disclaimer is its own line under the answer, never folded into it: the server sends
        // it so the person can see that the answer is guidance and not a fatwa.
        answer.disclaimerAr?.takeIf { it.isNotBlank() }?.let { disclaimer ->
            Text(
                text = disclaimer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().testTag("assistant_disclaimer"),
            )
        }

        if (answer.sources.isNotEmpty()) {
            val uriHandler = LocalUriHandler.current
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "المصادر",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    // The per-source credit is drawn only when the sources disagree about who to
                    // credit; otherwise the answer's single footer line carries it once.
                    val perSourceCredits = answer.sources.map { creditLabelAr(it) }.distinct().size > 1
                    answer.sources.forEach { source ->
                        val reference = sourceReferenceAr(source)
                        val link = sourceLinkOrNull(source.credit)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (link != null) {
                                        Modifier
                                            .clickable { uriHandler.openUri(link) }
                                            .testTag("assistant_source_link")
                                    } else {
                                        Modifier.testTag("assistant_source")
                                    },
                                ),
                        ) {
                            reference?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (perSourceCredits) {
                                Text(
                                    text = creditLabelAr(source),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    creditsFooterAr(answer.credits)?.let { footer ->
                        Text(
                            text = footer,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("assistant_credits"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FailurePanel(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("assistant_failed"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "تعذّر الحصول على إجابة",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("assistant_failed_message"),
            )
        }
    }
}
