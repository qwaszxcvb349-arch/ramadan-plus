package com.ramadanplus.ui.contacts.directory

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image as ImageIcon
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ramadanplus.data.DataResult
import com.ramadanplus.ui.chat.media.MediaBitmaps
import com.ramadanplus.ui.chat.media.MediaLanguage
import com.ramadanplus.ui.groups.GroupsPageBar
import com.ramadanplus.ui.groups.GroupsSectionHeader
import com.ramadanplus.ui.groups.GroupsSkin
import com.ramadanplus.ui.groups.SkinButton
import com.ramadanplus.ui.groups.groupsColors
import com.ramadanplus.ui.nav.AppDeps
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * §32 P4's "media, links and documents" as a screen of its own: five filters, a grid for pictures
 * and video, and a date-grouped list for the rest.
 *
 * **What is behind it.** `API_SPECIFICATION.md` §6 has no route that lists a conversation's media,
 * links or documents - `GET /conversations/{id}/search?q=` searches text and nothing else. So the
 * screen is built against [ConversationMediaIndex], and the implementation this build ships,
 * [ThreadScanMediaIndex], reads the conversation's own messages through
 * `GET /conversations/{id}/messages` and keeps what a filter is about. When
 * `GET /conversations/{id}/media` exists, one implementation is swapped and this file does not
 * change.
 *
 * **What that costs, said in place.** The list only knows the messages it has read, so the screen
 * says how many it read and offers to read older ones instead of implying it saw the whole thread.
 * The Documents filter can never fill: the server has no document message type at all.
 *
 * Tapping a row opens that message in the thread. There is no in-place viewer route for a picture
 * from an arbitrary point in the conversation, and a row that opened nothing would be worse than
 * one that says where it goes.
 */
@Composable
fun MediaSearchScreen(
    conversationId: String,
    onBack: () -> Unit = {},
    onOpenMessage: (conversationId: String, messageId: String) -> Unit = { _, _ -> },
    language: MediaLanguage = MediaLanguage.Arabic,
    loadMedia: (suspend (String) -> DataResult<ByteArray>)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data = remember(context) { AppDeps.data(context) }
    val media = remember(context) { AppDeps.media(context) }
    // The media endpoint refuses anyone outside the conversation, so the bytes are read through
    // the session rather than by handing a URL to an image loader.
    val loader: suspend (String) -> DataResult<ByteArray> = loadMedia ?: { url -> media.download(url) }

    val index = remember(data) { ThreadScanMediaIndex(data.chat) }
    val model = remember(index, conversationId, scope) { MediaSearchModel(index, conversationId, scope) }
    LaunchedEffect(model) { model.select(model.filter) }

    val colors = groupsColors()
    val nowMillis = remember { System.currentTimeMillis() }
    val zone = remember { TimeZone.getDefault() }
    val page = model.current
    val support = model.support
    val groups = remember(page.items, language, nowMillis) {
        DirectoryFormat.mediaDayGroups(page.items, nowMillis, zone, language)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .padding(horizontal = GroupsSkin.screenEdge),
    ) {
        GroupsPageBar(
            title = DirectoryCopy.mediaTitle(language),
            backIcon = Icons.AutoMirrored.Outlined.ArrowBack,
            backTag = "media_search_back",
            onBack = onBack,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("media_filters"),
        ) {
            MediaFilter.entries.forEach { filter ->
                FilterChip(
                    text = DirectoryCopy.filterName(filter, language),
                    selected = filter == model.filter,
                    tag = "media_filter_" + filter.name.lowercase(),
                    onClick = { model.select(filter) },
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (support is FilterSupport.ReadFromThread) {
            Text(
                text = DirectoryCopy.mediaSourceNote(language),
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.tertiaryText,
                modifier = Modifier.padding(bottom = 8.dp).testTag("media_source_note"),
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                page.error != null && page.items.isEmpty() -> page.error?.let { error ->
                    MediaNotice(
                        title = DirectoryCopy.mediaErrorTitle(language),
                        body = DirectoryCopy.errorLine(error, language),
                        tag = "media_error",
                        actionLabel = DirectoryCopy.mediaRetry(language),
                        onAction = { model.retry() },
                        actionTag = "media_error_retry",
                    )
                }

                page.loading && !page.loadedOnce -> MediaNotice(
                    title = DirectoryCopy.mediaLoading(language),
                    body = null,
                    tag = "media_loading",
                )

                page.loadedOnce && page.items.isEmpty() -> MediaNotice(
                    title = DirectoryCopy.mediaEmpty(model.filter, language),
                    body = if (model.filter == MediaFilter.Images || model.filter == MediaFilter.Videos) {
                        DirectoryCopy.viewOnceHidden(language)
                    } else {
                        null
                    },
                    tag = "media_empty",
                )

                model.filter == MediaFilter.Images || model.filter == MediaFilter.Videos -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize().testTag("media_grid"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(items = page.items, key = { it.messageId }) { item ->
                        MediaTile(
                            item = item,
                            language = language,
                            loader = loader,
                            onClick = { onOpenMessage(conversationId, item.messageId) },
                        )
                    }
                }

                else -> LazyColumn(modifier = Modifier.fillMaxSize().testTag("media_list")) {
                    groups.forEach { group ->
                        item(key = "day_" + group.key) {
                            Box(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp)) {
                                GroupsSectionHeader(
                                    text = group.label,
                                    modifier = Modifier.testTag("media_day_" + group.key),
                                )
                            }
                        }
                        items(items = group.items, key = { it.messageId }) { item ->
                            MediaListRow(
                                item = item,
                                language = language,
                                onClick = { onOpenMessage(conversationId, item.messageId) },
                            )
                        }
                    }
                }
            }
        }

        if (page.items.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) {
                Text(
                    text = DirectoryCopy.mediaScanned(page.messagesRead, language),
                    style = TextStyle(fontSize = GroupsSkin.microSize),
                    color = colors.tertiaryText,
                    modifier = Modifier.weight(1f).testTag("media_scanned"),
                )
                if (page.hasMore) {
                    SkinButton(
                        text = if (page.loading) {
                            DirectoryCopy.mediaLoading(language)
                        } else {
                            DirectoryCopy.mediaLoadOlder(language)
                        },
                        onClick = { model.loadMore() },
                        tag = "media_load_older",
                        filled = false,
                        enabled = !page.loading,
                    )
                }
            }
        }
    }
}

/** One filter, in the groups skin's own chip: filled with the accent when it is the one on screen. */
@Composable
private fun FilterChip(
    text: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = groupsColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(GroupsSkin.chipHeight)
            .background(
                color = if (selected) colors.action else colors.surfaceHigh,
                shape = RoundedCornerShape(GroupsSkin.chipRadius),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(tag),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = GroupsSkin.chipLabelSize, fontWeight = FontWeight.SemiBold),
            color = if (selected) colors.onAction else colors.primaryText,
            maxLines = 1,
        )
    }
}

/**
 * One square of the grid.
 *
 * The bytes are read through the session and decoded on a worker thread; until they arrive the
 * square shows the kind's own glyph, which is a placeholder and not a picture. A file that could
 * not be read keeps the glyph and says so in its content description, so the square never claims to
 * show something it does not have.
 */
@Composable
private fun MediaTile(
    item: SharedMediaItem,
    language: MediaLanguage,
    loader: suspend (String) -> DataResult<ByteArray>,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val colors = groupsColors()
    var picture by remember(item.messageId) { mutableStateOf<Bitmap?>(null) }
    var unreadable by remember(item.messageId) { mutableStateOf(false) }

    LaunchedEffect(item.messageId, item.mediaUrl) {
        val url = item.mediaUrl ?: return@LaunchedEffect
        when (val result = loader(url)) {
            is DataResult.Success -> {
                val bytes = result.value
                picture = withContext(Dispatchers.IO) {
                    if (item.kind == SharedMediaKind.Video) {
                        MediaBitmaps.videoFrame(context, bytes)
                    } else {
                        MediaBitmaps.decode(bytes)
                    }
                }
                unreadable = picture == null
            }

            is DataResult.Failure -> unreadable = true
        }
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(colors.surfaceHigh)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("media_tile_" + item.messageId),
        contentAlignment = Alignment.Center,
    ) {
        val image = picture
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = if (item.kind == SharedMediaKind.Video) Icons.Outlined.Videocam else Icons.Outlined.ImageIcon,
                contentDescription = if (unreadable) DirectoryCopy.mediaUnreadable(language) else null,
                tint = colors.tertiaryText,
                modifier = Modifier.size(20.dp),
            )
        }
        if (item.kind == SharedMediaKind.Video) {
            val duration = DirectoryFormat.duration(item.durationMs, language)
            if (duration.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .background(colors.scrim, RoundedCornerShape(6.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = duration,
                        style = TextStyle(fontSize = GroupsSkin.microSize),
                        color = colors.onAction,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** One row of a date-grouped list: a link, a voice note, or (never, today) a document. */
@Composable
private fun MediaListRow(
    item: SharedMediaItem,
    language: MediaLanguage,
    onClick: () -> Unit,
) {
    val colors = groupsColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag("media_row_" + item.messageId),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .background(colors.surfaceHigh, RoundedCornerShape(10.dp)),
        ) {
            Icon(
                imageVector = iconOf(item.kind),
                contentDescription = null,
                tint = colors.iconInk,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = titleOf(item, language),
                style = TextStyle(fontSize = GroupsSkin.rowMetaSize, fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.link ?: item.senderName,
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            text = DirectoryFormat.clockLabel(item.sentAtIso, TimeZone.getDefault(), language),
            style = TextStyle(fontSize = GroupsSkin.microSize),
            color = colors.tertiaryText,
            maxLines = 1,
        )
    }
}

private fun iconOf(kind: SharedMediaKind): ImageVector = when (kind) {
    SharedMediaKind.Image -> Icons.Outlined.ImageIcon
    SharedMediaKind.Video -> Icons.Outlined.Videocam
    SharedMediaKind.Audio -> Icons.Outlined.Mic
    SharedMediaKind.Link -> Icons.Outlined.Link
    SharedMediaKind.Document -> Icons.Outlined.Description
}

private fun titleOf(item: SharedMediaItem, language: MediaLanguage): String = when (item.kind) {
    SharedMediaKind.Link -> DirectoryFormat.host(item.link.orEmpty())
    SharedMediaKind.Audio -> {
        val duration = DirectoryFormat.duration(item.durationMs, language)
        val label = DirectoryCopy.voiceNote(language)
        if (duration.isEmpty()) label else label + " · " + duration
    }

    else -> item.text ?: item.senderName
}

/** A loading line, an empty state or a failure, in the shape the contacts list uses. */
@Composable
private fun MediaNotice(
    title: String,
    body: String?,
    tag: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTag: String = tag + "_action",
) {
    val colors = groupsColors()
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp).testTag(tag),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = TextStyle(fontSize = GroupsSkin.rowLabelSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
        )
        if (body != null) {
            Text(
                text = body,
                style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                color = colors.secondaryText,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(6.dp))
            SkinButton(text = actionLabel, onClick = onAction, tag = actionTag, filled = true)
        }
    }
}
