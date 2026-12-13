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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.nav.AppDeps

/**
 * مكالمة جديدة, drawn to §٣٥ C1–C4.
 *
 * C1 a header with a back action and the title, C2 a search field, C3 one card with two rows (a new
 * contact, a new group call), C4 «مكالمات متكررة» over three rows and «كل جهات الاتصال» below in
 * alphabetical order.
 *
 * The contacts come from the friends list the app already has, and the recurrent section comes from
 * the call history - which is empty on a build with no calls client, so that section hides itself
 * rather than showing a heading with nothing under it.
 *
 * One addition the reference does not draw: the «صوتي / فيديو» switch at the top. Without it a video
 * call has no way to start from this screen, because the reference's rows carry no per-row video
 * action. It is drawn as a small segment, not as a new screen.
 */
@Composable
fun NewCallScreen(
    onBack: () -> Unit,
    onOpenGroup: () -> Unit,
    onCallStarted: () -> Unit,
    gateway: CallsGateway = NotConnectedCalls,
) {
    val context = LocalContext.current
    val media = remember(context) { AppDeps.media(context) }
    val data = remember(context) { AppDeps.data(context) }
    val accounts = remember(context) { data.accounts }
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

    var query by remember { mutableStateOf("") }
    var video by remember { mutableStateOf(false) }
    var contacts by remember { mutableStateOf<List<PublicUser>>(emptyList()) }
    var contactsLoading by remember { mutableStateOf(true) }
    var contactsFailed by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        model.loadHistory()
        when (val answer = data.friends.friends()) {
            is DataResult.Success -> {
                contacts = answer.value.items
                contactsLoading = false
            }
            is DataResult.Failure -> {
                contactsLoading = false
                contactsFailed = "مش قادر أجيب جهات الاتصال دلوقتي."
            }
        }
    }

    // A ring that the gateway refused leaves the phase at Idle and puts the reason in the message;
    // only a real receipt moves the phase, and that is what opens the call screen.
    LaunchedEffect(state.active?.id) {
        if (state.inCall) onCallStarted()
    }

    val shown = remember(contacts, query) {
        val needle = query.trim()
        val filtered = if (needle.isEmpty()) {
            contacts
        } else {
            contacts.filter { user ->
                user.displayName.contains(needle, ignoreCase = true) ||
                    (user.username ?: "").contains(needle, ignoreCase = true)
            }
        }
        filtered.sortedBy { CallsFormat.sectionLetter(it.displayName) + it.displayName }
    }
    val recent = remember(state.history) {
        state.history.take(3)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Space.screen)
            .testTag("screen_new_call"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        // §٣٥ C1: back and the title.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("new_call_back")) { Text("رجوع") }
            Text(
                text = "مكالمة جديدة",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            // The mode switch, in the place a header action would sit.
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ModeChip(
                    label = "صوتي",
                    selected = !video,
                    tag = "new_call_mode_voice",
                    onClick = { video = false },
                )
                ModeChip(
                    label = "فيديو",
                    selected = video,
                    tag = "new_call_mode_video",
                    onClick = { video = true },
                )
            }
        }

        // §٣٥ C2: the search field. It searches the two fields the screen actually filters on -
        // the display name and the username - so it does not promise a phone number it cannot match.
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            label = { Text("ابحث بالاسم أو اسم المستخدم") },
            modifier = Modifier.fillMaxWidth().testTag("new_call_search"),
        )

        // §٣٥ C3: one card, two rows.
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(CallsSkin.cardRadius),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                ActionRow(
                    icon = Icons.Outlined.PersonAdd,
                    label = "جهة اتصال جديدة",
                    tag = "new_call_new_contact",
                    enabled = false,
                    onClick = { },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                ActionRow(
                    icon = Icons.Outlined.Group,
                    label = "مكالمة جماعية جديدة",
                    tag = "new_call_group",
                    onClick = onOpenGroup,
                )
            }
        }

        // The reference's first card row has no screen behind it in this build (§36's new-contact
        // screen is not started), so it is drawn inert and the line below says why.
        Text(
            text = "«جهة اتصال جديدة» مش مبني لسه؛ الشاشة دي بتختار من أصحابك بس.",
            fontSize = CallsSkin.rowLine,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("new_call_new_contact_note"),
        )

        state.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.messageIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.testTag("new_call_message"),
            )
        }

        // §٣٥ C4a: «مكالمات متكررة», only when there is a history to draw from.
        if (recent.isNotEmpty()) {
            Text(
                text = "مكالمات متكررة",
                fontSize = CallsSkin.sectionTitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            recent.forEach { record ->
                ContactRow(
                    name = record.peerName,
                    subtitle = CallsFormat.directionWord(record.directionWord),
                    avatarUrl = null,
                    media = media,
                    tag = "new_call_recent_${record.id}",
                    onClick = {
                        record.peerUserId?.let { id -> model.callPerson(id, record.peerName, video) }
                    },
                )
            }
        }

        // §٣٥ C4b: everybody, alphabetical.
        Text(
            text = "كل جهات الاتصال",
            fontSize = CallsSkin.sectionTitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (contactsLoading) {
            Text(
                text = "بنجيب جهات الاتصال…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("new_call_contacts_loading"),
            )
        }
        contactsFailed?.let { failed ->
            Text(
                text = failed,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("new_call_contacts_failed"),
            )
        }
        shown.forEach { user ->
            ContactRow(
                name = user.displayName,
                subtitle = user.username?.let { "@$it" }.orEmpty(),
                avatarUrl = user.avatarUrl,
                media = media,
                tag = "new_call_contact_${user.id}",
                onClick = { model.callPerson(user.id, user.displayName, video) },
            )
        }
        if (!contactsLoading && contactsFailed == null && shown.isEmpty()) {
            Text(
                text = "مفيش حد مطابق.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("new_call_empty"),
            )
        }
    }
}

/** One of the two call kinds. */
@Composable
private fun ModeChip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(CallsSkin.segmentHeight)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                RoundedCornerShape(CallsSkin.segmentHeight / 2),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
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

/** One row of the §٣٥ C3 card.
 *
 * [enabled] is false for a row whose screen does not exist yet: it takes no tap and is drawn dimmed,
 * with its reason in one line under the card.
 */
@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CallsSkin.cardRowHeight)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Space.m)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(
                alpha = if (enabled) 1f else CallsSkin.inertAlpha,
            ),
            modifier = Modifier.size(CallsSkin.infoGlyph),
        )
        Text(
            text = label,
            fontSize = CallsSkin.rowName,
            color = MaterialTheme.colorScheme.onBackground.copy(
                alpha = if (enabled) 1f else CallsSkin.inertAlpha,
            ),
        )
    }
}

/** A person, with their picture and their second line. */
@Composable
internal fun ContactRow(
    name: String,
    subtitle: String,
    avatarUrl: String?,
    media: MediaApi,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CallsSkin.rowHeight)
            .clickable(onClick = onClick)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        AvatarCircle(
            url = avatarUrl,
            media = media,
            size = CallsSkin.rowAvatar,
            fallbackText = name,
            tag = "${tag}_avatar",
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = name,
                fontSize = CallsSkin.rowName,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    fontSize = CallsSkin.rowLine,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
