package com.ramadanplus.ui.chat.list

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.nav.AppDeps
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * The chat list: the five filters with their counts, a row per conversation with swipe actions, the
 * new-chat sheet, and the four states the list can be in.
 *
 * The row itself keeps the shape the app already draws - a leading circle, a name over a preview, a
 * time and an unread badge at the end - and this package does not restyle it. Wiring the screen into
 * the shell is one line in navigation, which this package does not own.
 */
@Composable
fun ChatListScreen(onOpenConversation: (String) -> Unit) {
    val context = LocalContext.current
    val factory = remember(context) {
        ChatListViewModel.Factory(
            chat = AppDeps.data(context).chat,
            filters = PrefsChatFilterStore(context),
        )
    }
    val viewModel: ChatListViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChatListContent(
        state = state,
        filter = viewModel.filter,
        onSelectFilter = viewModel::selectFilter,
        onRetry = viewModel::refresh,
        onAction = viewModel::perform,
        onClearNotice = viewModel::clearNotice,
        onOpenConversation = onOpenConversation,
    )
}

/** The screen without the wiring, so a preview or a UI test can drive every state by hand. */
@Composable
fun ChatListContent(
    state: ChatListUiState,
    filter: ChatFilter,
    onSelectFilter: (ChatFilter) -> Unit,
    onRetry: () -> Unit,
    onAction: (ChatAction, ChatRow) -> Unit,
    onClearNotice: () -> Unit,
    onOpenConversation: (String) -> Unit,
) {
    var sheetOpen by remember { mutableStateOf(false) }
    var cameraNote by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.screen, vertical = Space.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "المحادثات",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(
                modifier = Modifier.testTag("chat_camera"),
                onClick = { cameraNote = true },
            ) {
                Text("كاميرا")
            }
        }
        if (cameraNote) {
            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.screen, vertical = Space.xxs)
                    .testTag("chat_camera_reason"),
                text = "كاميرا المحادثة محتاجة رفع صورة للخادم، وده مش في العقد بعد: الرسائل بتتقري وبتتبعت نص بس.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FilterRow(
            selected = filter,
            counts = countsOf(state),
            onSelect = onSelectFilter,
        )
        NoticeLine(state = state, onClear = onClearNotice)
        Box(modifier = Modifier.weight(1f)) {
            when (state) {
                ChatListUiState.Loading -> LoadingState()
                is ChatListUiState.Failed -> FailedState(state = state, onRetry = onRetry)
                is ChatListUiState.Empty -> EmptyState(state = state, onRetry = onRetry)
                is ChatListUiState.Ready -> ReadyState(
                    state = state,
                    onOpen = onOpenConversation,
                    onAction = onAction,
                )
            }
        }
        Button(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.screen, vertical = Space.sm)
                .testTag("chat_new"),
            onClick = { sheetOpen = true },
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = null)
            Text(text = "  محادثة جديدة")
        }
    }

    if (sheetOpen) {
        NewChatSheet(
            onDismiss = { sheetOpen = false },
            onOpen = { sheetOpen = false },
        )
    }
}

private fun countsOf(state: ChatListUiState): ChatListCounts = when (state) {
    is ChatListUiState.Ready -> state.counts
    is ChatListUiState.Empty -> state.counts
    else -> ChatListCounts()
}

@Composable
private fun FilterRow(
    selected: ChatFilter,
    counts: ChatListCounts,
    onSelect: (ChatFilter) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen),
        horizontalArrangement = Arrangement.spacedBy(Space.chip),
    ) {
        items(ChatFilter.entries.toList()) { filter ->
            FilterChip(
                modifier = Modifier.testTag(filter.tag),
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = {
                    Text("${filter.labelAr} ${ChatListFormat.digits(counts.forFilter(filter).toString())}")
                },
            )
        }
    }
}

@Composable
private fun NoticeLine(state: ChatListUiState, onClear: () -> Unit) {
    val notice = when (state) {
        is ChatListUiState.Ready -> state.notice
        is ChatListUiState.Empty -> state.notice
        else -> null
    } ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen, vertical = Space.xxs)
            .testTag("chat_notice"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = notice,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onClear) { Text("تمام") }
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("chat_loading"),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun FailedState(state: ChatListUiState.Failed, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Space.screen)
            .testTag("chat_error"),
        verticalArrangement = Arrangement.spacedBy(Space.stack, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = state.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.canRetry) {
            Button(modifier = Modifier.testTag("chat_retry"), onClick = onRetry) { Text("جرب تاني") }
        }
    }
}

@Composable
private fun EmptyState(state: ChatListUiState.Empty, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Space.screen)
            .testTag("chat_empty"),
        verticalArrangement = Arrangement.spacedBy(Space.stack, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = state.reason,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.offline) {
            Text(
                text = "آخر محاولة تحديث فشلت، فالقايمة دي مش محدّثة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(modifier = Modifier.testTag("chat_retry"), onClick = onRetry) { Text("جرب تاني") }
    }
}

@Composable
private fun ReadyState(
    state: ChatListUiState.Ready,
    onOpen: (String) -> Unit,
    onAction: (ChatAction, ChatRow) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (state.offline) {
            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.screen, vertical = Space.xxs)
                    .testTag("chat_offline"),
                text = "الشبكة واقعة، ودي آخر نسخة من المحادثات.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(modifier = Modifier.fillMaxSize().testTag("chat_rows")) {
            items(state.rows, key = { it.id }) { row ->
                SwipeableChatRow(
                    row = row,
                    onOpen = { onOpen(row.id) },
                    onAction = { action -> onAction(action, row) },
                )
                HorizontalDivider()
            }
        }
    }
}

/**
 * One row, with the actions hidden behind a horizontal swipe.
 *
 * A swipe right shows what can be done to a conversation from its read side; a swipe left shows the
 * rest. The row always snaps back, whether the action ran or was refused, so the list never stays
 * half-open behind a notice.
 */
@Composable
private fun SwipeableChatRow(
    row: ChatRow,
    onOpen: () -> Unit,
    onAction: (ChatAction) -> Unit,
) {
    val revealPx = with(androidx.compose.ui.platform.LocalDensity.current) { ACTION_AREA.toPx() }
    val offset = remember(row.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val leading = listOf(ChatAction.MarkRead, ChatAction.MarkUnread)
    val trailing = listOf(ChatAction.Pin, ChatAction.Mute, ChatAction.Archive, ChatAction.Favorite, ChatAction.Delete)

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ROW_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ActionStrip(actions = leading, onAction = { action ->
                onAction(action)
                scope.launch { offset.animateTo(0f) }
            })
            ActionStrip(actions = trailing, onAction = { action ->
                onAction(action)
                scope.launch { offset.animateTo(0f) }
            })
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .pointerInput(row.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val target = when {
                                    offset.value > revealPx / 2 -> revealPx
                                    offset.value < -revealPx / 2 -> -revealPx
                                    else -> 0f
                                }
                                offset.animateTo(target)
                            }
                        },
                    ) { _, dragAmount ->
                        scope.launch {
                            offset.snapTo((offset.value + dragAmount).coerceIn(-revealPx, revealPx))
                        }
                    }
                }
                .clickable {
                    if (offset.value == 0f) {
                        onOpen()
                    } else {
                        scope.launch { offset.animateTo(0f) }
                    }
                },
        ) {
            ChatRowContent(row = row)
        }
    }
}

@Composable
private fun ActionStrip(actions: List<ChatAction>, onAction: (ChatAction) -> Unit) {
    Row(
        modifier = Modifier.width(ACTION_AREA),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { action ->
            Column(
                modifier = Modifier
                    .testTag(action.tag)
                    .clickable { onAction(action) }
                    .padding(Space.xxs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = action.labelAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (action.wired) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                if (!action.wired) {
                    Text(
                        text = "غير متاح",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The row as the app already draws it: circle, name over preview, time and unread badge. */
@Composable
private fun ChatRowContent(row: ChatRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = Space.screen),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        Box(
            modifier = Modifier
                .size(AVATAR)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = row.initials,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = row.preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = row.timeAr,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (row.unread > 0) {
                Box(
                    modifier = Modifier
                        .padding(top = Space.xxs)
                        .size(BADGE)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ChatListFormat.digits(row.unread.toString()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

private val ROW_HEIGHT = 72.dp
private val AVATAR = 48.dp
private val BADGE = 20.dp
private val ACTION_AREA = 150.dp
