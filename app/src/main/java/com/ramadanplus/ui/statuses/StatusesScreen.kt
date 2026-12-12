package com.ramadanplus.ui.statuses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.Space
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * الحالات: what a person posts for their friends for a day.
 *
 * The shape is the one everybody already knows - a row of circles, mine first, tap one to watch it -
 * and it is drawn from [StatusStore] rather than from the network, so a status written with no
 * connection is kept, shown to its author, and marked as not yet sent. What the phone cannot do is
 * show a friend's status it has never received: there is no endpoint for that yet, and the screen says
 * so instead of drawing an empty circle and letting it look like nobody posts anything.
 */
@Composable
fun StatusesScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember(context) { StatusStore(context) }
    // Who is posting. The cache holds what the server last confirmed, and nothing here invents a
    // name: with no identity yet the status is still kept, under the account's own placeholder.
    val identity = remember(context) { com.ramadanplus.ui.account.IdentityCache(context).read() }
    val authorName = identity?.displayName?.takeIf { it.isNotBlank() } ?: "أنا"
    val authorId = identity?.username ?: identity?.friendCode ?: "me"
    var posts by remember { mutableStateOf(store.load()) }
    var composing by remember { mutableStateOf(false) }
    var watching by remember { mutableStateOf<StatusTray?>(null) }
    val trays = remember(posts) { statusTrays(posts) }
    val myTray = trays.firstOrNull { tray -> tray.posts.any { it.mine } }

    val watchingNow = watching
    if (watchingNow != null) {
        StatusViewer(
            tray = trays.firstOrNull { it.authorId == watchingNow.authorId } ?: watchingNow,
            onSeen = { id -> store.markSeen(id); posts = store.load() },
            onDelete = { id -> store.delete(id); posts = store.load(); watching = null },
            onClose = { watching = null },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Space.screen)
            .testTag("screen_statuses"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("statuses_back")) { Text("رجوع") }
            Text(
                text = "الحالات",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = "حالتك تظهر لأصدقائك ٢٤ ساعة، وبعدها تختفي لوحدها.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            TrayCircle(
                label = "حالتك",
                unseen = false,
                mine = true,
                tag = "status_tray_mine",
                // Tapping your own circle with nothing posted writes one; with something posted it
                // opens it, which is where deleting lives. One circle, both jobs, like every other
                // status row a person has used.
                onClick = { if (myTray == null) composing = true else watching = myTray },
            )
            trays.filterNot { tray -> tray.posts.all { it.mine } }.forEach { tray ->
                TrayCircle(
                    label = tray.authorName,
                    unseen = tray.hasUnseen,
                    mine = false,
                    tag = "status_tray_${tray.authorId}",
                    onClick = { watching = tray },
                )
            }
        }

        val mine = myTray
        if (mine != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("حالتك", style = MaterialTheme.typography.titleSmall)
                    mine.posts.reversed().forEach { post ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = post.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (post.uploaded) "مرفوعة" else "لم تُرفع بعد",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("status_upload_state_${post.id}"),
                            )
                        }
                    }
                }
            }
        }

        // The honest half. Nothing on the phone can produce a friend's status until the server has
        // one to give, and an empty circle would read as "your friends post nothing".
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("حالات أصدقائك", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "بتظهر هنا لما السيرفر يبقى فيه مكان للحالات. حالتك إنت بتتحفظ على الجهاز " +
                        "وبتظهر لك، ولسه محتاجة السيرفر علشان أصحابك يشوفوها.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("statuses_server_note"),
                )
            }
        }
    }

    if (composing) {
        ComposeStatus(
            onDismiss = { composing = false },
            onPost = { text ->
                store.add(authorId = authorId, authorName = authorName, text = text, uploaded = false)
                posts = store.load()
                composing = false
            },
        )
    }
}

@Composable
private fun TrayCircle(
    label: String,
    unseen: Boolean,
    mine: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clickable(onClick = onClick).testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(
                    color = when {
                        mine -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        unseen -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (mine) "+" else label.trim().take(1),
                style = MaterialTheme.typography.titleLarge,
                color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ComposeStatus(onDismiss: () -> Unit, onPost: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حالتك") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(280) },
                    label = { Text("اكتب حاجة قصيرة") },
                    modifier = Modifier.fillMaxWidth().testTag("status_text_field"),
                )
                Text(
                    text = "الصور في الحالات لسه محتاجة مكان للرفع على السيرفر؛ النص شغال دلوقتي.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (text.isNotBlank()) onPost(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("status_post"),
            ) { Text("انشر") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("status_cancel")) { Text("إلغاء") }
        },
    )
}

/**
 * The viewer: one status at a time, oldest first, tap the right half for the next and the left half to
 * go back. Seen is recorded as each one is shown, which is what makes the ring around a friend's
 * circle go quiet.
 */
@Composable
private fun StatusViewer(
    tray: StatusTray,
    onSeen: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit,
) {
    var index by remember(tray.authorId) { mutableStateOf(0) }
    val post = tray.posts.getOrNull(index) ?: tray.posts.firstOrNull()

    if (post == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onClose() }
        return
    }
    androidx.compose.runtime.LaunchedEffect(post.id) {
        if (!post.mine) onSeen(post.id)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(Space.screen)
            .testTag("screen_status_viewer"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onClose, modifier = Modifier.testTag("status_viewer_close")) {
                Text("إغلاق")
            }
            Text(
                text = tray.authorName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = statusTimeAr(post.createdAtMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tray.posts.forEachIndexed { position, _ ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .background(
                            if (position <= index) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                )
            }
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = post.text,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 36.dp)
                        .testTag("status_viewer_text"),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { if (index > 0) index -= 1 },
                enabled = index > 0,
                modifier = Modifier.testTag("status_previous"),
            ) { Text("السابق") }
            if (post.mine) {
                TextButton(
                    onClick = { onDelete(post.id) },
                    modifier = Modifier.testTag("status_delete"),
                ) { Text("احذف") }
            }
            TextButton(
                onClick = {
                    if (index < tray.posts.lastIndex) index += 1 else onClose()
                },
                modifier = Modifier.testTag("status_next"),
            ) { Text("التالي") }
        }
    }
}

/** "قبل ٣ ساعات" for a status that lives a day, rather than a date nobody reads. */
internal fun statusTimeAr(createdAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val minutes = ((nowMs - createdAtMs) / 60_000L).coerceAtLeast(0)
    return when {
        minutes < 1 -> "الآن"
        minutes < 60 -> "قبل $minutes دقيقة"
        minutes < 24 * 60 -> "قبل ${minutes / 60} ساعة"
        else -> SimpleDateFormat("d MMM", Locale("ar")).format(Date(createdAtMs))
    }
}
