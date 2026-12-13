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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.delay

/**
 * داخل المكالمة, drawn to §٢٥ E1–E4.
 *
 * E1 the other person's picture large in the middle with the name under it and a small status line,
 * E2 the timer in latin digits forced left-to-right so it cannot reorder inside an Arabic layout, E3
 * the 3×2 grid (speaker, video, mute above; message, more, end call below, the end call red and
 * heavier than the rest), E4 a glass surface rather than a flat picture.
 *
 * Every word about the call comes from [CallInfo], which comes from the server: `ringing` says
 * «بيرن…», `answered` says «متصل» and starts the timer from `answered_at`, `missed` says «مردش».
 * Nothing here computes a timeout, and nothing starts a clock on a button press.
 *
 * A call that is ringing *at me* needs two answers the reference does not draw (the incoming screen
 * is a gap in its inventory), so it gets two: رد and رفض. A call that is ringing *from me* gets
 * إلغاء. The 3×2 grid belongs to a call the server says is answered.
 *
 * The one quiet line under the controls says the thing the screen depends on: the status is
 * signalling status, and media is not verified on this build.
 */
@Composable
fun InCallScreen(
    onClose: () -> Unit,
    gateway: CallsGateway = NotConnectedCalls,
) {
    val context = LocalContext.current
    val media = remember(context) { AppDeps.media(context) }
    val accounts = remember(context) { AppDeps.data(context).accounts }
    val model: CallsViewModel = viewModel(
        factory = CallsViewModel.factory(
            gateway = gateway,
            conversationFor = { userId ->
                val chat = AppDeps.data(context).chat
                when (val answer = chat.directConversation(userId)) {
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
    var speakerOn by remember { mutableStateOf(false) }
    var videoOn by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }

    // No call on screen means the host should take this screen down.
    LaunchedEffect(state.active) {
        if (state.active == null) onClose()
    }

    // The contract asks for this one read: the socket may deliver the ring and then drop, so the
    // screen asks the server what the call is on open. One read, not a poll.
    LaunchedEffect(state.active?.id) {
        if (state.active != null) model.refreshActive()
    }

    // The clock. Only an answered call has a start to count from.
    LaunchedEffect(state.active?.state) {
        if (state.active?.isAnswered == true) {
            while (true) {
                model.tick()
                delay(1_000)
            }
        }
    }

    val call = state.active
    val name = call?.peerName.orEmpty()
    val statusLine = call?.let { CallsFormat.stateWord(it) }.orEmpty()
    val incomingRing = call != null && call.isRinging && call.direction == "incoming"
    val outgoingRing = call != null && call.isRinging && call.direction != "incoming"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(Space.screen)
            .testTag("screen_call"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // §٢٥ E1: the picture, the name, the status line.
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                AvatarCircle(
                    url = null,
                    media = media,
                    size = CallsSkin.callAvatar,
                    fallbackText = name,
                    tag = "call_avatar",
                )
                Text(
                    text = name,
                    fontSize = CallsSkin.callName,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("call_name"),
                )
                Text(
                    text = statusLine,
                    fontSize = CallsSkin.callStatusLine,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("call_status"),
                )
                // §٢٥ E2: latin digits, forced left-to-right.
                if (call?.isAnswered == true) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = CallsFormat.timer(state.elapsedSeconds),
                            fontSize = CallsSkin.callTimer,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.testTag("call_timer"),
                        )
                    }
                }
            }
        }

        state.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.messageIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("call_message"),
            )
        }

        when {
            call == null -> Unit
            call.isOver -> TextButton(onClick = onClose, modifier = Modifier.testTag("call_close")) {
                Text("تمام")
            }
            incomingRing -> Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CallsSkin.controlGap, Alignment.CenterHorizontally),
            ) {
                BigButton(
                    icon = Icons.Outlined.Call,
                    label = "رد",
                    colour = MaterialTheme.colorScheme.primary,
                    tag = "call_answer",
                    onClick = { model.answer() },
                )
                BigButton(
                    icon = Icons.Outlined.CallEnd,
                    label = "رفض",
                    colour = MaterialTheme.colorScheme.error,
                    tag = "call_decline",
                    onClick = { model.decline() },
                )
            }
            outgoingRing -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                BigButton(
                    icon = Icons.Outlined.CallEnd,
                    label = "إلغاء",
                    colour = MaterialTheme.colorScheme.error,
                    tag = "call_end",
                    onClick = { model.decline() },
                )
            }
            else -> {
                // §٢٥ E3: three above, three below, the end call red and heavier than the rest.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(CallsSkin.controlGap, Alignment.CenterHorizontally),
                ) {
                    CallControl(
                        icon = Icons.Outlined.VolumeUp,
                        label = "مكبر الصوت",
                        on = speakerOn,
                        tag = "call_control_speaker",
                        onClick = { speakerOn = !speakerOn },
                    )
                    CallControl(
                        icon = Icons.Outlined.Videocam,
                        label = "فيديو",
                        on = videoOn,
                        tag = "call_control_video",
                        onClick = { videoOn = !videoOn },
                    )
                    CallControl(
                        icon = Icons.Outlined.Mic,
                        label = "كتم",
                        on = muted,
                        tag = "call_control_mute",
                        onClick = { muted = !muted },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(CallsSkin.controlGap, Alignment.CenterHorizontally),
                ) {
                    CallControl(
                        icon = Icons.Outlined.Message,
                        label = "رسالة",
                        on = false,
                        tag = "call_control_message",
                        enabled = false,
                        onClick = { },
                    )
                    CallControl(
                        icon = Icons.Outlined.MoreHoriz,
                        label = "المزيد",
                        on = false,
                        tag = "call_control_more",
                        enabled = false,
                        onClick = { },
                    )
                    BigButton(
                        icon = Icons.Outlined.CallEnd,
                        label = "إنهاء",
                        colour = MaterialTheme.colorScheme.error,
                        tag = "call_end",
                        onClick = { model.hangUp() },
                    )
                }
            }
        }

        if (call != null && !call.isOver) {
            // The one quiet line: what this screen can and cannot promise. The three toggles above
            // change their own dress and nothing else, because the call's audio is not wired to
            // them on this build; saying so is the only honest thing to draw next to them.
            Text(
                text = "الحالة اللي فوق جاية من إشارات السيرفر. الصوت والفيديو مش متوصلين في النسخة دي، " +
                    "فـ«مكبر الصوت» و«فيديو» و«كتم» بيغيّروا شكلهم بس، و«رسالة» و«المزيد» مش مبنيين لسه.",
                fontSize = CallsSkin.rowLine,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("call_note"),
            )
        }
    }
}

/** One round control from §٢٥ E3, with its word under it.
 *
 * [enabled] is false for the two controls the reference draws and this build has no route for
 * (رسالة, المزيد). An inert control is drawn dimmed and takes no tap: a circle that looks live and
 * answers nothing is worse than a dimmed one with the reason in the note line below.
 */
@Composable
private fun CallControl(
    icon: ImageVector,
    label: String,
    on: Boolean,
    tag: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(CallsSkin.controlCircle)
                .background(
                    when {
                        !enabled -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f)
                        on -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                    },
                    CircleShape,
                )
                .clickable(enabled = enabled, onClick = onClick)
                .testTag(tag),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (enabled) null else "$label، مش متاح",
                tint = when {
                    !enabled -> MaterialTheme.colorScheme.onBackground.copy(alpha = CallsSkin.inertAlpha)
                    on -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onBackground
                },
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

/** The heavier circle: answer, decline, end. §٢٥ E3 gives the end call its own weight. */
@Composable
private fun BigButton(
    icon: ImageVector,
    label: String,
    colour: androidx.compose.ui.graphics.Color,
    tag: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(CallsSkin.endCircle)
                .background(colour, CircleShape)
                .clickable(onClick = onClick)
                .testTag(tag),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(CallsSkin.controlGlyph),
            )
        }
        Text(text = label, fontSize = CallsSkin.rowLine, color = colour)
    }
}
