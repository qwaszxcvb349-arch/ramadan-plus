package com.ramadanplus.ui.statuses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.api.ServerStatus
import com.ramadanplus.ui.nav.AppDeps

/**
 * حالتي, drawn to §٢٤ V1–V4: my own status on one of the app's colours, when it went up and when it
 * goes, three numbers under it (who saw it, who reacted, who replied), and the list of who saw it
 * behind the eye.
 *
 * What the server can and cannot answer is drawn honestly rather than filled in:
 *  - `seen_count` is real, so «شاهدوا» carries a number.
 *  - the backend returns no viewer identities, no reactions and no replies for a status, so the two
 *    other numbers are a dash and the viewer list says why instead of inventing names.
 *  - the audience is the account's own setting (`status_visibility`), and the client both reads and
 *    writes it through `PATCH /me/settings`: the row shows the value the server last confirmed and
 *    only moves once the server has taken the change, so a refusal leaves the old value on screen.
 */
@Composable
fun MyStatusScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val statuses = remember(context) { AppDeps.statuses(context) }
    val media = remember(context) { AppDeps.media(context) }
    val accounts = remember(context) { AppDeps.data(context).accounts }
    val syncApi = remember(context) { AppDeps.syncApi(context) }
    // The people the two list modes can name: the account's friends, because those are the only
    // people the server can put in an except or an only list.
    val friendsApi = remember(context) { AppDeps.data(context).friends }
    var pickingMode by remember { mutableStateOf<String?>(null) }
    val model: StatusesViewModel = viewModel(
        factory = StatusesViewModel.factory(
            statuses = statuses,
            media = media,
            myUserIdProvider = {
                (accounts.me() as? DataResult.Success)?.value?.user?.id
            },
            visibilityProvider = {
                (syncApi.sync() as? DataResult.Success)?.value?.settings?.statusVisibility
            },
            visibilityWriter = { value, list -> syncApi.updateStatusVisibility(value, list) },
        ),
    )
    val state by model.state.collectAsStateWithLifecycle()
    var composing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { model.loadMine() }

    if (composing) {
        StatusComposerScreen(
            busy = state.busy,
            onClose = { composing = false },
            onPostText = { text ->
                model.postText(text)
                composing = false
            },
            // The audience sits where the person posts, and it is the same server value the privacy
            // row below changes: one setting, shown in both places it matters.
            visibility = state.visibility,
            onChooseVisibility = { model.setVisibility(it) },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Space.screen)
            .testTag("screen_my_status"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("my_status_back")) { Text("رجوع") }
            Text(
                text = "حالتي",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (state.loading) {
            Text(
                text = "بنجيب حالتك…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("my_status_loading"),
            )
        }

        state.failed?.let { failed ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text(
                    text = failed,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp).testTag("my_status_failed"),
                )
            }
            TextButton(onClick = { model.loadMine() }, modifier = Modifier.testTag("my_status_retry")) {
                Text("جرّب تاني")
            }
        }

        val status = state.myNow
        if (status == null && !state.loading) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text(
                    text = "مفيش حالة ليك دلوقتي. اللي تنشره بيفضل ٢٤ ساعة وبعدها بيختفي لوحده.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp).testTag("my_status_empty"),
                )
            }
            TextButton(onClick = { composing = true }, modifier = Modifier.testTag("my_status_write")) {
                Text("انشر حالة")
            }
        }

        if (status != null) {
            MyStatusCard(status = status, media = media)
            StatRow(seen = status.seenCount)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // §3.2's seen-by sheet, opened on the status on screen. The server names the
                // viewers now, so this is a list of people rather than the count it used to repeat.
                TextButton(
                    onClick = {
                        if (state.viewersStatusId != null) model.closeViewers() else model.openViewers(status.id)
                    },
                    modifier = Modifier.testTag("my_status_eye"),
                ) { Text(if (state.viewersStatusId != null) "اخفي اللي شافوا" else "اللي شافوا") }
                if (state.mine.size > 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { model.myPrevious() },
                            enabled = state.myIndex > 0,
                            modifier = Modifier.testTag("my_status_previous"),
                        ) { Text("السابق") }
                        Text(
                            text = StatusesFormat.arabic(state.myIndex + 1) + " من " +
                                StatusesFormat.arabic(state.mine.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { model.myNext() },
                            enabled = state.myIndex < state.mine.size - 1,
                            modifier = Modifier.testTag("my_status_next"),
                        ) { Text("التالي") }
                    }
                }
            }
            if (state.viewersStatusId != null) {
                SeenBySheet(
                    viewers = state.viewers,
                    loading = state.viewersLoading,
                    failed = state.viewersFailed,
                    more = state.viewersMore,
                    onLoadMore = { model.loadMoreViewers() },
                    onClose = { model.closeViewers() },
                )
            } else {
                ViewersBlock(seen = status.seenCount)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = { model.delete(status.id) },
                    enabled = !state.busy,
                    modifier = Modifier.testTag("my_status_delete"),
                ) { Text("احذف الحالة") }
                TextButton(onClick = { composing = true }, modifier = Modifier.testTag("my_status_write")) {
                    Text("حالة تانية")
                }
            }
        }

        state.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.messageIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("my_status_message"),
            )
        }

        PrivacyBlock(
            visibility = state.visibility,
            listCount = state.visibilityList.size,
            busy = state.busy,
            onChoose = { value ->
                // The two modes that need names open the picker; the other two are a single value and
                // save at once, with an empty list because the server clears the list for them.
                if (value == "only" || value == "friends_except") pickingMode = value
                else model.setVisibility(value, emptyList())
            },
        )

        pickingMode?.let { mode ->
            AudiencePickerDialog(
                mode = mode,
                chosen = state.visibilityList,
                friends = friendsApi,
                busy = state.busy,
                onSave = { ids ->
                    model.setVisibility(mode, ids)
                    pickingMode = null
                },
                onDismiss = { pickingMode = null },
            )
        }
    }
}

/** §٢٤ V1: the status itself on one of the app's colours, with the line that says when it goes. */
@Composable
private fun MyStatusCard(status: ServerStatus, media: MediaApi) {
    // The server stores no background with a status, so this phone picks one from the id and every
    // phone that sees it picks the same one. That is a stand-in for a choice the server cannot yet
    // carry, and it is written here rather than hidden in a hash nobody can find.
    val ground = StatusBackgrounds.forId(status.id)
    val now = remember(status.id) { System.currentTimeMillis() }
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(StatusesSkin.statRadius))
                .testTag("my_status_card"),
        ) {
            StatusBackdrop(background = ground, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            // A picture status shows its picture. Before this it showed the word «صورة» and the
            // file the server had already named in `media_url` was never fetched.
            val mediaUrl = status.mediaUrl
            if (!mediaUrl.isNullOrBlank()) {
                StatusPicture(
                    url = mediaUrl,
                    media = media,
                    contentDescription = "صورة حالتك",
                    modifier = Modifier.fillMaxWidth().testTag("my_status_picture"),
                )
            }
            val body = status.body
            if (!body.isNullOrBlank()) {
                Text(
                    text = body,
                    color = Color.White,
                    fontSize = StatusesSkin.myStatusText,
                    lineHeight = StatusesSkin.myStatusLine,
                    textAlign = TextAlign.Center,
                )
            } else if (mediaUrl.isNullOrBlank()) {
                Text(
                    text = "الحالة دي مش فيها نص ولا صورة.",
                    color = Color.White,
                    fontSize = StatusesSkin.caption,
                    textAlign = TextAlign.Center,
                )
            }
        }
        }
        Text(
            text = StatusesFormat.publishedLine(status.createdAt, status.expiresAt, now),
            fontSize = StatusesSkin.caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("my_status_published"),
        )
    }
}

/** §٢٤ V2: three numbers. Only the first one has a source, and the other two say so. */
@Composable
private fun StatRow(seen: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        StatCard(
            value = StatusesFormat.arabic(seen),
            label = "شاهدوا",
            tag = "my_status_stat_seen",
            modifier = Modifier.weight(1f),
        )
        StatCard(
            value = "—",
            label = "عملوا قلب",
            tag = "my_status_stat_hearts",
            modifier = Modifier.weight(1f),
        )
        StatCard(
            value = "—",
            label = "ردّوا",
            tag = "my_status_stat_replies",
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * One number. The weight comes from the row that places it: `Modifier.weight` is a `RowScope`
 * extension, so a composable that applied it to itself would not compile outside a row.
 */
@Composable
private fun StatCard(value: String, label: String, tag: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(StatusesSkin.statRadius),
        modifier = modifier.testTag(tag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = StatusesSkin.statPaddingHorizontal,
                    vertical = StatusesSkin.statPaddingVertical,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                fontSize = StatusesSkin.statNumber,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                fontSize = StatusesSkin.statLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * §٢٤ V3 wants the list of who saw it. The backend answers a count and no identities, so the block
 * says that in one line rather than drawing an empty list that looks broken.
 */
@Composable
private fun ViewersBlock(seen: Int) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("my_status_viewers"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Space.card),
            verticalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            Text(
                text = StatusesFormat.viewersText(seen),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "السيرفر بيرجع عدد المشاهدات بس، مفيش أسامي ولا إعجابات لسه.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The audience of my status, and the control that changes it.
 *
 * `status_visibility` is a server setting with two values, `friends` and `nobody` (the spec's own
 * spelling, not a translated label). The row shows what the account says, offers the other value,
 * and only moves once the server has taken the change: the view model updates [visibility] after a
 * successful `PATCH /me/settings` and leaves it alone when the server refuses.
 */
@Composable
private fun PrivacyBlock(
    visibility: String?,
    listCount: Int,
    busy: Boolean,
    onChoose: (String) -> Unit,
) {
    val audience = when (visibility) {
        "friends" -> "أصدقائك"
        "nobody" -> "محدش"
        "only" -> if (listCount == 0) "محدش غيرك" else "ناس معيّنين (${StatusesFormat.arabic(listCount)})"
        "friends_except" -> "أصدقائك ما عدا (${StatusesFormat.arabic(listCount)})"
        null -> "لسه مقروش من السيرفر"
        else -> visibility
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("my_status_privacy"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Space.card),
            verticalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "مين يشوف حالتي",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = audience,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("my_status_audience"),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                AudienceChoice(
                    label = "أصدقائك",
                    chosen = visibility == "friends",
                    enabled = !busy,
                    tag = "my_status_audience_friends",
                    onClick = { onChoose("friends") },
                )
                AudienceChoice(
                    label = "محدش",
                    chosen = visibility == "nobody",
                    enabled = !busy,
                    tag = "my_status_audience_nobody",
                    onClick = { onChoose("nobody") },
                )
            }
            // The two list modes the server keeps now. Both open the people picker, because a mode
            // with no names in it is not an audience: «only» with an empty list means nobody but you,
            // and that is a different thing from «nobody», which the row above already offers.
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                AudienceChoice(
                    label = "ما عدا ناس",
                    chosen = visibility == "friends_except",
                    enabled = !busy,
                    tag = "my_status_audience_except",
                    onClick = { onChoose("friends_except") },
                )
                AudienceChoice(
                    label = "ناس معيّنين",
                    chosen = visibility == "only",
                    enabled = !busy,
                    tag = "my_status_audience_only",
                    onClick = { onChoose("only") },
                )
            }
            Text(
                text = if (visibility == "only" || visibility == "friends_except") {
                    "القايمة اللي اخترتها محفوظة في حسابك على السيرفر، وبتتبعت كاملة كل مرة تحفظ."
                } else {
                    "ده إعداد في حسابك على السيرفر، والشاشة دي بتغيّره عن طريق PATCH /me/settings."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One of the two audience values, drawn as a choice rather than a toggle that hides its meaning. */
@Composable
private fun AudienceChoice(
    label: String,
    chosen: Boolean,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled && !chosen,
        modifier = Modifier.testTag(tag),
    ) {
        Text(
            text = if (chosen) "$label ✓" else label,
            color = when {
                chosen -> MaterialTheme.colorScheme.primary
                enabled -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
