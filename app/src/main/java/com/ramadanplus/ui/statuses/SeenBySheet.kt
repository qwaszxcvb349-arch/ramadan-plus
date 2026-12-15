package com.ramadanplus.ui.statuses

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.api.StatusViewer

/**
 * §3.2's seen-by sheet: who looked at one of my statuses, and when.
 *
 * The rows are the server's own list - `GET /statuses/{id}/viewers`, newest view first - and there
 * is nothing drawn here that the server did not name. That is the whole point of the sheet: the
 * 08:52 build could only say how many people looked, because the server kept a count and no names,
 * and a count is not a person.
 *
 * A status that is not mine, or has expired, answers 404 rather than an empty page, so the sheet
 * says the server refused instead of drawing an empty list that would read as "nobody looked".
 */
@Composable
fun SeenBySheet(
    viewers: List<StatusViewer>,
    loading: Boolean,
    failed: String?,
    more: Boolean,
    onLoadMore: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheet = StatusesSkin.seenBySheetHeight(LocalConfiguration.current.screenHeightDp.dp)
    val listState = rememberLazyListState()

    // A page that arrives while the last row is on screen asks for the next one: the list is newest
    // first, so paging happens at the bottom, where the older views are.
    LaunchedEffect(viewers.size, more, loading, failed) {
        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        // Never after a failure: the view model stops the cursor too, and this is the second lock on
        // the same door, because a paging loop is the kind of bug that only shows up on a device.
        if (more && failed == null && !loading && last >= viewers.size - 2) onLoadMore()
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = StatusesSkin.seenBySheetShape,
        tonalElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = sheet)
            .testTag("seen_by_sheet"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.card, vertical = Space.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "شوهد بواسطة",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("seen_by_header"),
                    )
                    if (viewers.isNotEmpty()) {
                        Text(
                            text = StatusesFormat.arabic(viewers.size),
                            fontSize = StatusesSkin.seenByCount,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(start = Space.xs)
                                .testTag("seen_by_count"),
                        )
                    }
                }
                TextButton(onClick = onClose, modifier = Modifier.testTag("seen_by_close")) {
                    Text("تمام")
                }
            }

            when {
                failed != null -> Text(
                    text = failed,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = Space.card, vertical = Space.s)
                        .testTag("seen_by_failed"),
                )
                viewers.isEmpty() && loading -> Text(
                    text = "بجيب اللي شافوا…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = Space.card, vertical = Space.s)
                        .testTag("seen_by_loading"),
                )
                viewers.isEmpty() -> Text(
                    text = "محدش شاف الحالة دي لسه.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = Space.card, vertical = Space.s)
                        .testTag("seen_by_empty"),
                )
                else -> LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                    items(viewers, key = { it.user.id }) { viewer ->
                        SeenByRow(viewer)
                    }
                    if (more) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(Space.s),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "بجيب الباقي…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("seen_by_more"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One viewer: 60dp tall, a 42dp face, a name and the moment they looked. */
@Composable
private fun SeenByRow(viewer: StatusViewer) {
    val now = System.currentTimeMillis()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = StatusesSkin.seenByRow)
                .padding(horizontal = Space.card, vertical = Space.xs)
                .testTag("seen_by_row_${viewer.user.id}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(StatusesSkin.seenByAvatar)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = viewer.user.displayName.trim().take(1).ifEmpty { "؟" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(modifier = Modifier.padding(start = Space.s)) {
                Text(
                    text = viewer.user.displayName.ifBlank { viewer.user.username ?: "مستخدم" },
                    fontSize = StatusesSkin.seenByName,
                    lineHeight = StatusesSkin.seenByNameLine,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = StatusesFormat.seenAgo(viewer.seenAt, now) ?: "من وقت قريب",
                    fontSize = StatusesSkin.seenByTime,
                    lineHeight = StatusesSkin.seenByTimeLine,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(start = StatusesSkin.seenByDividerInset),
        )
    }
}
