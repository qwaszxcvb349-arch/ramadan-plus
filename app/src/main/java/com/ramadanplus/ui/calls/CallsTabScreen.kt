package com.ramadanplus.ui.calls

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.ramadanplus.ui.chat.ChatSurface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.nav.AppDeps

/**
 * المكالمات, drawn to §٢٥ C1–C4.
 *
 * C1 a segmented الكل/الفائتة with a glass pill on the selected one, C2 the create-a-call-link row
 * with a hairline under it, C3 the rows (avatar, name at 16sp, direction and time under it, an info
 * affordance at the far end, missed in the warning colour), C4 the page bar with the title centred
 * and search and new-call actions at the end.
 *
 * Two of the four rows have nothing real behind them on this build, and both say so where they are:
 * the create-link row has no endpoint, and the history comes from a gateway that is not connected
 * until the calls client lands. Neither is drawn as if it worked.
 */
@Composable
fun CallsTabScreen(
    onBack: () -> Unit,
    onOpenNewCall: () -> Unit,
    onOpenDetails: (CallInfo) -> Unit,
    gateway: CallsGateway = NotConnectedCalls,
) {
    val context = LocalContext.current
    val media = remember(context) { AppDeps.media(context) }
    val accounts = remember(context) { AppDeps.data(context).accounts }
    val model: CallsViewModel = viewModel(
        // Named arguments, not a trailing lambda: `factory` takes a gateway, a conversation
        // resolver and a user-id provider, and a trailing lambda binds to the last one whatever the
        // order reads like. That exact mistake cost a CI round on the statuses screen.
        factory = CallsViewModel.factory(
            gateway = gateway,
            myUserIdProvider = {
                (accounts.me() as? DataResult.Success)?.value?.user?.id
            },
        ),
    )
    val state by model.state.collectAsStateWithLifecycle()
    val now = remember(state.history) { System.currentTimeMillis() }

    LaunchedEffect(Unit) { model.loadHistory() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = ChatSurface.listBottomClearance)
            .padding(Space.screen)
            .testTag("screen_calls"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        // §٢٥ C4: the page bar - back, the title in the middle, and the two actions at the far end.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // No back control: المكالمات is a tab root, and «رجوع» here popped the whole messaging
            // mode, which is not what the word promises. The bar has the honest way out.
            Box(Modifier.size(0.dp))
            Text(
                text = "المكالمات",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                // §٢٥ C4 draws search in this bar. The server has no search over calls and there is
                // no screen behind it, so the glyph is drawn inert instead of swallowing a tap, and
                // the line under the link row says why.
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("calls_search"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "بحث في المكالمات، مش متاح",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = CallsSkin.inertAlpha),
                        modifier = Modifier.size(20.dp),
                    )
                }
                TextButton(
                    onClick = onOpenNewCall,
                    modifier = Modifier.testTag("calls_new"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "مكالمة جديدة",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        // The honest state: with the socket down a call cannot arrive, and a tab that stays silent
        // about that is a tab that quietly does not work. Null means nothing has reported yet, so
        // a build with no socket prints nothing at all.
        if (state.socketOpen == false) {
            Row(
                modifier = Modifier.fillMaxWidth().testTag("calls_socket_down"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    // Main, 09:15: «الاتصال بالسيرفر مقفول» is technical noise in a person's face.
                    // The screen still says what is true for them - no calls yet - without the reason.
                    text = "المكالمات لسه مش شغالة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(
                    onClick = { model.resumeRealtime() },
                    modifier = Modifier.testTag("calls_socket_retry"),
                ) { Text("جرّب تاني") }
            }
        }

        // §٢٥ C1: الكل / الفائتة, the selected one on a glass pill.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surface,
                    RoundedCornerShape(CallsSkin.segmentHeight / 2),
                )
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SegmentPill(
                label = "الكل",
                selected = !state.missedOnly,
                tag = "calls_segment_all",
                onClick = { model.setMissedOnly(false) },
                modifier = Modifier.weight(1f),
            )
            SegmentPill(
                label = if (state.missedCount > 0) {
                    "الفائتة " + CallsFormat.arabic(state.missedCount)
                } else {
                    "الفائتة"
                },
                selected = state.missedOnly,
                tag = "calls_segment_missed",
                onClick = { model.setMissedOnly(true) },
                modifier = Modifier.weight(1f),
            )
        }

        // §٢٥ C2: a row with a link affordance and a hairline under it, not a filled button.
        //
        // No endpoint creates a call link, so the row is drawn inert: no tap target, a dimmed glyph
        // and word, and the reason in one line under it. A row that takes a tap and answers nothing
        // reads as a broken app rather than as a feature that is not built.
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CallsSkin.linkRowHeight)
                    .testTag("calls_create_link"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.surface,
                            RoundedCornerShape(CallsSkin.segmentHeight / 2),
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = CallsSkin.inertAlpha),
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = "إنشاء رابط مكالمة",
                    fontSize = CallsSkin.rowName,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = CallsSkin.inertAlpha),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Text(
                // What he cannot do, not what we have not written. «لم يُبنَ بعد» is our build
                // talking to a person; this says the same true thing in his own terms.
                text = "البحث في المكالمات مش متاح لسه، ورابط المكالمة كمان.",
                fontSize = CallsSkin.rowLine,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs).testTag("calls_inert_note"),
            )
        }

        state.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.messageIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.testTag("calls_message"),
            )
        }

        if (state.loadingHistory) {
            Text(
                text = "بنجيب المكالمات…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("calls_loading"),
            )
        }

        state.historyFailed?.let { failed ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text(
                    text = failed,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp).testTag("calls_failed"),
                )
            }
            TextButton(onClick = { model.loadHistory() }, modifier = Modifier.testTag("calls_retry")) {
                Text("جرّب تاني")
            }
        }

        state.shown.forEach { record ->
            CallRow(
                record = record,
                nowMillis = now,
                media = media,
                onOpen = { onOpenDetails(record) },
            )
        }

        if (state.shown.isEmpty() && !state.loadingHistory && state.historyFailed == null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text(
                    text = if (state.missedOnly) {
                        "مفيش مكالمات فائتة."
                    } else {
                        "مفيش مكالمات لسه. أول مكالمة تظهر هنا."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp).testTag("calls_empty"),
                )
            }
        }
    }
}

/** §٢٥ C1: one half of the segmented control. */
@Composable
private fun SegmentPill(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(CallsSkin.segmentHeight)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                },
                RoundedCornerShape(CallsSkin.segmentHeight / 2),
            )
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = CallsSkin.segmentText,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/**
 * §٢٥ C3: one call. The name at 16sp, the direction and the time under it, the info affordance at
 * the far end. A missed call is in the warning colour; everything else is ordinary ink.
 */
@Composable
private fun CallRow(
    record: CallInfo,
    nowMillis: Long,
    media: MediaApi,
    onOpen: () -> Unit,
) {
    val missed = record.directionWord == CallDirection.Missed
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CallsSkin.rowHeight)
            .clickable(onClick = onOpen)
            .testTag("calls_row_${record.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        AvatarCircle(
            url = null,
            media = media,
            size = CallsSkin.rowAvatar,
            fallbackText = record.peerName,
            tag = "calls_row_avatar_${record.id}",
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = record.peerName,
                fontSize = CallsSkin.rowName,
                color = if (missed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onBackground
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = CallsFormat.historyLine(record, nowMillis),
                fontSize = CallsSkin.rowLine,
                color = if (missed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .clickable(onClick = onOpen)
                .padding(horizontal = Space.s, vertical = Space.xs)
                .testTag("calls_row_info_${record.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(CallsSkin.infoGlyph),
            )
        }
    }
}
