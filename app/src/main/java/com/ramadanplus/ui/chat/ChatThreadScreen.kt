package com.ramadanplus.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.Icons
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.ui.chat.media.ChatMediaBubble
import com.ramadanplus.ui.chat.media.StickerSheetPanel
import com.ramadanplus.ui.chat.media.ChatMediaSpec
import com.ramadanplus.ui.chat.media.ViewOnceLedger
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ramadanplus.core.design.GoldSoft
import com.ramadanplus.core.design.InkPrimary
import com.ramadanplus.core.design.Sizes
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.ChatMember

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
fun ChatThreadScreen(
    conversationId: String,
    onOpenCalls: () -> Unit = {},
    onOpenContactInfo: () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: ChatThreadViewModel = viewModel(
        key = "chat_thread_$conversationId",
        factory = ChatThreadViewModel.Factory(context, conversationId),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recording by viewModel.recording.collectAsStateWithLifecycle()
    val playingKey by viewModel.playingKey.collectAsStateWithLifecycle()
    val forwardTargets by viewModel.forwardTargets.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    // The one thing the app never had a door for: choosing a picture. The bubble already draws one
    // and the view model already sends one, so this is the missing entrance, not new capability.
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    // The name carries the real extension, because the type of the message is
                    // decided from it: a video named .jpg would be sent as an image.
                    val name = queryName(context, uri) ?: ("media-" + System.currentTimeMillis() + ".jpg")
                    viewModel.sendImage(bytes, fileName = name)
                }
            }
        }
    }
    // §32: the "+" opens the attachment sheet, and the sheet's gallery cell is what launches the
    // picker. The state lives here because the picker does.
    var attachmentsOpen by remember { mutableStateOf(false) }
    if (attachmentsOpen) {
        com.ramadanplus.ui.chat.attachments.AttachmentSheet(
            onPickGallery = {
                attachmentsOpen = false
                pickImage.launch("*/*")
            },
            onOpenStickers = { attachmentsOpen = false },
            onDismiss = { attachmentsOpen = false },
        )
    }
    ChatThreadContent(
        state = state,
        onDraftChange = viewModel::onDraftChange,
        onPickMention = viewModel::pickMention,
        onSend = viewModel::send,
        onRetry = viewModel::retry,
        onLoadOlder = viewModel::loadOlder,
        onReload = viewModel::reload,
        onLoadMedia = viewModel::loadMedia,
        onSearchOpen = viewModel::openSearch,
        onSearchClose = viewModel::closeSearch,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSearchSubmit = viewModel::submitSearch,
        onPickSticker = { sticker -> viewModel.sendSticker(context, sticker) },
        // §13: a video is a message too, so the picker offers both kinds.
        onPickImage = { attachmentsOpen = true },
        onDelete = viewModel::delete,
        onSendReply = viewModel::sendReply,
        onReact = viewModel::react,
        forwardTargets = forwardTargets,
        onLoadForwardTargets = viewModel::loadForwardTargets,
        onForward = viewModel::forward,
        onCancelForward = viewModel::cancelForward,
        onRecordToggle = viewModel::toggleRecording,
        recording = recording,
        playingKey = playingKey,
        onPlayVoice = viewModel::playVoice,
        voiceProgress = viewModel::voiceProgress,
        voiceSpeed = viewModel.voiceSpeed,
        onCycleVoiceSpeed = viewModel::cycleVoiceSpeed,
        onPin = viewModel::pin,
        onUnpin = viewModel::unpin,
        onOpenCalls = onOpenCalls,
        onOpenContactInfo = onOpenContactInfo,
        onSetStar = viewModel::setStar,
        onReportMessage = viewModel::reportMessage,
    )
}

/** The same screen without the view model, so it can be drawn from a fixed state. */
@Composable
fun ChatThreadContent(
    state: ChatThreadUiState,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onPickMention: (String) -> Unit = {},
    onRetry: (String) -> Unit,
    onLoadOlder: () -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
    onLoadMedia: suspend (String) -> DataResult<ByteArray> = {
        DataResult.Failure(DataError.NotConfigured("media"))
    },
    onSearchOpen: () -> Unit = {},
    onSearchClose: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onSearchSubmit: () -> Unit = {},
    onPickSticker: (String) -> Unit = {},
    onPickImage: () -> Unit = {},
    onDelete: (String) -> Unit = {},
    onSendReply: (String) -> Unit = {},
    onReact: (String, String) -> Unit = { _, _ -> },
    forwardTargets: List<ForwardTarget>? = null,
    onLoadForwardTargets: () -> Unit = {},
    onForward: (String, String) -> Unit = { _, _ -> },
    onCancelForward: () -> Unit = {},
    onRecordToggle: () -> Unit = {},
    recording: Boolean = false,
    playingKey: String? = null,
    onPlayVoice: (ChatBubble) -> Unit = {},
    /** Where the note being heard has reached, read while it plays. */
    voiceProgress: () -> Float = { 0f },
    voiceSpeed: Float = 1f,
    onCycleVoiceSpeed: () -> Unit = {},
    onPin: (String) -> Unit = {},
    onUnpin: (String) -> Unit = {},
    onOpenCalls: () -> Unit = {},
    onOpenContactInfo: () -> Unit = {},
    onSetStar: (String, Boolean) -> Unit = { _, _ -> },
    onReportMessage: (String, String, String) -> Unit = { _, _, _ -> },
) {
    // §18: the wall paper the conversation is drawn on. It is read once from the store and kept in
    // state, so a choice redraws the thread without a trip through the view model.
    val context = LocalContext.current
    val viewOnceLedger = remember(context) { ViewOnceLedger.of(context) }
    val storedWallpaper = rememberChatWallpaper()
    var wallpaper by remember { mutableStateOf(storedWallpaper) }
    var wallpaperSheet by remember { mutableStateOf(false) }
    var headerMenu by remember { mutableStateOf(false) }
    var stickersOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ChatBubble?>(null) }
    var actionFor by remember { mutableStateOf<ChatBubble?>(null) }
    var pendingForwardText by remember { mutableStateOf<String?>(null) }
    var replyingTo by remember { mutableStateOf<ChatBubble?>(null) }
    // §3.1's jump chip needs the list, and the list is drawn below: one state, held here so the chip
    // and the thread scroll the same list rather than two that agree by luck.
    val bubbleList = rememberLazyListState()
    val contentScope = rememberCoroutineScope()
    // The bubbles are newest first, so the earliest message that names the reader is the last one
    // that does. That is where the chip scrolls: the first mention they have not read past.
    val earliestMention = remember(state.bubbles) {
        state.bubbles.indexOfLast { it.mentionsMe }.takeIf { it >= 0 }
    }
    val clipboard = LocalClipboardManager.current
    Column(
        modifier = modifier.fillMaxSize().testTag("screen_chat_thread"),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        // §4: the header is not a bar - the conversation's own wall paper shows through, and the
        // controls float on it as glass circles. The back control, the picture and the name sit at
        // the leading edge; the search and the older-messages control are 38dp circles at the
        // trailing one. There is no call capsule because this app has no calls: drawing two circles
        // that open nothing would be the half-built look he is complaining about.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ChatSurface.headerHeight)
                .padding(horizontal = ChatSurface.headerInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassCircle(diameter = ChatSurface.headerGlassCircle, tag = "chat_back") {
                Text("›", style = TextStyle(fontSize = 20.sp), color = chatColors().primaryText)
            }
            Spacer(Modifier.width(ChatSurface.composerGapCamera))
            ChatAvatar(
                title = state.title.ifBlank { ChatFormat.UNKNOWN_TITLE },
                conversationId = state.conversationId,
                avatarUrl = null,
                size = ChatSurface.headerAvatar,
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = ChatSurface.composerGapCamera)) {
                Text(
                    text = state.title.ifBlank { ChatFormat.UNKNOWN_TITLE },
                    style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    color = chatColors().primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (state.peerTyping) ChatFormat.TYPING else "",
                    style = TextStyle(fontSize = ChatSurface.headerSubtitle),
                    color = chatColors().secondaryText,
                    maxLines = 1,
                )
            }
            // §4: the call capsule. Main ruled on 13 Dec that it is drawn as part of the shell and
            // left inert until the call feature lands, because the reference header has one and a
            // missing capsule is the half-built look. It opens nothing yet and says so here.
            Spacer(Modifier.width(ChatSurface.composerGapCamera))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(ChatSurface.headerCallHeight)
                    .width(ChatSurface.headerCallWidth)
                    .background(
                        color = chatColors().primaryText.copy(alpha = if (isSystemInDarkTheme()) 0.10f else 0.72f),
                        shape = RoundedCornerShape(ChatSurface.headerCallHeight / 2),
                    )
                    .clickable(onClick = onOpenCalls)
                    .testTag("chat_header_call"),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Outlined.Phone,
                        contentDescription = null,
                        tint = chatColors().primaryText,
                        modifier = Modifier.size(ChatSurface.headerCallGlyph),
                    )
                }
                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Outlined.Videocam,
                        contentDescription = null,
                        tint = chatColors().primaryText,
                        modifier = Modifier.size(ChatSurface.headerCallGlyph),
                    )
                }
            }
            Spacer(Modifier.width(ChatSurface.composerGapPlus))
            GlassCircle(
                diameter = ChatSurface.headerGlassCircle,
                tag = "chat_search_toggle",
                onClick = if (state.search.open) onSearchClose else onSearchOpen,
            ) {
                Text(
                    text = if (state.search.open) "✕" else "⌕",
                    style = TextStyle(fontSize = 17.sp),
                    color = chatColors().primaryText,
                )
            }
            Spacer(Modifier.width(ChatSurface.composerGapPlus))
            Box {
                GlassCircle(
                    diameter = ChatSurface.headerGlassCircle,
                    tag = "chat_header_more",
                    onClick = { headerMenu = true },
                ) {
                    Text("⋮", style = TextStyle(fontSize = 17.sp), color = chatColors().primaryText)
                }
                DropdownMenu(expanded = headerMenu, onDismissRequest = { headerMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("خلفية المحادثة", style = TextStyle(fontSize = 15.sp)) },
                        onClick = {
                            headerMenu = false
                            wallpaperSheet = true
                        },
                        modifier = Modifier.testTag("chat_menu_wallpaper"),
                    )
                }
            }
            if (state.hasOlder) {
                Spacer(Modifier.width(ChatSurface.composerGapPlus))
                GlassCircle(
                    diameter = ChatSurface.headerGlassCircle,
                    tag = "chat_load_older",
                    onClick = { if (!state.loadingOlder) onLoadOlder() },
                ) {
                    Text("↑", style = TextStyle(fontSize = 17.sp), color = chatColors().primaryText)
                }
            }
        }

        if (state.peerTyping) {
            Text(
                text = ChatFormat.TYPING,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.screen).testTag("chat_typing"),
            )
        }

        // The banner sits above the thread and reads the live pins the conversation carried. It
        // draws the message itself, not a copy of it: an unpinned or expired pin simply is not here.
        state.topPin?.let { pin ->
            PinBanner(
                text = ChatFormat.preview(pin.message),
                sender = pin.message.senderName,
                canUnpin = state.canPin && !state.pinBusy,
                onUnpin = { onUnpin(pin.message.id) },
                tag = "chat_pin_banner",
            )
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

            state.search.open -> SearchPanel(
                state = state.search,
                onQueryChange = onSearchQueryChange,
                onSubmit = onSearchSubmit,
                onClose = onSearchClose,
            )

            state.isEmpty -> Column(modifier = Modifier.padding(horizontal = Space.screen)) {
                ChatMessageBlock(
                    title = ChatFormat.EMPTY_THREAD_TITLE,
                    body = ChatFormat.EMPTY_THREAD_BODY,
                    tag = "chat_thread_empty",
                )
            }

            else -> {
                // §1.4's played bars: the row needs to know how far the note has been heard, and the
                // player is not a state holder, so this reads it four times a second while one plays
                // and stops the moment it ends or the screen leaves.
                var heard by remember { mutableStateOf(0f) }
                LaunchedEffect(playingKey) {
                    heard = 0f
                    while (playingKey != null) {
                        heard = voiceProgress()
                        delay(250)
                    }
                }
                // Which bubble starts, continues and ends its run, worked out in the order a person
                // reads. The state is newest first and the list is drawn reversed, so the comparison
                // is over the reversed list: a run's first bubble is its oldest.
                val clusterPositions = remember(state.bubbles) {
                    val drawn = state.bubbles.filterNot { it.isSystem || it.systemLine != null }
                    com.ramadanplus.ui.chat.theme.BubbleCluster
                        .positions(drawn.reversed().map {
                            com.ramadanplus.ui.chat.theme.BubbleCluster.Entry(it.mine, it.sentAtMillis)
                        })
                        .let { positions -> drawn.reversed().mapIndexed { i, b -> b.key to positions[i] }.toMap() }
                }
                LazyColumn(
                // Newest first in the state, drawn from the bottom up, so the message a person
                // just sent or received is the one at the composer and no scroll is needed.
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(wallpaper.brush(isSystemInDarkTheme()))
                    .testTag("chat_bubbles"),
                state = bubbleList,
                reverseLayout = true,
                contentPadding = PaddingValues(
                    horizontal = ChatSurface.bubbleEdge,
                    vertical = Space.xs,
                ),
                verticalArrangement = Arrangement.spacedBy(ChatSurface.gapSameSender),
            ) {
                itemsIndexed(state.bubbles, key = { _, bubble -> bubble.key }) { index, bubble ->
                    // The doc's two gaps: 2 inside one person's run, 8 when the sender changes.
                    val previous = state.bubbles.getOrNull(index - 1)
                    val extra = if (previous != null && previous.senderName != bubble.senderName) {
                        ChatSurface.gapOtherSender - ChatSurface.gapSameSender
                    } else {
                        0.dp
                    }
                    Column(modifier = Modifier.padding(top = extra)) {
                        ChatBubbleRow(
                            bubble = bubble,
                            position = clusterPositions[bubble.key]
                                ?: com.ramadanplus.ui.chat.theme.BubbleRadii.Position.SINGLE,
                            voiceProgress = if (playingKey == bubble.key) heard else 0f,
                            voiceSpeed = voiceSpeed,
                            onCycleVoiceSpeed = onCycleVoiceSpeed,
                            onRetry = onRetry,
                            onLoadMedia = onLoadMedia,
                            playing = playingKey == bubble.key,
                            onPlayVoice = onPlayVoice,
                            onDeleteRequest = { bubble -> actionFor = bubble },
                        )
                    }
                }
                }
            }
        }

        if (!state.search.open) {
            // §13: the panel draws nothing unless it was asked for, unlike the old row of buttons.
            if (stickersOpen) {
                StickerSheetPanel(onPick = onPickSticker, onClose = { stickersOpen = false })
            }
            replyingTo?.let { quoted ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.screen)
                        .testTag("chat_reply_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuotedLine(
                        sender = if (quoted.mine) ChatFormat.YOU else quoted.senderName,
                        text = quoted.body,
                        mine = false,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { replyingTo = null },
                        modifier = Modifier.testTag("chat_reply_cancel"),
                    ) { Text("إلغاء") }
                }
            }
            // §3.1's jump chip: 36dp tall, 18dp radius, a hairline of the accent, at the RTL end above
            // the composer. It appears only when the thread holds a message that names the reader, and
            // it goes to the earliest of them, which is the one they have to read first.
            earliestMention?.let { index ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.screen),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, chatColors().action),
                        modifier = Modifier
                            .height(36.dp)
                            .clickable {
                                contentScope.launch { bubbleList.animateScrollToItem(index) }
                            }
                            .testTag("chat_mention_jump"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = Space.s)) {
                            Text(
                                text = ChatFormat.MENTION_JUMP,
                                style = MaterialTheme.typography.labelMedium,
                                color = chatColors().primaryText,
                            )
                        }
                    }
                }
            }
            Composer(
                state = state,
                onDraftChange = onDraftChange,
                onPickMention = onPickMention,
                onSend = {
                    val target = replyingTo
                    if (target != null) {
                        onSendReply(target.key)
                        replyingTo = null
                    } else {
                        onSend()
                    }
                },
                onPickImage = onPickImage,
                onRecordToggle = onRecordToggle,
                recording = recording,
                stickersOpen = stickersOpen,
                onToggleStickers = { stickersOpen = !stickersOpen },
            )
        }
        if (wallpaperSheet) {
            ChatWallpaperSheet(
                current = wallpaper,
                onPick = { choice ->
                    wallpaper = choice
                    ChatWallpaperStore(context).save(choice)
                    wallpaperSheet = false
                },
                onDismiss = { wallpaperSheet = false },
            )
        }
        actionFor?.let { bubble ->
            // §17: the strip and the menu open together, drawn over the conversation with the
            // pressed message still readable. It replaced the plain dialog this screen used to
            // open; the actions and their tags are the same ones, so nothing else moved.
            MessageActionSheet(
                bubble = bubble,
                canPin = state.canPin,
                pinned = state.pins.any { it.message.id == bubble.key },
                onReact = { key, emoji ->
                    onReact(key, emoji)
                    actionFor = null
                },
                onReply = { target ->
                    replyingTo = target
                    actionFor = null
                },
                onForward = { target ->
                    pendingForwardText = target.body
                    onLoadForwardTargets()
                    actionFor = null
                },
                onCopy = { target ->
                    clipboard.setText(AnnotatedString(target.body))
                    actionFor = null
                },
                onPin = { target ->
                    onPin(target.key)
                    actionFor = null
                },
                onUnpin = { target ->
                    onUnpin(target.key)
                    actionFor = null
                },
                onDelete = { target ->
                    pendingDelete = target
                    actionFor = null
                },
                onStar = { target ->
                    onSetStar(target.key, !target.starred)
                    actionFor = null
                },
                onReport = { target, reason ->
                    onReportMessage(target.key, target.senderId, reason)
                    actionFor = null
                },
                onDismiss = { actionFor = null },
            )
        }
        forwardTargets?.let { targets ->
            AlertDialog(
                onDismissRequest = onCancelForward,
                title = { Text("تحويل إلى") },
                text = {
                    Column {
                        if (targets.isEmpty()) {
                            Text(
                                text = "مفيش محادثة تانية تتحول لها لسه.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.testTag("chat_forward_empty"),
                            )
                        }
                        for (target in targets) {
                            TextButton(
                                onClick = {
                                    onForward(pendingForwardText ?: "", target.conversationId)
                                    pendingForwardText = null
                                },
                                modifier = Modifier.testTag("chat_forward_to_" + target.conversationId),
                            ) { Text(target.title) }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(
                        onClick = {
                            pendingForwardText = null
                            onCancelForward()
                        },
                        modifier = Modifier.testTag("chat_forward_cancel"),
                    ) { Text("إلغاء") }
                },
            )
        }
        pendingDelete?.let { bubble ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text("تحذف الرسالة؟") },
                text = { Text("هتتحذف عندك وعند الطرف التاني، ومش هينفع ترجعها.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDelete(bubble.key)
                            pendingDelete = null
                        },
                        modifier = Modifier.testTag("chat_delete_confirm"),
                    ) { Text("حذف", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { pendingDelete = null },
                        modifier = Modifier.testTag("chat_delete_cancel"),
                    ) { Text("إلغاء") }
                },
            )
        }
    }
}

@Composable
private fun SearchPanel(
    state: ChatSearchUiState,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Space.screen).testTag("chat_search_panel")) {
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            placeholder = { Text(ChatFormat.SEARCH_HINT) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("chat_search_field"),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onSubmit, modifier = Modifier.testTag("chat_search_submit")) {
                Text(ChatFormat.SEARCH)
            }
            TextButton(onClick = onClose, modifier = Modifier.testTag("chat_search_close")) {
                Text(ChatFormat.SEARCH_CLOSE)
            }
        }
        when {
            state.loading -> ChatLoadingBlock("chat_search_loading")
            state.error != null -> Text(
                text = ChatFormat.loadErrorLabel(state.error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("chat_search_error"),
            )
            // A bare "لا نتائج" leaves the person with nothing to do next. Both states are the
            // app's own card, with the title saying what happened and the second line saying what
            // to try instead - the same treatment the empty thread already gets.
            state.needsMoreCharacters -> ChatMessageBlock(
                title = ChatFormat.SEARCH_TOO_SHORT,
                body = ChatFormat.SEARCH_TOO_SHORT_HINT,
                tag = "chat_search_too_short",
            )
            state.isEmpty -> ChatMessageBlock(
                title = ChatFormat.SEARCH_EMPTY,
                body = ChatFormat.SEARCH_EMPTY_HINT,
                tag = "chat_search_empty",
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().testTag("chat_search_hits"),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                items(state.hits, key = { it.messageId }) { hit ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = bubbleShape(mine = false),
                        modifier = Modifier.fillMaxWidth().testTag("chat_search_hit_${hit.messageId}"),
                    ) {
                        Column(modifier = Modifier.padding(Space.s)) {
                            Text(
                                text = hit.senderName + " · " + hit.timeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = buildAnnotatedString {
                                    var cursor = 0
                                    for (range in hit.ranges) {
                                        if (range.first > cursor) append(hit.text.substring(cursor, range.first))
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                            append(hit.text.substring(range.first, range.last + 1))
                                        }
                                        cursor = range.last + 1
                                    }
                                    if (cursor < hit.text.length) append(hit.text.substring(cursor))
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The line a reply carries: a thin accent bar on the leading edge (the right, in Arabic), the name
 * of whoever wrote the quoted message above it in the small accent, and the quoted text clipped to
 * two lines. Same drawing in both themes, because the colours come from the theme's own accent.
 */
@Composable
private fun QuotedLine(sender: String, text: String, mine: Boolean, modifier: Modifier = Modifier) {
    // §14 X7: the quote is the conversation's own text colour, not the app's gold. In the day theme
    // it is based on the ink #111B21, because #667781 on the bubble measures 4.19:1 and a quote has
    // to be read, not guessed at.
    val chat = chatColors()
    val accent = if (isSystemInDarkTheme()) chat.primaryText else Color(0xFF111B21)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = Space.xxs)
            .clip(RoundedCornerShape(Space.xxs))
            .background(accent.copy(alpha = if (mine) 0.12f else 0.08f))
            .testTag("chat_quote"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // RTL: the bar sits on the right edge, which is where the eye starts.
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(34.dp)
                .background(accent),
        )
        Column(modifier = Modifier.padding(start = Space.xs, end = Space.xs, top = Space.xxs, bottom = Space.xxs)) {
            Text(
                text = sender,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * §3: a bubble is at most 80% of the conversation's width. Read from the window rather than fixed,
 * because the doc's number is a fraction and a fixed dp would be right on one phone only.
 */
@Composable
private fun bubbleMaxWidth(): Dp =
    (LocalConfiguration.current.screenWidthDp * ChatSurface.bubbleMaxWidthFraction).dp

@OptIn(ExperimentalFoundationApi::class)
/**
 * A greeting card in the thread.
 *
 * The four designs live in the extras half; this draws the one the message names, in the palette the
 * app already uses for a card - a warm ground, a gold rule, the design's title above the line the
 * sender wrote. A message whose design this build does not know still draws the title and the line:
 * the words are what the sender wrote even when the picture is missing.
 */
@Composable
internal fun ChatCardBubble(bubble: ChatBubble) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceVariant)
            .border(1.dp, colors.primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(horizontal = Space.m, vertical = Space.s),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "بطاقة تهنئة",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
        )
        bubble.cardTitle?.let { title ->
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary,
                modifier = Modifier.padding(top = Space.xxs).testTag("chat_card_title_${bubble.key}"),
            )
        }
        if (bubble.body.isNotBlank()) {
            Text(
                text = bubble.body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface,
                modifier = Modifier.padding(top = Space.xxs).testTag("chat_card_line_${bubble.key}"),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBubbleRow(
    bubble: ChatBubble,
    position: com.ramadanplus.ui.chat.theme.BubbleRadii.Position,
    voiceProgress: Float = 0f,
    voiceSpeed: Float = 1f,
    onCycleVoiceSpeed: () -> Unit = {},
    onRetry: (String) -> Unit,
    onLoadMedia: suspend (String) -> DataResult<ByteArray>,
    playing: Boolean,
    onPlayVoice: (ChatBubble) -> Unit,
    onDeleteRequest: (ChatBubble) -> Unit,
) {
    // A system message is a line about the group, not somebody talking: no sender, no bubble, and
    // nothing a person can reply to, react to or delete. One whose kind this build does not know
    // draws nothing at all.
    bubble.systemLine?.let { line ->
        Text(
            text = line,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
                .padding(vertical = Space.xs)
                .testTag("chat_system_${bubble.key}"),
        )
        return
    }
    if (bubble.isSystem) return

    val colors = MaterialTheme.colorScheme
    // The chat's own two bubble colours, from the skin's palette, not the app's card colours: a
    // conversation is the one surface that is not a card.
    val chat = chatColors()
    val container = when {
        bubble.state == ChatBubbleState.Failed -> colors.errorContainer
        bubble.mine -> chat.outgoing
        else -> chat.incoming
    }
    val content = when {
        bubble.state == ChatBubbleState.Failed -> colors.onErrorContainer
        else -> chat.primaryText
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (bubble.mine) Arrangement.End else Arrangement.Start,
    ) {
        // A greeting card is drawn as a card, not as a line that says a card arrived.
        if (bubble.isCard) {
            Column(modifier = Modifier.widthIn(max = 300.dp).testTag("chat_card_${bubble.key}")) {
                ChatCardBubble(bubble = bubble)
                BubbleFooter(bubble = bubble, onRetry = onRetry)
            }
            return@Row
        }
        // A sticker is the picture itself, with nothing drawn around it.
        if (bubble.isSticker) {
            Column(modifier = Modifier.widthIn(max = 320.dp).testTag("chat_bubble_${bubble.key}")) {
                ChatPicture(bubble = bubble, load = onLoadMedia)
                BubbleFooter(bubble = bubble, onRetry = onRetry)
            }
            return@Row
        }
        Surface(
            color = container,
            contentColor = content,
            shape = bubbleShape(bubble.mine, position),
            // Long press is where a person expects the actions on their own message. Today it holds
            // one action - delete for both sides - and the rest of the menu comes with the next step.
            // No stroke in either theme: the doc's bubble is a fill and a tail, and the outline the
            // incoming bubble used to carry was the app's old card edge surviving on one side only.
            border = null,
            modifier = Modifier
                .widthIn(max = bubbleMaxWidth())
                .testTag("chat_bubble_${bubble.key}")
                .combinedClickable(
                    enabled = bubble.mine && bubble.clientId == null && !bubble.deleted,
                    onClick = {},
                    onLongClick = { onDeleteRequest(bubble) },
                ),
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = ChatSurface.bubblePadH,
                    vertical = ChatSurface.bubblePadV,
                ),
            ) {
                if (bubble.hasQuote) {
                    QuotedLine(
                        sender = bubble.quotedSender ?: "",
                        text = bubble.quotedText ?: "",
                        mine = bubble.mine,
                    )
                }
                if (bubble.hasReactions) {
                    Row(
                        modifier = Modifier.padding(top = Space.xxs).testTag("chat_reactions_${bubble.key}"),
                        horizontalArrangement = Arrangement.spacedBy(Space.xxs),
                    ) {
                        for (reaction in bubble.reactions) {
                            Text(
                                text = reaction.emoji + " " + com.ramadanplus.ui.calendar.ArabicDigits.of(reaction.count.toLong()),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (reaction.mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (!bubble.mine && (bubble.senderDeleted || bubble.senderName.isNotBlank())) {
                    Text(
                        text = if (bubble.senderDeleted) ChatFormat.DELETED_ACCOUNT else bubble.senderName,
                        modifier = if (bubble.senderDeleted) Modifier.testTag("chat_deleted_sender_${bubble.key}") else Modifier,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                // §13: the spec is worked out once for this bubble, with the app's own view-once
                // ledger, so the 14-day expiry accumulates instead of resetting on every open.
                val bubbleContext = LocalContext.current
                val mediaSpec = ChatMediaSpec.of(
                    bubble = bubble,
                    ledger = ViewOnceLedger.of(bubbleContext),
                    nowMillis = System.currentTimeMillis(),
                    server = bubble.viewOnce,
                )
                when {
                    bubble.deleted -> Text(
                        text = ChatFormat.DELETED_MESSAGE,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = colors.onSurfaceVariant,
                    )

                    // §13: every media kind draws through one bubble - image, sticker, video and
                    // view-once - so a new kind is a line in the worker's catalogue, not a branch.
                    mediaSpec != null -> ChatMediaBubble(
                        spec = mediaSpec,
                        load = onLoadMedia,
                    )

                    bubble.hasPicture -> Column {
                        ChatPicture(bubble = bubble, load = onLoadMedia)
                        if (bubble.body.isNotBlank()) {
                            Text(
                                text = bubble.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = content,
                                modifier = Modifier.padding(top = Space.xxs),
                            )
                        }
                    }

                    bubble.isVoice -> ChatVoice(
                        bubble = bubble,
                        playing = playing,
                        progress = voiceProgress,
                        speed = voiceSpeed,
                        onCycleSpeed = onCycleVoiceSpeed,
                        enabled = bubble.mediaUrl != null || bubble.localBytes != null,
                        onToggle = { onPlayVoice(bubble) },
                    )

                    else -> MentionBody(bubble = bubble, color = content)
                }
                BubbleFooter(bubble = bubble, onRetry = onRetry)
            }
        }
    }
}

/** The file's own name from the content resolver, so the send path can tell a video from a picture. */
private fun queryName(context: android.content.Context, uri: android.net.Uri): String? {
    val projection = arrayOf(android.provider.OpenableColumns.DISPLAY_NAME)
    return runCatching {
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}

/** One pinned message, with the control to take it down for whoever may. */
@Composable
private fun PinBanner(
    text: String,
    sender: String,
    canUnpin: Boolean,
    onUnpin: () -> Unit,
    tag: String,
) {
    RamadanCard(modifier = Modifier.fillMaxWidth().padding(horizontal = Space.screen).testTag(tag)) {
        Text(
            text = "مثبتة · " + sender,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Space.xxs),
        )
        if (canUnpin) {
            TextButton(
                onClick = onUnpin,
                modifier = Modifier.testTag("chat_pin_unpin"),
            ) { Text("إلغاء التثبيت", style = MaterialTheme.typography.labelSmall) }
        }
    }
}

@Composable
private fun Composer(
    state: ChatThreadUiState,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onPickImage: () -> Unit,
    onRecordToggle: () -> Unit,
    recording: Boolean,
    stickersOpen: Boolean = false,
    onToggleStickers: () -> Unit = {},
    onPickMention: (String) -> Unit = {},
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
        if (state.mentionPickerOpen) {
            MentionPicker(state = state, onPick = onPickMention)
        }
        // Locked by the server, not by this screen: the line says why, and every control that would
        // send something is off. Reading stays as it was.
        state.composerLockLine?.let { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Space.xs).testTag("chat_composer_locked"),
            )
        }
        ChatComposerRow(
            state = state,
            onDraftChange = onDraftChange,
            onSend = onSend,
            onPickImage = onPickImage,
            onRecordToggle = onRecordToggle,
            recording = recording,
            stickersOpen = stickersOpen,
            onToggleStickers = onToggleStickers,
        )
        if (recording) {
            Text(
                text = ChatFormat.RECORDING,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = Space.xxs).testTag("chat_recording"),
            )
        }
    }
}

/**
 * The @ list, above the composer.
 *
 * It draws the group's own members, narrowed by what has been typed after the @. Each row is the
 * member's picture and name, and tapping it writes the name into the message and keeps the id.
 * A name that matches nobody says so instead of leaving an empty box: a list that shows nothing
 * when somebody is typing reads as a list that is broken.
 */
@Composable
private fun MentionPicker(state: ChatThreadUiState, onPick: (String) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(Space.s),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Space.xs)
            .testTag("chat_mention_picker"),
    ) {
        Column(modifier = Modifier.padding(vertical = Space.xxs)) {
            Text(
                text = ChatFormat.MENTION_TITLE,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.s, vertical = Space.xxs),
            )
            if (state.mentionChoicesEmpty) {
                Text(
                    text = ChatFormat.MENTION_EMPTY,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = Space.s, vertical = Space.xs)
                        .testTag("chat_mention_empty"),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp).testTag("chat_mention_list")) {
                    items(state.mentionChoices, key = { it.userId }) { member ->
                        MentionRow(member = member, onPick = onPick)
                    }
                }
            }
        }
    }
}

@Composable
private fun MentionRow(member: ChatMember, onPick: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPick(member.userId) }
            .padding(horizontal = Space.s, vertical = Space.xs)
            .testTag("chat_mention_row_${member.userId}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MentionAvatar(member)
        Text(
            text = member.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = Space.xs),
        )
    }
}

/** The member's picture, with their initials underneath so the disc is never empty. */
@Composable
private fun MentionAvatar(member: ChatMember) {
    Box(
        modifier = Modifier
            .size(Sizes.medallion)
            .clip(CircleShape)
            .background(GoldSoft)
            .testTag("chat_mention_avatar_${member.userId}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = ChatFormat.initials(member.name),
            style = MaterialTheme.typography.labelLarge,
            color = InkPrimary,
            maxLines = 1,
        )
        if (member.avatarUrl != null) {
            AsyncImage(
                model = member.avatarUrl,
                // The name is in the row already; the picture adds nothing a screen reader needs twice.
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/**
 * A message body with its mentions marked.
 *
 * A mention is drawn in the theme's accent with the member's current name, and a mention that names
 * the reader also carries a tint behind it, so "this one is for you" is visible without reading the
 * whole message. Both colours come from the theme, so both themes look right.
 */
@Composable
private fun MentionBody(bubble: ChatBubble, color: Color, modifier: Modifier = Modifier) {
    val spans = remember(bubble.key, bubble.body, bubble.mentions) {
        ChatMentions.spans(bubble.body, bubble.mentions)
    }
    if (spans.isEmpty()) {
        Text(
            text = bubble.body,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            modifier = modifier,
        )
        return
    }
    val accent = MaterialTheme.colorScheme.primary
    Text(
        text = buildAnnotatedString {
            var cursor = 0
            for (span in spans) {
                if (span.start > cursor) append(bubble.body.substring(cursor, span.start))
                withStyle(
                    SpanStyle(
                        color = accent,
                        fontWeight = FontWeight.Medium,
                        background = if (span.isMe) accent.copy(alpha = 0.16f) else Color.Transparent,
                    ),
                ) {
                    // The name the server has today, not the one in the text: a member who renamed
                    // themselves is drawn with their new name even in a message sent before it.
                    append(span.label)
                }
                cursor = span.end
            }
            if (cursor < bubble.body.length) append(bubble.body.substring(cursor))
        },
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = modifier.testTag("chat_mention_body_${bubble.key}"),
    )
}
