package com.ramadanplus.ui.statuses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
fun StatusesScreen(onBack: () -> Unit, onOpenMyStatus: () -> Unit = {}) {
    val context = LocalContext.current
    val statuses = remember(context) { AppDeps.statuses(context) }
    val media = remember(context) { AppDeps.media(context) }
    val accounts = remember(context) { AppDeps.data(context).accounts }
    // The audience is the account's own setting, so the composer can show it and change it from the
    // screen a person posts from, the same two values the my-status screen offers.
    val syncApi = remember(context) { AppDeps.syncApi(context) }
    val model: StatusesViewModel = viewModel(
        factory = StatusesViewModel.factory(
            statuses = statuses,
            media = media,
            myUserIdProvider = {
                (accounts.me() as? com.ramadanplus.data.DataResult.Success)?.value?.user?.id
            },
            visibilityProvider = {
                (syncApi.sync() as? com.ramadanplus.data.DataResult.Success)?.value?.settings?.statusVisibility
            },
            visibilityWriter = { value, list -> syncApi.updateStatusVisibility(value, list) },
        ),
    )
    val state by model.state.collectAsStateWithLifecycle()
    var composing by remember { mutableStateOf(false) }
    // §٢٣ U6–U8 draws writing as a full screen, not a dialog, so that is where the «حالتك» row and
    // its + badge lead. The dialog below stays as the path that can also carry a picture, which is
    // the one thing the reference does not draw yet (U9).
    var composingOnCanvas by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { model.load() }

    if (composingOnCanvas) {
        StatusComposerScreen(
            busy = state.busy,
            onClose = { composingOnCanvas = false },
            onPostText = { text ->
                model.postText(text)
                composingOnCanvas = false
            },
            visibility = state.visibility,
            onChooseVisibility = { model.setVisibility(it) },
        )
        return
    }

    if (state.watching != null) {
        val current = state.watchingNow
        StatusViewer(
            author = state.watching!!,
            status = current,
            position = state.index,
            total = state.watchingStatuses.size,
            mine = state.watching?.user?.id == state.myUserId,
            busy = state.busy,
            media = media,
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
            .padding(bottom = com.ramadanplus.ui.chat.ChatSurface.listBottomClearance)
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
            // §٢٤ حالتي: my own status, its numbers and who saw it.
            TextButton(onClick = onOpenMyStatus, modifier = Modifier.testTag("statuses_my_status")) {
                Text("حالتي")
            }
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

        // §٢٣ U1: my own row - 56dp avatar with the + badge in the accent colour, the name and the
        // line that says what a tap does. §٢٣ U2: one row per author, a 3dp ring that is green while
        // something in it is unopened and grey once it has been seen.
        MyStatusRow(
            name = "حالتك",
            hint = "اضغط عشان تضيف تحديث",
            avatarUrl = state.myTray?.user?.avatarUrl,
            media = media,
            onClick = { composingOnCanvas = true },
            onBadgeClick = { composingOnCanvas = true },
        )
        state.others.forEach { tray ->
            AuthorStatusRow(tray = tray, media = media, onClick = { model.open(tray) })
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

/**
 * §٢٣ U1: my own status row.
 *
 * 56dp avatar with a 21dp + badge in the accent colour, the name at 16.5sp/600 and the line that
 * says what the tap does at 12.5sp. The badge and the row both lead to writing, which is what the
 * hint promises; viewing my own status lives on «حالتي» (§٢٤), not behind this row.
 *
 * The tag `status_tray_mine` is kept from the old circle: the device test waits on it to know the
 * feed has settled, and a row that renamed itself would fail a test that is right about the screen.
 */
@Composable
private fun MyStatusRow(
    name: String,
    hint: String,
    avatarUrl: String?,
    media: com.ramadanplus.data.api.MediaApi,
    onClick: () -> Unit,
    onBadgeClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("status_tray_mine"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Box {
            AvatarCircle(
                url = avatarUrl,
                media = media,
                size = StatusesSkin.myAvatar,
                fallbackText = name,
                tag = "status_tray_mine_avatar",
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(StatusesSkin.myBadge)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .clickable(onClick = onBadgeClick)
                    .testTag("status_tray_mine_add"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = StatusesSkin.rowTime,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = name,
                fontSize = StatusesSkin.myName,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = hint,
                fontSize = StatusesSkin.myHint,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** §٢٣ U2: one author, a 52dp picture inside a 3dp ring, the name and the time of the latest one. */
@Composable
private fun AuthorStatusRow(
    tray: StatusAuthor,
    media: com.ramadanplus.data.api.MediaApi,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("status_row_${tray.user.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        StatusRing(
            url = tray.user.avatarUrl,
            media = media,
            avatar = StatusesSkin.rowAvatar,
            unseen = tray.hasUnseen,
            fallbackText = tray.user.displayName,
            tag = "status_ring_${tray.user.id}",
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = tray.user.displayName,
                fontSize = StatusesSkin.rowName,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = StatusesFormat.clock(tray.latestAt).orEmpty(),
                fontSize = StatusesSkin.rowTime,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
                    onValueChange = { text = it.take(STATUS_MAX_TEXT) },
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
    media: com.ramadanplus.data.api.MediaApi,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // §3.2's tap zones, drawn behind the viewer so the buttons on top still get their own taps:
        // the right half is next and the left half is previous, the same sides in both languages.
        // They are placed first in the row so the right half is the row's start in RTL.
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onNext() }
                    .testTag("status_zone_next"),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onPrevious() }
                    .testTag("status_zone_previous"),
            )
        }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(Space.screen)
            .testTag("screen_status_viewer"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        // §٢٣ U10: the header is the author's picture at 32dp, the name at 14.5sp and the time at 12sp.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onClose, modifier = Modifier.testTag("status_viewer_close")) {
                Text("إغلاق")
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                AvatarCircle(
                    url = author.user.avatarUrl,
                    media = media,
                    size = StatusesSkin.viewerAvatar,
                    fallbackText = author.user.displayName,
                    tag = "status_viewer_avatar",
                )
                Column {
                    Text(
                        text = author.user.displayName,
                        fontSize = StatusesSkin.viewerName,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = StatusesFormat.clock(status?.createdAt).orEmpty(),
                        fontSize = StatusesSkin.viewerTime,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // §٢٣ U10: one 3dp bar per status, the elapsed ones solid and the rest at 34%. The reference
        // draws them white over the status itself; here they take the theme's ink so they read on a
        // light background too.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(total.coerceAtLeast(1)) { step ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(StatusesSkin.progressBar)
                        .background(
                            if (step <= position) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.onBackground.copy(alpha = StatusesSkin.progressRestAlpha),
                        ),
                )
            }
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val mediaUrl = status?.mediaUrl
            val body = status?.body
            // A picture status is the picture. This block used to draw a card with the word «صورة»
            // in it and never fetch the file the server had already named in `media_url`.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (!mediaUrl.isNullOrBlank()) {
                    StatusPicture(
                        url = mediaUrl,
                        media = media,
                        modifier = Modifier.fillMaxWidth().testTag("status_viewer_picture"),
                    )
                }
                if (!body.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = body,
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
                if (mediaUrl.isNullOrBlank() && body.isNullOrBlank()) {
                    // Nothing to draw: the server sent a row with neither a text nor a picture.
                    Text(
                        text = "الحالة دي مش فيها نص ولا صورة.",
                        fontSize = StatusesSkin.viewerTime,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("status_viewer_empty"),
                    )
                }
            }
        }

        // The countdown is the tested formatter's, not a raw ISO string: «بتتشال بعد ٢٣ س» is the
        // sentence a person needs, and «2026-12-13T18:40:00.000Z» is the one they cannot read.
        val leftNow = remember(status?.id) { System.currentTimeMillis() }
        Text(
            text = status?.let { StatusesFormat.leftText(it.expiresAt, leftNow) }.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // §٢٣ U11 draws a 44dp reply field and a 44dp heart. Neither is wired: there is no reply
        // route into the chat and no reaction on a status on the server, so the field says so in
        // place and the heart is drawn dimmed rather than in its live colour with no handler.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(StatusesSkin.replyField)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .padding(horizontal = Space.m)
                    .testTag("status_viewer_reply"),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "الرد والإعجاب لسه مش موصولين بالمحادثة",
                    fontSize = StatusesSkin.viewerTime,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .size(StatusesSkin.heartButton)
                    .background(StatusesSkin.heart.copy(alpha = 0.38f), CircleShape)
                    .testTag("status_viewer_heart"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "♥",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = StatusesSkin.viewerName,
                )
            }
        }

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
}
