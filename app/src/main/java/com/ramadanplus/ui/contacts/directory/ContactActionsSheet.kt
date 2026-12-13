package com.ramadanplus.ui.contacts.directory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ramadanplus.ui.chat.ChatAvatar
import com.ramadanplus.ui.chat.media.MediaLanguage
import com.ramadanplus.ui.groups.GlassCircleButton
import com.ramadanplus.ui.groups.GroupsDivider
import com.ramadanplus.ui.groups.GroupsSkin
import com.ramadanplus.ui.groups.groupsColors

/**
 * What a call row can do in this build.
 *
 * It is a value rather than a boolean because the two cases are not "on and off": a call row is
 * either a control with a real starter behind it, or a status row with the reason it cannot start.
 * The default is the second, so a screen that forgets to pass a starter draws the truth instead of
 * a button that swallows the tap.
 */
sealed interface CallAvailability {
    data object NotWired : CallAvailability
    data class Wired(val onStart: (video: Boolean) -> Unit) : CallAvailability
}

/**
 * §32 P3 and §35 C4's row actions, as a sheet: message, voice call, video call, and the person's
 * page.
 *
 * Three rows do something real. Message opens the conversation (the shell resolves the direct
 * conversation from a user id, which the server makes idempotent); the person's page is the app's
 * existing profile screen; and the call rows are buttons only when a starter was passed in.
 *
 * With no starter - which is this build - the two call rows are drawn as status rows carrying the
 * reason, exactly as `ContactInfoScreen` and `GroupDetailScreen` already draw theirs. A call rings a
 * conversation and reaches the other phone through a socket no adapter here owns
 * (`docs/CALLS_ADAPTER_PLAN.md`), so the row says it would not ring rather than starting a call that
 * goes nowhere.
 */
@Composable
fun ContactActionsSheet(
    person: DirectoryPerson,
    language: MediaLanguage,
    onClose: () -> Unit,
    onMessage: () -> Unit,
    onViewInfo: () -> Unit,
    calls: CallAvailability = CallAvailability.NotWired,
) {
    val colors = groupsColors()
    val scrim = remember { MutableInteractionSource() }
    val sheet = remember { MutableInteractionSource() }
    val name = DirectoryPeople.label(person, DirectoryCopy.unknownName(language))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            .clickable(interactionSource = scrim, indication = null, onClick = onClose)
            .testTag("contact_actions_scrim"),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.canvas, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                // A tap inside the sheet must not reach the scrim behind it, or the sheet closes
                // every time somebody misses a row.
                .clickable(interactionSource = sheet, indication = null) { }
                .padding(horizontal = GroupsSkin.screenEdge, vertical = 16.dp)
                .testTag("contact_actions_sheet"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChatAvatar(
                    title = name,
                    conversationId = person.id,
                    avatarUrl = person.avatarUrl,
                    size = GroupsSkin.rowAvatar,
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        text = name,
                        style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    person.username?.let { handle ->
                        Text(
                            text = "@$handle",
                            style = TextStyle(fontSize = GroupsSkin.rowMetaSize),
                            color = colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                GlassCircleButton(
                    diameter = GroupsSkin.glassCircle,
                    tag = "contact_actions_close",
                    onClick = onClose,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = DirectoryCopy.close(language),
                        tint = colors.primaryText,
                        modifier = Modifier.size(GroupsSkin.barGlyph),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            GroupsDivider()

            ActionRow(
                icon = Icons.Outlined.Message,
                title = DirectoryCopy.message(language),
                tag = "contact_action_message",
                onClick = onMessage,
            )

            when (calls) {
                is CallAvailability.Wired -> {
                    ActionRow(
                        icon = Icons.Outlined.Phone,
                        title = DirectoryCopy.voiceCall(language),
                        tag = "contact_action_voice",
                        onClick = { calls.onStart(false) },
                    )
                    ActionRow(
                        icon = Icons.Outlined.Videocam,
                        title = DirectoryCopy.videoCall(language),
                        tag = "contact_action_video",
                        onClick = { calls.onStart(true) },
                    )
                }

                CallAvailability.NotWired -> {
                    CallStatusRow(
                        icon = Icons.Outlined.Phone,
                        title = DirectoryCopy.voiceCall(language),
                        reason = DirectoryCopy.callUnavailable(language),
                        tag = "contact_action_voice_unavailable",
                    )
                    CallStatusRow(
                        icon = Icons.Outlined.Videocam,
                        title = DirectoryCopy.videoCall(language),
                        reason = DirectoryCopy.callUnavailable(language),
                        tag = "contact_action_video_unavailable",
                    )
                }
            }

            ActionRow(
                icon = Icons.Outlined.Info,
                title = DirectoryCopy.viewInfo(language),
                tag = "contact_action_info",
                onClick = onViewInfo,
            )
        }
    }
}

/** One row that does something: the icon at the reading edge, the label, and the whole row a target. */
@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = groupsColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag(tag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.iconInk,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = title,
            style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

/**
 * One row that cannot do anything yet, and says why.
 *
 * It is not clickable and its label is the second text colour rather than the first, so it reads as
 * a statement instead of a control. The reason sits under the label in the small type, because a
 * person who wanted to call deserves the sentence and not a grey row.
 */
@Composable
private fun CallStatusRow(
    icon: ImageVector,
    title: String,
    reason: String,
    tag: String,
) {
    val colors = groupsColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .testTag(tag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.tertiaryText,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = title,
                style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = reason,
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.tertiaryText,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
