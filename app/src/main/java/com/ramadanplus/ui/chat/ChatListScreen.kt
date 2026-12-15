package com.ramadanplus.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.ui.nav.AppDeps
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.CreamLine
import com.ramadanplus.core.design.GoldSoft
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.InkPrimary
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.Sizes
import com.ramadanplus.core.design.Space
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.LaunchedEffect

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
    onOpenNotifications: () -> Unit = {},
    onOpenCommunities: () -> Unit = {},
    onOpenInvites: () -> Unit = {},
    onOpenNewContact: () -> Unit = {},
    onOpenContacts: (() -> Unit)? = null,
    onWhatsAppPaper: Boolean = false,
) {
    val context = LocalContext.current
    val viewModel: ChatListViewModel = viewModel(factory = ChatListViewModel.Factory(context))
    val state by viewModel.state.collectAsStateWithLifecycle()
    // A reconnect re-reads the list by itself: the person is looking at a screen that went stale the
    // moment the connection dropped, and asking them to pull to refresh after every tunnel is the
    // thing this layer exists to avoid. Registered under a name so forty visits to this screen leave
    // one entry, not forty.
    val sync = remember(context) { AppDeps.sync(context) }
    LaunchedEffect(sync, viewModel) {
        sync.registerRefresh("chat-list") { viewModel.refresh() }
    }
    val archived by viewModel.archived.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    ChatListContent(
        state = state,
        search = search,
        onOpenNotifications = onOpenNotifications,
        onOpenCommunities = onOpenCommunities,
        onOpenInvites = onOpenInvites,
        onOpenNewContact = onOpenNewContact,
        onOpenContacts = onOpenContacts,
        onWhatsAppPaper = onWhatsAppPaper,
        onSearchAll = viewModel::searchAll,
        onSearchMore = viewModel::searchMore,
        onClearSearch = viewModel::clearSearch,
        onOpenThread = onOpenThread,
        onRetry = viewModel::refresh,
        onOpenFriends = onOpenFriends,
        archived = archived,
        onToggleArchived = viewModel::toggleArchived,
        onMute = { id, on -> viewModel.setSettings(id, muted = on) },
        onArchive = { id, on -> viewModel.setSettings(id, archived = on) },
        onPin = { id, on -> viewModel.setSettings(id, pinned = on) },
        onMarkUnread = viewModel::markUnread,
        onDelete = viewModel::delete,
    )
}

/**
 * The chat list's filters (spec §2.2).
 *
 * Three, not five. المفضلة and حلقات are in the spec, and neither has anything behind it in this
 * build: a conversation has no favourite flag, and there is no circle object at all. A chip that
 * narrows to an empty list on every phone is a control that does nothing, so they are left out
 * rather than drawn as decoration. When either exists in the data, its chip is one line here.
 */
enum class ChatListFilter(val labelAr: String, val tag: String) {
    All("الكل", "chat_filter_all"),
    Unread("غير مقروءة", "chat_filter_unread"),
    Groups("المجموعات", "chat_filter_groups"),
    ;

    fun accepts(row: ChatRow): Boolean = when (this) {
        All -> true
        Unread -> row.unreadCount > 0
        Groups -> row.isGroup
    }
}



/**
 * A chat row you can drag (spec §2.3): two detents each way, the action runs on release, and a drag
 * that stops short springs back and does nothing.
 *
 * The decision is [ChatSwipeGeometry]'s, which is tested on its own; this only moves the row and
 * paints the colour behind it. The row keeps its own click and long-press, because the drag only
 * takes over once the finger has moved horizontally.
 */
@Composable
private fun SwipeableChatRow(
    row: ChatRow,
    onOpenThread: (String) -> Unit,
    onLongPress: (() -> Unit)?,
    onAction: (ChatSwipeAction) -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val travel = remember(row.conversationId) { Animatable(0f) }
    val towardStart = ChatRowSwipe.first
    val towardEnd = ChatRowSwipe.second
    val action = ChatSwipeGeometry.actionFor(travel.value, towardStart, towardEnd)

    Box(modifier = Modifier.fillMaxWidth()) {
        if (action != ChatSwipeAction.None) {
            // The colour and the word say what will happen, so the release is never a surprise.
            val (tint, label, icon) = when (action) {
                ChatSwipeAction.Archive -> Triple(chatColors().secondaryText, "أرشفة", Icons.Outlined.Archive)
                ChatSwipeAction.Mute -> Triple(chatColors().tertiaryText, "كتم", Icons.Outlined.NotificationsOff)
                ChatSwipeAction.Unread -> Triple(chatColors().action, "غير مقروء", Icons.Outlined.MarkEmailUnread)
                ChatSwipeAction.Pin -> Triple(chatColors().secondaryText, "تثبيت", Icons.Outlined.PushPin)
                ChatSwipeAction.None -> Triple(chatColors().chrome, "", Icons.Outlined.Archive)
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(tint),
                contentAlignment = if (travel.value > 0f) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(travel.value.dp.roundToPx(), 0) }
                .pointerInput(row.conversationId) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val chosen = ChatSwipeGeometry.actionFor(travel.value, towardStart, towardEnd)
                            if (chosen != ChatSwipeAction.None) onAction(chosen)
                            scope.launch {
                                travel.animateTo(0f, tween(ChatSwipeGeometry.SNAP_BACK_MS))
                            }
                        },
                        onDragCancel = {
                            scope.launch { travel.animateTo(0f, tween(ChatSwipeGeometry.SNAP_BACK_MS)) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (travel.value + dragAmount / density.density)
                                .coerceIn(-ChatSwipeGeometry.MAX_TRAVEL, ChatSwipeGeometry.MAX_TRAVEL)
                            scope.launch { travel.snapTo(next) }
                        },
                    )
                },
        ) {
            ChatListRow(row = row, onOpenThread = onOpenThread, onLongPress = onLongPress)
        }
    }
}

/**
 * The filter chips, drawn to the spec's §2.2 numbers: a 32dp stadium, 11 inside, label 13 medium,
 * 6 apart. The selected one carries the accent border and tint; the rest are plain text on the bar's
 * own surface, which is the difference between "this is on" and "this is available".
 */
@Composable
private fun ChatFilterRow(selected: ChatListFilter, onSelect: (ChatListFilter) -> Unit) {
    val chat = chatColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Space.s, bottom = Space.xs)
            .testTag("chat_filters"),
        horizontalArrangement = Arrangement.spacedBy(ChatSurface.filterGap),
    ) {
        ChatListFilter.entries.forEach { option ->
            val on = option == selected
            Box(
                modifier = Modifier
                    .height(ChatSurface.filterHeight)
                    .clip(RoundedCornerShape(ChatSurface.filterRadius))
                    .background(if (on) chat.action.copy(alpha = 0.16f) else Color.Transparent)
                    .then(
                        if (on) {
                            Modifier.border(
                                width = ChatSurface.filterBorder,
                                color = chat.action,
                                shape = RoundedCornerShape(ChatSurface.filterRadius),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(option) }
                    .padding(horizontal = ChatSurface.filterPad)
                    .testTag(option.tag),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option.labelAr,
                    style = TextStyle(fontSize = ChatSurface.filterLabel, fontWeight = FontWeight.Medium),
                    color = if (on) chat.action else ChatSurface.tabInactive,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The same screen without the view model, so it can be drawn from a fixed state. */
@Composable
fun ChatListContent(
    state: ChatListUiState,
    search: ChatAllSearchUiState = ChatAllSearchUiState.Idle,
    onSearchAll: (String) -> Unit = {},
    onSearchMore: () -> Unit = {},
    onClearSearch: () -> Unit = {},
    onOpenThread: (conversationId: String) -> Unit,
    onRetry: () -> Unit,
    onOpenFriends: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenCommunities: () -> Unit = {},
    onOpenInvites: () -> Unit = {},
    onOpenNewContact: () -> Unit = {},
    /**
     * The green door to a new chat: his words, «خانة خضراء أقدر أخش منها على جهات اتصالي وأختار
     * الرقم اللي أنا عايزه». It opens the contacts directory, and a person there opens their chat.
     * Null keeps the screen usable where there is nothing to open.
     */
    onOpenContacts: (() -> Unit)? = null,
    /** True when this list is drawn on the messaging mode's own paper, which has its own greys. */
    onWhatsAppPaper: Boolean = false,
    modifier: Modifier = Modifier,
    archived: ChatListUiState? = null,
    onToggleArchived: () -> Unit = {},
    onMute: (String, Boolean) -> Unit = { _, _ -> },
    onArchive: (String, Boolean) -> Unit = { _, _ -> },
    onPin: (String, Boolean) -> Unit = { _, _ -> },
    onMarkUnread: (String) -> Unit = {},
    onDelete: (String) -> Unit = {},
) {
    var actionFor by remember { mutableStateOf<ChatRow?>(null) }
    var pendingDelete by remember { mutableStateOf<ChatRow?>(null) }
    var filter by remember { mutableStateOf(ChatListFilter.All) }
    // What the last swipe did, so it can be taken back (spec §2.3's undo). The id and the line,
    // because the strip has to name what it undid.
    var undo by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(undo) {
        if (undo != null) {
            kotlinx.coroutines.delay(4_500)
            undo = null
        }
    }
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = Space.screen).testTag("screen_chat_list"),
        verticalArrangement = Arrangement.spacedBy(Space.section),
    ) {
        // The list's one menu: the notifications screen (§19) and the wall paper (§18) both open
        // from here, so neither needs a control of its own on a screen that has no room for one.
        var menuOpen by remember { mutableStateOf(false) }
        var wallpaperOpen by remember { mutableStateOf(false) }
        var appearanceOpen by remember { mutableStateOf(false) }
        val storedWallpaper = rememberChatWallpaper()
        var wallpaper by remember { mutableStateOf(storedWallpaper) }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.screen),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The approved frame draws «المحادثات» alone and lets the list start right under it;
            // the sentence that used to sit here pushed the first conversation down the page.
            ScreenHeading(
                title = ChatFormat.LIST_TITLE,
                modifier = Modifier.weight(1f),
            )
            Box {
                Text(
                    text = "\u22EE",
                    style = TextStyle(fontSize = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clickable { menuOpen = true }
                        .padding(Space.xs)
                        .testTag("chat_list_menu"),
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("الإشعارات", style = TextStyle(fontSize = 15.sp)) },
                        onClick = {
                            menuOpen = false
                            onOpenNotifications()
                        },
                        modifier = Modifier.testTag("chat_list_notifications"),
                    )
                    DropdownMenuItem(
                        text = { Text("المجتمعات والقنوات", style = TextStyle(fontSize = 15.sp)) },
                        onClick = {
                            menuOpen = false
                            onOpenCommunities()
                        },
                        modifier = Modifier.testTag("chat_list_communities"),
                    )
                    DropdownMenuItem(
                        text = { Text("المظهر", style = TextStyle(fontSize = 15.sp)) },
                        onClick = {
                            menuOpen = false
                            appearanceOpen = true
                        },
                        modifier = Modifier.testTag("chat_list_appearance"),
                    )
                    DropdownMenuItem(
                        text = { Text("دعوة صاحب", style = TextStyle(fontSize = 15.sp)) },
                        onClick = {
                            menuOpen = false
                            onOpenInvites()
                        },
                        modifier = Modifier.testTag("chat_list_invites"),
                    )
                    DropdownMenuItem(
                        text = { Text("جهة اتصال جديدة", style = TextStyle(fontSize = 15.sp)) },
                        onClick = {
                            menuOpen = false
                            onOpenNewContact()
                        },
                        modifier = Modifier.testTag("chat_list_new_contact"),
                    )
                    DropdownMenuItem(
                        text = { Text("خلفية المحادثة", style = TextStyle(fontSize = 15.sp)) },
                        onClick = {
                            menuOpen = false
                            wallpaperOpen = true
                        },
                        modifier = Modifier.testTag("chat_list_wallpaper"),
                    )
                }
            }
        }
        val listContext = LocalContext.current
        if (appearanceOpen) {
            com.ramadanplus.ui.chat.theme.ChatAppearanceSheet(
                onDismiss = { appearanceOpen = false },
                onOpenWallpaper = {
                    appearanceOpen = false
                    wallpaperOpen = true
                },
            )
        }
        if (wallpaperOpen) {
            ChatWallpaperSheet(
                current = wallpaper,
                onPick = { choice ->
                    wallpaper = choice
                    ChatWallpaperStore(listContext).save(choice)
                    wallpaperOpen = false
                },
                onDismiss = { wallpaperOpen = false },
            )
        }

        // Searching every conversation, from the list. The server searches all of them in one call
        // and does the membership filtering itself, so there is no limit to disclose here.
        var query by remember { mutableStateOf("") }
        val searchPill = when {
            !onWhatsAppPaper -> MaterialTheme.colorScheme.surfaceVariant
            androidx.compose.foundation.isSystemInDarkTheme() -> Color(0xFF202C33)
            else -> Color(0xFFF0F2F5)
        }
        // The frame draws the search as a grey pill with the magnifier in it, not as a box with a
        // border: same field, same contract, the shape the design approved.
        TextField(
            value = query,
            onValueChange = { text ->
                query = text
                if (text.isBlank()) onClearSearch() else onSearchAll(text)
            },
            placeholder = { Text("بحث") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                // On the mode's paper the pill is the grey the reference draws, not the app's cream
                // line: a beige pill on a white page is the one thing that still read as "not
                // WhatsApp" in a device frame.
                focusedContainerColor = searchPill,
                unfocusedContainerColor = searchPill,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().testTag("chat_all_search_field"),
        )
        if (search !is ChatAllSearchUiState.Idle) {
            AllSearchResults(
                state = search,
                onOpenThread = onOpenThread,
                onLoadMore = onSearchMore,
                onClear = {
                    query = ""
                    onClearSearch()
                },
            )
            return@Column
        }

        if (state is ChatListUiState.Ready) {
            TextButton(
                onClick = onToggleArchived,
                modifier = Modifier.testTag("chat_archived_toggle"),
            ) {
                Text(if (archived == null) "المؤرشفة" else "إخفاء المؤرشفة")
            }
            // The section carries the same sealed state as the list, so a failure to read it says
            // so instead of printing the empty line: "there are none" is not "we could not ask".
            archived?.let { section ->
                Column(modifier = Modifier.testTag("chat_archived_section")) {
                    when (section) {
                        ChatListUiState.Loading -> ChatLoadingBlock("chat_archived_loading")
                        is ChatListUiState.Failed -> Text(
                            text = ChatFormat.loadErrorLabel(section.error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("chat_archived_error"),
                        )
                        ChatListUiState.Empty -> Text(
                            text = "مفيش محادثات مؤرشفة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("chat_archived_empty"),
                        )
                        is ChatListUiState.Ready -> for (row in section.rows) {
                            // The archived list keeps the plain row: restore and delete live in its
                            // own sheet, and a swipe over a list you are already tidying is one
                            // gesture too many.
                            ChatListRow(
                                row = row,
                                onOpenThread = onOpenThread,
                                onLongPress = { actionFor = row },
                            )
                            HairlineRule(
                                modifier = Modifier.padding(horizontal = Space.card),
                                color = CreamLine,
                            )
                        }
                    }
                }
            }
        }

        when (state) {
            ChatListUiState.Loading -> ChatLoadingBlock("chat_list_loading")

            // An empty list is a dead end unless it offers the one action that fills it. The body
            // already says conversations start from a friend or a group; this is the door to the
            // friend half of that sentence.
            // The empty list is the mode's landing screen, so it offers the green door he asked
            // for: «ابدأ محادثة» opens جهات الاتصال, a person there opens their chat. الأصدقاء is
            // no longer a bar slot, so it is the fallback only where the contacts door is absent.
            ChatListUiState.Empty -> if (onOpenContacts != null) {
                ChatMessageBlock(
                    title = ChatFormat.EMPTY_LIST_TITLE,
                    body = ChatFormat.EMPTY_LIST_BODY,
                    tag = "chat_list_empty",
                    actionLabel = "ابدأ محادثة",
                    onAction = onOpenContacts,
                    actionTag = "chat_list_start_chat",
                )
            } else {
                ChatMessageBlock(
                    title = ChatFormat.EMPTY_LIST_TITLE,
                    body = ChatFormat.EMPTY_LIST_BODY,
                    tag = "chat_list_empty",
                    actionLabel = "افتح الأصدقاء",
                    onAction = onOpenFriends,
                    actionTag = "chat_list_open_friends",
                )
            }

            is ChatListUiState.Failed -> ChatMessageBlock(
                title = ChatFormat.LIST_TITLE,
                body = ChatFormat.loadErrorLabel(state.error),
                tag = "chat_list_error",
                actionLabel = ChatFormat.RETRY,
                onAction = onRetry,
                actionTag = "chat_list_retry",
            )

            // One sheet with rules between the rows, the way the approved frame draws it: a card per
            // conversation made every row its own object and the list read as a stack of boxes.
            // §8: the rows are not a card. In the reference the conversations sit on the page and the
            // list ends where they end; a card that took the remaining height painted a white sheet
            // down to the bottom bar, which is the first thing anyone saw on the chat list.
            is ChatListUiState.Ready -> Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // A refused action is written here, above the rows it did not change, and it
                    // stays until the next successful action or reload replaces the state.
                    (state as? ChatListUiState.Ready)?.notice?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .padding(start = Space.card, end = Space.card, bottom = Space.xs)
                                .testTag("chat_list_notice"),
                        )
                    }
                ChatFilterRow(selected = filter, onSelect = { filter = it })
                val visible = state.rows.filter { filter.accepts(it) }
                if (visible.isEmpty()) {
                    // The spec's empty state for a filter: the line, and the way back to everything.
                    // It is drawn only when the list really is empty under this filter, so a
                    // conversation that exists is never hidden behind a stale chip.
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = Space.section),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "لا توجد محادثات هنا",
                            style = MaterialTheme.typography.bodyMedium,
                            color = chatColors().secondaryText,
                            modifier = Modifier.testTag("chat_filter_empty"),
                        )
                        TextButton(
                            onClick = { filter = ChatListFilter.All },
                            modifier = Modifier.testTag("chat_filter_show_all"),
                        ) { Text("عرض الكل") }
                    }
                }
                LazyColumn(
                    // The list takes the height that is left. Without the weight it measures as tall
                    // as its content inside a Column and runs under the bottom bar.
                    modifier = Modifier.fillMaxSize().weight(1f).testTag("chat_list_rows"),
                    contentPadding = PaddingValues(bottom = ChatSurface.listBottomClearance),
                ) {
                    itemsIndexed(visible, key = { _, row -> row.conversationId }) { index, row ->
                        SwipeableChatRow(
                            row = row,
                            onOpenThread = onOpenThread,
                            onLongPress = { actionFor = row },
                            onAction = { swiped ->
                                // The same calls the row's own action sheet makes, so a swipe and a
                                // long-press cannot disagree about what archiving means.
                                when (swiped) {
                                    ChatSwipeAction.Archive -> {
                                        onArchive(row.conversationId, true)
                                        undo = row.conversationId to "تمت أرشفة المحادثة"
                                    }
                                    ChatSwipeAction.Mute -> onMute(row.conversationId, true)
                                    ChatSwipeAction.Unread -> onMarkUnread(row.conversationId)
                                    ChatSwipeAction.Pin -> onPin(row.conversationId, true)
                                    ChatSwipeAction.None -> Unit
                                }
                            },
                        )
                        if (index != visible.lastIndex) {
                            HairlineRule(
                                modifier = Modifier.padding(horizontal = Space.card),
                                color = CreamLine,
                            )
                        }
                    }
                }
                // The undo strip: dark, 48 tall, 14 radius, naming what it undid. It sits under the
                // rows rather than over them, so it never blocks a tap on a conversation.
                undo?.let { (conversationId, message) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Space.xs)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(chatColors().primaryText)
                            .padding(horizontal = Space.m)
                            .testTag("chat_undo_strip"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = chatColors().chrome,
                            modifier = Modifier.weight(1f).testTag("chat_undo_message"),
                        )
                        TextButton(
                            onClick = {
                                onArchive(conversationId, false)
                                undo = null
                            },
                            modifier = Modifier.testTag("chat_undo"),
                        ) {
                            Text(
                                text = "تراجع",
                                style = MaterialTheme.typography.labelLarge,
                                color = chatColors().action,
                            )
                        }
                    }
                }
                }
            }
        }
        actionFor?.let { row ->
            AlertDialog(
                onDismissRequest = { actionFor = null },
                title = { Text(row.title) },
                text = {
                    Column {
                        TextButton(
                            onClick = { onMute(row.conversationId, !row.muted); actionFor = null },
                            modifier = Modifier.testTag("chat_row_action_mute"),
                        ) { Text(if (row.muted) "إلغاء الكتم" else "كتم") }
                        TextButton(
                            onClick = { onPin(row.conversationId, !row.pinned); actionFor = null },
                            modifier = Modifier.testTag("chat_row_action_pin"),
                        ) { Text(if (row.pinned) "إلغاء التثبيت" else "تثبيت") }
                        TextButton(
                            onClick = { onArchive(row.conversationId, !row.archived); actionFor = null },
                            modifier = Modifier.testTag("chat_row_action_archive"),
                        ) { Text(if (row.archived) "إلغاء الأرشفة" else "أرشفة") }
                        TextButton(
                            onClick = { onMarkUnread(row.conversationId); actionFor = null },
                            modifier = Modifier.testTag("chat_row_action_unread"),
                        ) { Text("تعليم كغير مقروء") }
                        TextButton(
                            onClick = { pendingDelete = row; actionFor = null },
                            modifier = Modifier.testTag("chat_row_action_delete"),
                        ) { Text("حذف المحادثة", color = MaterialTheme.colorScheme.error) }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(
                        onClick = { actionFor = null },
                        modifier = Modifier.testTag("chat_row_action_cancel"),
                    ) { Text("إغلاق") }
                },
            )
        }
        pendingDelete?.let { row ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text("تحذف المحادثة؟") },
                text = {
                    Text("هتختفي من عندك بس. الرسائل بتفضل، والطرف التاني لسه شايف المحادثة، وأول رسالة جديدة ترجّعها.")
                },
                confirmButton = {
                    TextButton(
                        onClick = { onDelete(row.conversationId); pendingDelete = null },
                        modifier = Modifier.testTag("chat_row_delete_confirm"),
                    ) { Text("حذف", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { pendingDelete = null },
                        modifier = Modifier.testTag("chat_row_delete_cancel"),
                    ) { Text("إلغاء") }
                },
            )
        }
    }
}

/**
 * One conversation in the sheet.
 *
 * The frame's order, right to left: the person's disc, then the name with a «مجموعة» pill when it is
 * a group, the last message under it, and the time at the far end with the unread count under the
 * disc. The disc is gold with a dark initial, not a tinted panel, because that is the one accent the
 * approved design uses for people.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatListRow(
    row: ChatRow,
    onOpenThread: (String) -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    val chat = chatColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ChatSurface.listRowHeight)
            .background(chat.chrome)
            .combinedClickable(
                onClick = { onOpenThread(row.conversationId) },
                onLongClick = onLongPress,
            )
            .padding(horizontal = ChatSurface.listRowEdge)
            .testTag("chat_row_${row.conversationId}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChatAvatar(title = row.title, conversationId = row.conversationId, avatarUrl = row.avatarUrl)
        // The extra trailing gap is for the time and the count: a long preview used to run to within
        // a few pixels of the green badge.
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = ChatSurface.listRowGap)
                .padding(end = Space.s),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (row.pinned) {
                    Text(
                        text = "مثبتة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = Space.xs).testTag("chat_row_pinned_${row.conversationId}"),
                    )
                }
                if (row.muted) {
                    Text(
                        text = "مكتومة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = Space.xs).testTag("chat_row_muted_${row.conversationId}"),
                    )
                }
                val kindLabel = ChatFormat.rowKindLabel(row.isGroup)
                if (kindLabel != null) {
                    Text(
                        text = kindLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier
                            .border(1.dp, CreamLine, RoundedCornerShape(percent = 50))
                            .padding(horizontal = Space.xs, vertical = Space.xxs)
                            .testTag("chat_row_kind_${row.conversationId}"),
                    )
                }
                ChatRowTitle(
                    title = row.title,
                    modifier = Modifier.padding(start = if (kindLabel != null) Space.xs else 0.dp),
                )
                // The @name the prompt asks the row for, beside the name rather than under it: the
                // line under the name is the last message, and a second line there would push the
                // preview out of a row that is one line tall by design.
                row.username?.takeIf { it.isNotBlank() }?.let { username ->
                    Text(
                        text = "@$username",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(start = Space.xs)
                            .testTag("chat_row_username_${row.conversationId}"),
                    )
                }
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

        // The approved frame puts the picture at the leading edge and the time and badge at the
        // trailing one: in Arabic the picture is on the right, the name beside it, and the time with
        // the green count on the left. A device frame of this row drew them the other way round,
        // which read as a mirrored copy of WhatsApp rather than as WhatsApp.
        Column(horizontalAlignment = Alignment.Start, modifier = Modifier.width(ChatSurface.listTimeColumn)) {
            if (row.timeLabel.isNotEmpty()) {
                Text(
                    text = row.timeLabel,
                    style = TextStyle(fontSize = ChatSurface.listTimeSize),
                    color = chat.secondaryText,
                    maxLines = 1,
                )
            }
            row.unreadLabel?.let { label ->
                Box(modifier = Modifier.padding(top = Space.xxs)) {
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
        // §6: a name in the list is 17 at weight 600, whatever the app theme calls its title style.
        style = TextStyle(fontSize = ChatSurface.listNameSize, fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
fun ChatAvatar(
    title: String,
    conversationId: String,
    avatarUrl: String?,
    size: androidx.compose.ui.unit.Dp = ChatSurface.listAvatar,
) {
    Box(
        modifier = Modifier
            // A size, not a gap: Sizes.medallion is the 32 the scale already uses for a small disc.
            .size(size)
            .clip(CircleShape)
            .background(ChatSurface.listAvatarFill)
            .testTag("chat_avatar_$conversationId"),
        contentAlignment = Alignment.Center,
    ) {
        // The initials are drawn first and the picture is laid over them. That way there is never an
        // empty circle: no picture, a picture still loading, and a picture that failed all show the
        // initials, and only a picture that arrives covers them.
        Text(
            text = ChatFormat.initials(title),
            style = MaterialTheme.typography.labelLarge,
            color = InkPrimary,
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

/**
 * The results of a search across every conversation, grouped under the conversation they are in.
 *
 * A conversation with no hits is not drawn: an empty heading is a row that tells the person
 * nothing. A hit opens the thread it belongs to, because a search result that cannot be opened is
 * only a reminder that the message exists somewhere.
 */
@Composable
private fun AllSearchResults(
    state: ChatAllSearchUiState,
    onOpenThread: (String) -> Unit,
    onClear: () -> Unit,
    onLoadMore: () -> Unit = {},
) {
    when (state) {
        is ChatAllSearchUiState.Idle -> Unit
        is ChatAllSearchUiState.TooShort -> ChatMessageBlock(
            title = ChatFormat.SEARCH_TOO_SHORT,
            body = ChatFormat.SEARCH_TOO_SHORT_HINT,
            tag = "chat_all_search_too_short",
        )
        is ChatAllSearchUiState.Loading -> ChatLoadingBlock("chat_all_search_loading")
        is ChatAllSearchUiState.Failed -> ChatMessageBlock(
            title = ChatFormat.SEARCH,
            body = ChatFormat.loadErrorLabel(state.error),
            tag = "chat_all_search_error",
            actionLabel = ChatFormat.SEARCH_CLOSE,
            onAction = onClear,
            actionTag = "chat_all_search_clear",
        )
        is ChatAllSearchUiState.Ready -> Column(
            modifier = Modifier.fillMaxWidth().testTag("chat_all_search_results"),
            verticalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            if (state.isEmpty) {
                ChatMessageBlock(
                    title = ChatFormat.SEARCH_ALL_EMPTY,
                    body = ChatFormat.SEARCH_ALL_EMPTY_HINT,
                    tag = "chat_all_search_empty",
                )
            } else {
                // The count first, then the word: a bare number beside Arabic text lands on the
                // wrong side of it.
                Text(
                    text = "النتائج: " + ArabicText.digits(state.hitCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("chat_all_search_count"),
                )
            }
            state.groups.forEach { group ->
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = Space.xs).testTag(
                        "chat_all_search_group_" + group.conversationId,
                    ),
                )
                group.hits.forEach { hit ->
                    TextButton(
                        onClick = { onOpenThread(group.conversationId) },
                        modifier = Modifier.testTag("chat_all_search_hit_" + hit.messageId),
                    ) {
                        Text(
                            text = hit.senderName + " · " + hit.timeLabel + " · " + hit.text,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            // A page is twenty hits: without this the screen would show the newest twenty and stop
            // without saying so.
            if (state.nextCursor != null) {
                TextButton(
                    onClick = onLoadMore,
                    modifier = Modifier.testTag("chat_all_search_more"),
                ) { Text("نتائج أكتر") }
            }
        }
    }
}
