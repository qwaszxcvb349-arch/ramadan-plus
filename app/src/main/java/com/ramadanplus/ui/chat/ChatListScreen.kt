package com.ramadanplus.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.Sizes
import com.ramadanplus.core.design.Space

/**
 * RAMADAN CHAT: the conversations this person is in.
 *
 * The signature is fixed by `docs/NAVIGATION_CONTRACT.md` section 3, because the registration file
 * calls it. The only way out of the screen is [onOpenThread], which carries a server conversation
 * id; this screen never opens a route itself and never imports another feature's package.
 */
@Composable
fun ChatListScreen(
    onOpenThread: (conversationId: String) -> Unit,
    onOpenFriends: () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: ChatListViewModel = viewModel(factory = ChatListViewModel.Factory(context))
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChatListContent(
        state = state,
        onOpenThread = onOpenThread,
        onRetry = viewModel::refresh,
        onOpenFriends = onOpenFriends,
    )
}

/** The same screen without the view model, so it can be drawn from a fixed state. */
@Composable
fun ChatListContent(
    state: ChatListUiState,
    onOpenThread: (conversationId: String) -> Unit,
    onRetry: () -> Unit,
    onOpenFriends: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = Space.screen).testTag("screen_chat_list"),
        verticalArrangement = Arrangement.spacedBy(Space.section),
    ) {
        ScreenHeading(
            title = ChatFormat.LIST_TITLE,
            subtitle = ChatFormat.LIST_SUBTITLE,
            modifier = Modifier.padding(top = Space.screen),
        )

        when (state) {
            ChatListUiState.Loading -> ChatLoadingBlock("chat_list_loading")

            // An empty list is a dead end unless it offers the one action that fills it. The body
            // already says conversations start from a friend or a group; this is the door to the
            // friend half of that sentence.
            ChatListUiState.Empty -> ChatMessageBlock(
                title = ChatFormat.EMPTY_LIST_TITLE,
                body = ChatFormat.EMPTY_LIST_BODY,
                tag = "chat_list_empty",
                actionLabel = "افتح الأصدقاء",
                onAction = onOpenFriends,
                actionTag = "chat_list_open_friends",
            )

            is ChatListUiState.Failed -> ChatMessageBlock(
                title = ChatFormat.LIST_TITLE,
                body = ChatFormat.loadErrorLabel(state.error),
                tag = "chat_list_error",
                actionLabel = ChatFormat.RETRY,
                onAction = onRetry,
                actionTag = "chat_list_retry",
            )

            is ChatListUiState.Ready -> LazyColumn(
                // The list takes the height that is left. Without the weight it measures as tall
                // as its content inside a Column and runs under the bottom bar.
                modifier = Modifier.fillMaxWidth().weight(1f).testTag("chat_list_rows"),
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                items(state.rows, key = { it.conversationId }) { row ->
                    ChatRowCard(row = row, onOpenThread = onOpenThread)
                }
            }
        }
    }
}

@Composable
private fun ChatRowCard(row: ChatRow, onOpenThread: (String) -> Unit) {
    RamadanCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenThread(row.conversationId) }
            .testTag("chat_row_${row.conversationId}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChatAvatar(title = row.title, conversationId = row.conversationId, avatarUrl = row.avatarUrl)
            Column(modifier = Modifier.weight(1f).padding(start = Space.m)) {
                val kindLabel = ChatFormat.rowKindLabel(row.isGroup)
                if (kindLabel != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChatRowTitle(title = row.title, modifier = Modifier.weight(1f, fill = false))
                        Text(
                            text = kindLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(start = Space.xs)
                                .testTag("chat_row_kind_${row.conversationId}"),
                        )
                    }
                } else {
                    ChatRowTitle(title = row.title)
                }
                Text(
                    text = row.preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Space.xxs),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (row.timeLabel.isNotEmpty()) {
                    Text(
                        text = row.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                row.unreadLabel?.let { label ->
                    UnreadBadge(label = label, conversationId = row.conversationId)
                }
            }
        }
    }
}

@Composable
private fun ChatRowTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun ChatAvatar(title: String, conversationId: String, avatarUrl: String?) {
    Box(
        modifier = Modifier
            // A size, not a gap: Sizes.medallion is the 32 the scale already uses for a small disc.
            .size(Sizes.medallion)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .testTag("chat_avatar_$conversationId"),
        contentAlignment = Alignment.Center,
    ) {
        // The initials are drawn first and the picture is laid over them. That way there is never an
        // empty circle: no picture, a picture still loading, and a picture that failed all show the
        // initials, and only a picture that arrives covers them.
        Text(
            text = ChatFormat.initials(title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
        )
        if (avatarUrl != null) {
            AsyncImage(
                model = avatarUrl,
                // The name is already in the row's own text, so the picture adds nothing a screen
                // reader needs to hear twice.
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .testTag("chat_avatar_image_$conversationId"),
            )
        }
    }
}
