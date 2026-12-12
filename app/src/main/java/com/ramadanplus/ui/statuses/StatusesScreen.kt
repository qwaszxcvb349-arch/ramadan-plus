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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.api.ServerStatus
import com.ramadanplus.data.api.StatusAuthor
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.nav.AppDeps

/**
 * الحالات: what a person posts for their friends for a day.
 *
 * The screen is the server's: the tray, the rings and the counts come from one `GET /statuses`, the
 * viewer from `GET /statuses/{user_id}`, and expiry is the `expires_at` the server sent. Opening a
 * status marks it seen, which is what empties its ring.
 *
 * A picture is uploaded with `purpose=status` so the server gives it the same day its status gets and
 * drops it with the status when it is deleted.
 */
@Composable
fun StatusesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val statuses = remember(context) { AppDeps.statuses(context) }
    val media = remember(context) { AppDeps.media(context) }
    val accounts = remember(context) { AppDeps.data(context).accounts }
    val model: StatusesViewModel = viewModel(
        factory = StatusesViewModel.factory(statuses, media) {
            (accounts.me() as? com.ramadanplus.data.DataResult.Success)?.value?.user?.id
        },
    )
    val state by model.state.collectAsStateWithLifecycle()
    var composing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { model.load() }

    if (state.watching != null) {
        val current = state.watchingNow
        StatusViewer(
            author = state.watching!!,
            status = current,
            position = state.index,
            total = state.watchingStatuses.size,
            mine = state.watching?.user?.id == state.myUserId,
            busy = state.busy,
            onPrevious = { model.previous() },
            onNext = { model.next() },
            onDelete = { model.deleteWatched() },
            onClose = { model.close() },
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

        // The spinner does not take the screen hostage: writing a status is the one thing that must
        // work while the feed is still loading, and on a phone with no connection it is the only
        // thing that works at all.
        TextButton(
            onClick = { composing = true },
            modifier = Modifier.testTag("statuses_write"),
        ) { Text("اكتب حالة") }

        if (state.loading) {
            // A line of text, not a spinner. A spinner animates forever, and a Compose test that
            // waits for the screen to be idle never gets there - which is what hung the device job
            // twice on this screen. The words also say more than a circle does.
            Text(
                text = "بنجيب الحالات…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().testTag("statuses_loading"),
            )
        }

        state.failed?.let { failed ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text(
                    text = failed,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp).testTag("statuses_failed"),
                )
            }
            TextButton(onClick = { model.load() }, modifier = Modifier.testTag("statuses_retry")) {
                Text("جرّب تاني")
            }
        }

        state.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.messageIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("statuses_message"),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            // My own circle: nothing posted yet means "write one"; something posted means "open it".
            TrayCircle(
                label = "حالتك",
                unseen = false,
                mine = true,
                pictureUrl = state.myTray?.user?.avatarUrl,
                media = media,
                tag = "status_tray_mine",
                onClick = {
                    val mine = state.myTray
                    if (mine == null) composing = true else model.open(mine)
                },
            )
            state.others.forEach { tray ->
                TrayCircle(
                    label = tray.user.displayName,
                    unseen = tray.hasUnseen,
                    mine = false,
                    pictureUrl = tray.user.avatarUrl,
                    media = media,
                    tag = "status_tray_${tray.user.id}",
                    onClick = { model.open(tray) },
                )
            }
        }

        if (state.trays.isEmpty() && state.failed == null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text(
                    text = "مفيش حالات من أصحابك دلوقتي. حالتك إنت تظهر لهم هنا أول ما تنشرها.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp).testTag("statuses_empty"),
                )
            }
        }
    }

    if (composing) {
        ComposeStatus(
            busy = state.busy,
            onDismiss = { composing = false },
            onText = { text ->
                model.postText(text)
                composing = false
            },
            onPicture = { bytes, mime ->
                model.postImage(bytes, mime)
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
    pictureUrl: String?,
    media: com.ramadanplus.data.api.MediaApi,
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
            if (mine && pictureUrl == null) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                AvatarCircle(
                    url = pictureUrl,
                    media = media,
                    size = 56.dp,
                    fallbackText = label,
                    tag = "${tag}_avatar",
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ComposeStatus(
    busy: Boolean,
    onDismiss: () -> Unit,
    onText: (String) -> Unit,
    onPicture: (ByteArray, String?) -> Unit,
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var pickedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pickedMime by remember { mutableStateOf<String?>(null) }

    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val read = runCatching {
                val mime = context.contentResolver.getType(uri)
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                bytes to mime
            }.getOrNull()
            pickedBytes = read?.first
            pickedMime = read?.second
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حالتك") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_TEXT) },
                    label = { Text("اكتب حاجة قصيرة") },
                    modifier = Modifier.fillMaxWidth().testTag("status_text_field"),
                )
                Text(
                    text = "أو حط صورة بدل الكلام.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = {
                        picker.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
                            ),
                        )
                    },
                    enabled = !busy,
                    modifier = Modifier.testTag("status_pick_picture"),
                ) {
                    Text(
                        when {
                            pickedBytes != null -> "الصورة اتاختارت ✓"
                            else -> "اختار صورة"
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val picture = pickedBytes
                    if (picture != null) onPicture(picture, pickedMime) else onText(text)
                },
                enabled = !busy && (text.isNotBlank() || pickedBytes != null),
                modifier = Modifier.testTag("status_post"),
            ) { Text(if (busy) "جارٍ النشر" else "انشر") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("status_cancel")) { Text("إلغاء") }
        },
    )
}

/**
 * One status at a time, oldest first: tap السابق or التالي, and each one is marked seen as it opens.
 *
 * The server decides whether there is a next one; when the author's list is finished the viewer
 * closes rather than inventing an end card.
 */
@Composable
private fun StatusViewer(
    author: StatusAuthor,
    status: ServerStatus?,
    position: Int,
    total: Int,
    mine: Boolean,
    busy: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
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
                text = author.user.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(total.coerceAtLeast(1)) { step ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .background(
                            if (step <= position) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                )
            }
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val body = status?.body
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = body ?: "صورة",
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

        Text(
            text = status?.let { "تنتهي: " + (it.expiresAt ?: "") } ?: "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onPrevious,
                enabled = position > 0,
                modifier = Modifier.testTag("status_previous"),
            ) { Text("السابق") }
            if (mine) {
                TextButton(
                    onClick = onDelete,
                    enabled = !busy,
                    modifier = Modifier.testTag("status_delete"),
                ) { Text("احذف") }
            }
            TextButton(onClick = onNext, modifier = Modifier.testTag("status_next")) {
                Text(if (position >= total - 1) "خلص" else "التالي")
            }
        }
    }
}

/** The server's cap, so a too-long status is caught on the phone rather than by a 400. */
private const val MAX_TEXT = 700
