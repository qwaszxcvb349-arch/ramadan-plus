package com.ramadanplus.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.Space

/**
 * Opening a chat with a person, by user id.
 *
 * The friends screens know a user id and nothing else: the backend only hands out a conversation id
 * at the moment a request is accepted, so an existing friendship has no id to open. Section 5 of
 * `docs/NAVIGATION_CONTRACT.md` makes chat the only place a conversation is created, so the
 * resolution lives here and the friends screens call this instead of building one.
 *
 * It is idempotent because the server's `POST /conversations/direct` is: the same pair of people
 * always answers with the same conversation, so opening a friend twice cannot make a second one and
 * cannot lose the first one's history. The screen does not navigate on a failure: it shows the
 * real Arabic error and a retry, so a person is never dropped into a thread that does not exist.
 *
 * The signature is fixed for the registration file, which calls it:
 *
 *     @Composable fun ChatWithUserScreen(userId: String, onOpenThread: (conversationId: String) -> Unit)
 */
@Composable
fun ChatWithUserScreen(
    userId: String,
    onOpenThread: (conversationId: String) -> Unit,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: ChatWithUserViewModel = viewModel(
        key = "chat_with_$userId",
        factory = ChatWithUserViewModel.Factory(context, userId),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChatWithUserContent(state = state, onRetry = viewModel::retry, onOpenThread = onOpenThread, onBack = onBack)
}

/** The same screen without the view model, so it can be drawn from a fixed state. */
@Composable
fun ChatWithUserContent(
    state: ChatWithUserState,
    onRetry: () -> Unit,
    onOpenThread: (conversationId: String) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    // Navigation happens once the server has named the conversation, never before it.
    LaunchedEffect(state) {
        if (state is ChatWithUserState.Resolved) onOpenThread(state.conversationId)
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = Space.screen).testTag("screen_chat_with_user"),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Space.section),
    ) {
        // A screen reached from a list must not depend on the system back button: a device
        // with the gesture bar hidden leaves it with no way out.
        TextButton(
            onClick = onBack,
            modifier = Modifier.testTag("chat_with_user_back"),
        ) { Text("رجوع") }

        ScreenHeading(
            title = ChatFormat.LIST_TITLE,
            subtitle = ChatFormat.LIST_SUBTITLE,
            modifier = Modifier.padding(top = Space.screen),
        )
        when (state) {
            ChatWithUserState.Resolving -> ChatLoadingBlock("chat_with_user_loading")

            is ChatWithUserState.Failed -> ChatMessageBlock(
                title = ChatFormat.LIST_TITLE,
                body = ChatFormat.loadErrorLabel(state.error),
                tag = "chat_with_user_error",
                actionLabel = ChatFormat.RETRY,
                onAction = onRetry,
                actionTag = "chat_with_user_retry",
            )

            // The thread is about to open; nothing is claimed while that happens.
            is ChatWithUserState.Resolved -> ChatLoadingBlock("chat_with_user_loading")
        }
    }
}
