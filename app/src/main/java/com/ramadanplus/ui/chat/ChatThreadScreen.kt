package com.ramadanplus.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.Space

/**
 * RAMADAN CHAT: one conversation.
 *
 * The signature is fixed by `docs/NAVIGATION_CONTRACT.md` section 3. Going back is the system back
 * button, which the NavHost handles, so this screen adds no back control of its own.
 *
 * Three things this screen must not do, because each would show something false: it must not draw
 * a message as sent before the server has it, it must not drop a message that failed to send, and
 * it must not claim the conversation is encrypted, because in v1 it is not.
 */
@Composable
fun ChatThreadScreen(conversationId: String) {
    val context = LocalContext.current
    val viewModel: ChatThreadViewModel = viewModel(
        key = "chat_thread_$conversationId",
        factory = ChatThreadViewModel.Factory(context, conversationId),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChatThreadContent(
        state = state,
        onDraftChange = viewModel::onDraftChange,
        onSend = viewModel::send,
        onRetry = viewModel::retry,
        onLoadOlder = viewModel::loadOlder,
        onReload = viewModel::reload,
    )
}

/** The same screen without the view model, so it can be drawn from a fixed state. */
@Composable
fun ChatThreadContent(
    state: ChatThreadUiState,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: (String) -> Unit,
    onLoadOlder: () -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().testTag("screen_chat_thread"),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.title.ifBlank { ChatFormat.UNKNOWN_TITLE },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.hasOlder) {
                TextButton(
                    onClick = onLoadOlder,
                    enabled = !state.loadingOlder,
                    modifier = Modifier.testTag("chat_load_older"),
                ) {
                    Text(ChatFormat.LOAD_OLDER, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        when {
            state.loading -> ChatLoadingBlock("chat_thread_loading")

            state.error != null -> Column(modifier = Modifier.padding(horizontal = Space.screen)) {
                ChatMessageBlock(
                    title = ChatFormat.UNKNOWN_TITLE,
                    body = ChatFormat.loadErrorLabel(state.error),
                    tag = "chat_thread_error",
                    actionLabel = ChatFormat.RETRY,
                    onAction = onReload,
                    actionTag = "chat_thread_retry",
                )
            }

            state.isEmpty -> Column(modifier = Modifier.padding(horizontal = Space.screen)) {
                ChatMessageBlock(
                    title = ChatFormat.EMPTY_THREAD_TITLE,
                    body = ChatFormat.EMPTY_THREAD_BODY,
                    tag = "chat_thread_empty",
                )
            }

            else -> LazyColumn(
                // Newest first in the state, drawn from the bottom up, so the message a person
                // just sent or received is the one at the composer and no scroll is needed.
                modifier = Modifier.fillMaxWidth().weight(1f).testTag("chat_bubbles"),
                state = rememberLazyListState(),
                reverseLayout = true,
                contentPadding = PaddingValues(horizontal = Space.screen, vertical = Space.xs),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                items(state.bubbles, key = { it.key }) { bubble ->
                    ChatBubbleRow(bubble = bubble, onRetry = onRetry)
                }
            }
        }

        Composer(
            state = state,
            onDraftChange = onDraftChange,
            onSend = onSend,
        )
    }
}

@Composable
private fun ChatBubbleRow(bubble: ChatBubble, onRetry: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container = when {
        bubble.state == ChatBubbleState.Failed -> colors.errorContainer
        bubble.mine -> colors.secondaryContainer
        else -> colors.surface
    }
    val content = when {
        bubble.state == ChatBubbleState.Failed -> colors.onErrorContainer
        bubble.mine -> colors.onSecondaryContainer
        else -> colors.onSurface
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (bubble.mine) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = container,
            contentColor = content,
            shape = bubbleShape(bubble.mine),
            border = if (bubble.mine || bubble.state == ChatBubbleState.Failed) {
                null
            } else {
                BorderStroke(Space.hairline, colors.outline)
            },
            modifier = Modifier.widthIn(max = 320.dp).testTag("chat_bubble_${bubble.key}"),
        ) {
            Column(modifier = Modifier.padding(horizontal = Space.s, vertical = Space.xs)) {
                if (!bubble.mine && (bubble.senderDeleted || bubble.senderName.isNotBlank())) {
                    Text(
                        text = if (bubble.senderDeleted) ChatFormat.DELETED_ACCOUNT else bubble.senderName,
                        modifier = if (bubble.senderDeleted) Modifier.testTag("chat_deleted_sender_${bubble.key}") else Modifier,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(
                    text = if (bubble.deleted) ChatFormat.DELETED_MESSAGE else bubble.body,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = if (bubble.deleted) FontStyle.Italic else FontStyle.Normal,
                    color = if (bubble.deleted) colors.onSurfaceVariant else content,
                )
                BubbleFooter(bubble = bubble, onRetry = onRetry)
            }
        }
    }
}

@Composable
private fun Composer(
    state: ChatThreadUiState,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.s)) {
        state.sendError?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = Space.xs).testTag("chat_send_error"),
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            OutlinedTextField(
                value = state.draft,
                onValueChange = onDraftChange,
                placeholder = { Text(ChatFormat.DRAFT_HINT) },
                maxLines = 4,
                modifier = Modifier.weight(1f).testTag("chat_draft"),
            )
            Button(
                onClick = onSend,
                enabled = state.canSend,
                modifier = Modifier.padding(start = Space.s).testTag("chat_send"),
            ) {
                Text(ChatFormat.SEND)
            }
        }
    }
}
