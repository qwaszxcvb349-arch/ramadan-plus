package com.ramadanplus.ui.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Videocam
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.nav.AppDeps

/**
 * تفاصيل المكالمة, drawn to §٣٨ D1–D4.
 *
 * D1 the header, D2 the picture, the name and the kind of call with how long it lasted, D3 the three
 * actions (call again, video, message), D4 the participants section.
 *
 * D4 is where the reference and the server disagree, and the screen says so instead of drawing an
 * empty list: the Call object carries `peer` and no participant list and no join times, so a call
 * with one other person shows that one person and a line explaining that the server sends no more.
 * The section header is drawn from the server's own count, which today is always one.
 */
@Composable
fun CallDetailsScreen(
    callId: String,
    onBack: () -> Unit,
    onOpenThread: (conversationId: String) -> Unit,
    onCallStarted: () -> Unit,
    gateway: CallsGateway = NotConnectedCalls,
) {
    val context = LocalContext.current
    val media = remember(context) { AppDeps.media(context) }
    val data = remember(context) { AppDeps.data(context) }
    val accounts = remember(data) { data.accounts }
    val model: CallsViewModel = viewModel(
        factory = CallsViewModel.factory(
            gateway = gateway,
            conversationFor = { userId ->
                when (val answer = data.chat.directConversation(userId)) {
                    is DataResult.Success -> DataResult.Success(answer.value.id)
                    is DataResult.Failure -> DataResult.Failure(answer.error)
                }
            },
            myUserIdProvider = {
                (accounts.me() as? DataResult.Success)?.value?.user?.id
            },
        ),
    )
    val state by model.state.collectAsStateWithLifecycle()

    LaunchedEffect(callId) { model.loadDetails(callId) }
    LaunchedEffect(state.active?.id) { if (state.inCall) onCallStarted() }

    val call = state.details

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Space.screen)
            .testTag("screen_call_details"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        // §٣٨ D1: back and the title.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("call_details_back")) { Text("رجوع") }
            Text(
                text = "تفاصيل المكالمة",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Box(modifier = Modifier.size(1.dp))
        }

        if (state.detailsLoading) {
            Text(
                text = "بنجيب تفاصيل المكالمة…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("call_details_loading"),
            )
        }

        state.detailsFailed?.let { failed ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text(
                    text = failed,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp).testTag("call_details_failed"),
                )
            }
            TextButton(onClick = { model.loadDetails(callId) }, modifier = Modifier.testTag("call_details_retry")) {
                Text("جرّب تاني")
            }
        }

        if (call != null) {
            // §٣٨ D2: the picture, the name, the kind and the length.
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                AvatarCircle(
                    url = null,
                    media = media,
                    size = CallsSkin.detailsAvatar,
                    fallbackText = call.peerName,
                    tag = "call_details_avatar",
                )
                Text(
                    text = call.peerName,
                    fontSize = CallsSkin.detailsName,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("call_details_name"),
                )
                Text(
                    text = CallsFormat.detailsLine(call),
                    fontSize = CallsSkin.rowLine,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("call_details_line"),
                )
            }

            // §٣٨ D3: the three actions.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.l, Alignment.CenterHorizontally),
            ) {
                DetailsAction(
                    icon = Icons.Outlined.Call,
                    label = "اتصال تاني",
                    tag = "call_details_call",
                    enabled = call.peerUserId != null,
                    onClick = {
                        val peer = call.peerUserId
                        if (peer != null) model.callPerson(peer, call.peerName, false)
                    },
                )
                DetailsAction(
                    icon = Icons.Outlined.Videocam,
                    label = "فيديو",
                    tag = "call_details_video",
                    enabled = call.peerUserId != null,
                    onClick = {
                        val peer = call.peerUserId
                        if (peer != null) model.callPerson(peer, call.peerName, true)
                    },
                )
                DetailsAction(
                    icon = Icons.Outlined.Message,
                    label = "رسالة",
                    tag = "call_details_message",
                    onClick = { onOpenThread(call.conversationId) },
                )
            }

            // A call the server sent without a peer id cannot be rung again from here: `POST /calls`
            // names a conversation and the ring is resolved from the other person. Rather than two
            // buttons that take a tap and do nothing, they are dimmed and this line says why.
            if (call.peerUserId == null) {
                Text(
                    text = "المكالمة دي جاية من غير معرّف للطرف التاني، فمش ممكن أعيد الاتصال من هنا؛ " +
                        "«رسالة» بتفتح المحادثة.",
                    fontSize = CallsSkin.rowLine,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().testTag("call_details_peer_note"),
                )
            }

            // §٣٨ D4: the participants the server actually knows about.
            Text(
                text = CallsFormat.participantsTitle(if (call.peerUserId == null) 0 else 1),
                fontSize = CallsSkin.sectionTitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().testTag("call_details_participants"),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(Space.card),
                    verticalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.m),
                    ) {
                        AvatarCircle(
                            url = null,
                            media = media,
                            size = CallsSkin.participantAvatar,
                            fallbackText = call.peerName,
                            tag = "call_details_participant_avatar",
                        )
                        Column {
                            Text(
                                text = call.peerName,
                                fontSize = CallsSkin.participantName,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("call_details_participant_peer"),
                            )
                            Text(
                                text = if (call.direction == "incoming") "الطرف اللي اتصل" else "الطرف اللي اتصلت بيه",
                                fontSize = CallsSkin.participantTime,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        text = "السيرفر بيرجع الطرف التاني بس: مفيش قائمة مشاركين ولا وقت انضمام كل واحد.",
                        fontSize = CallsSkin.participantTime,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("call_details_note"),
                    )
                }
            }
        }
    }
}

/** One of §٣٨ D3's three actions: a circle and a word.
 *
 * [enabled] is false when the call carries no peer id: the action has nothing to ring, so it is drawn
 * dimmed and takes no tap instead of swallowing one.
 */
@Composable
private fun DetailsAction(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(CallsSkin.actionCircle)
                .background(
                    MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.14f else 0.06f),
                    CircleShape,
                )
                .clickable(enabled = enabled, onClick = onClick)
                .testTag(tag),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (enabled) null else "$label، مش متاح",
                tint = MaterialTheme.colorScheme.primary.copy(
                    alpha = if (enabled) 1f else CallsSkin.inertAlpha,
                ),
                modifier = Modifier.size(CallsSkin.controlGlyph),
            )
        }
        Text(
            text = label,
            fontSize = CallsSkin.rowLine,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                alpha = if (enabled) 1f else CallsSkin.inertAlpha,
            ),
        )
    }
}
