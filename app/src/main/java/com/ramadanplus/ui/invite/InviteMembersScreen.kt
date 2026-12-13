package com.ramadanplus.ui.invite

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.Space
import com.ramadanplus.core.design.isolated
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.ui.communities.CommunitiesBar
import com.ramadanplus.ui.communities.CommunitiesColors
import com.ramadanplus.ui.communities.CommunitiesCopy
import com.ramadanplus.ui.communities.CommunitiesNotice
import com.ramadanplus.ui.communities.CommunitiesScaffold
import com.ramadanplus.ui.communities.CommunitiesType
import com.ramadanplus.ui.communities.QuietAction
import com.ramadanplus.ui.communities.RowCard
import com.ramadanplus.ui.communities.RowChevron
import com.ramadanplus.ui.communities.SectionLabel
import com.ramadanplus.ui.communities.communitiesColors
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.nav.AppDeps

/**
 * §37 I1-I3 (frames 240/241): one group's invitation.
 *
 * I1 is the link and what it is worth, I2 is the share row, and I3 is the list of people who could
 * be added. Two of the reference's claims do not survive contact with this app's server, and both
 * are said out loud rather than drawn as if they were true:
 *
 *  - the link lives on our own domain (`ramadan.plus/j/...`, §37 says so explicitly) and the app has
 *    no deep link that opens it, so the row says the code at the end is what the app accepts;
 *  - the reference's "valid for 3 days" belongs to WhatsApp's SMS invitation. This service's join
 *    code has no expiry at all - only rotating it retires one - so the line under the link says
 *    that instead of a three-day promise nothing enforces.
 */
@Composable
fun InviteMembersScreen(groupId: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val colors = communitiesColors()
    val copy = InviteCopy.current()
    val type = CommunitiesType(copy.arabic)
    val shared = CommunitiesCopy(copy.arabic)
    val scope = rememberCoroutineScope()
    val media = remember(context) { AppDeps.media(context) }
    val model = remember(context, groupId) {
        val data = AppDeps.data(context)
        InviteMembersModel(
            groups = data.groups,
            friendsApi = data.friends,
            groupId = groupId,
            scope = scope,
        )
    }

    LaunchedEffect(model) { model.load() }

    CommunitiesScaffold(
        colors = colors,
        tag = "invite_members",
        bar = {
            CommunitiesBar(
                colors = colors,
                copy = shared,
                type = type,
                title = copy.inviteMembers,
                onBack = onClose,
                backTag = "invite_members_close",
                leading = Icons.Outlined.Close,
            )
        },
    ) {
        val failed = model.failed
        if (failed != null) {
            CommunitiesNotice(
                text = copy.errorLabel(failed),
                isError = true,
                colors = colors,
                type = type,
                tag = "invite_members_failed",
                retryLabel = copy.retry,
                onRetry = { model.load() },
            )
        } else {
            InviteMembersBody(
                model = model,
                copy = copy,
                colors = colors,
                type = type,
                context = context,
                media = media,
            )
        }
    }
}

/**
 * Everything the page draws once the group has arrived: I1, I2 and I3.
 *
 * Split out so the failed read above is one `if` rather than an early return out of a composable
 * lambda, which is the kind of thing that compiles today and surprises somebody later.
 */
@Composable
private fun InviteMembersBody(
    model: InviteMembersModel,
    copy: InviteCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    context: Context,
    media: MediaApi,
) {
        LinkCard(model = model, copy = copy, colors = colors, type = type)

        // I2: the share row, on its own, the way the reference draws it under the link.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = model.inviteLink != null) {
                    val link = model.inviteLink ?: return@clickable
                    sharePlainText(
                        context = context,
                        chooserTitle = copy.shareLinkTitle,
                        body = InviteFormat.shareInviteText(
                            arabic = copy.arabic,
                            groupName = model.groupName,
                            link = link,
                            joinCode = model.joinCode.orEmpty(),
                        ),
                    )
                }
                .padding(horizontal = InviteSkin.screenEdge, vertical = Space.m)
                .testTag("invite_members_share"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Link,
                contentDescription = null,
                tint = if (model.inviteLink != null) colors.iconInk else colors.tertiaryText,
                modifier = Modifier.width(20.dp),
            )
            Spacer(Modifier.width(Space.m))
            Text(
                text = copy.shareLink,
                style = TextStyle(fontSize = type.rowName, fontWeight = FontWeight.Medium),
                color = if (model.inviteLink != null) colors.primaryText else colors.tertiaryText,
                modifier = Modifier.weight(1f),
            )
            if (model.inviteLink != null) RowChevron(colors = colors)
        }

        model.actionError?.let { error ->
            CommunitiesNotice(
                text = copy.errorLabel(error),
                isError = true,
                colors = colors,
                type = type,
                tag = "invite_members_error",
            )
        }

        SectionLabel(text = copy.friendsSection, colors = colors, type = type)
        when {
            model.loading -> Text(
                text = copy.loading,
                style = TextStyle(fontSize = type.secondary),
                color = colors.secondaryText,
                modifier = Modifier
                    .padding(horizontal = InviteSkin.screenEdge)
                    .testTag("invite_members_loading"),
            )

            model.invitable.isEmpty() -> Text(
                text = copy.noFriends,
                style = TextStyle(fontSize = type.secondary),
                color = colors.secondaryText,
                modifier = Modifier
                    .padding(horizontal = InviteSkin.screenEdge)
                    .testTag("invite_members_empty"),
            )

            else -> model.invitable.forEach { person ->
                FriendRow(
                    person = person,
                    media = media,
                    busy = person.id in model.busyIds,
                    invited = person.id in model.invitedIds,
                    dropped = person.id in model.droppedIds,
                    copy = copy,
                    colors = colors,
                    type = type,
                    onInvite = { model.invite(person.id) },
                )
            }
        }

        Text(
            text = copy.smsNotFromApp,
            style = TextStyle(fontSize = type.micro),
            color = colors.tertiaryText,
            modifier = Modifier
                .padding(horizontal = InviteSkin.screenEdge, vertical = Space.m)
                .testTag("invite_members_sms_note"),
        )
        Spacer(Modifier.height(Space.xl))
}

/** I1: the link, the code inside it, and the line that says how long it is worth anything. */
@Composable
private fun LinkCard(
    model: InviteMembersModel,
    copy: InviteCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
) {
    val context = LocalContext.current
    val link = model.inviteLink
    RowCard(
        colors = colors,
        modifier = Modifier.padding(horizontal = InviteSkin.screenEdge, vertical = Space.m),
    ) {
        Column(modifier = Modifier.padding(Space.l)) {
            Text(
                text = copy.inviteLink,
                style = TextStyle(fontSize = type.small, fontWeight = FontWeight.SemiBold),
                color = colors.secondaryText,
            )
            if (link == null) {
                Text(
                    text = copy.inviteCodeUnavailable,
                    style = TextStyle(fontSize = type.secondary),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = Space.xs).testTag("invite_members_no_code"),
                )
            } else {
                SelectionContainer {
                    Text(
                        text = isolated(link),
                        style = TextStyle(fontSize = type.body),
                        color = colors.primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = Space.xs).testTag("invite_members_link"),
                    )
                }
                Text(
                    text = InviteFormat.isolatedCode(model.joinCode.orEmpty()),
                    style = TextStyle(fontSize = type.rowName, fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText,
                    modifier = Modifier.padding(top = Space.xs).testTag("invite_members_code"),
                )
                Text(
                    text = copy.linkLifetime,
                    style = TextStyle(fontSize = type.micro),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = Space.xs).testTag("invite_members_lifetime"),
                )
                Text(
                    text = copy.linkNotOpenable,
                    style = TextStyle(fontSize = type.micro),
                    color = colors.tertiaryText,
                    modifier = Modifier.padding(top = Space.xxs).testTag("invite_members_link_note"),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                    modifier = Modifier.padding(top = Space.sm),
                ) {
                    QuietAction(
                        text = copy.copyLink,
                        onClick = {
                            InviteClipboard.copy(context = context, label = copy.inviteLink, text = link)
                        },
                        colors = colors,
                        type = type,
                        tag = "invite_members_copy_link",
                    )
                    QuietAction(
                        text = copy.copyCode,
                        onClick = {
                            InviteClipboard.copy(
                                context = context,
                                label = copy.copyCode,
                                text = InviteFormat.grouped(model.joinCode.orEmpty()),
                            )
                        },
                        colors = colors,
                        type = type,
                        tag = "invite_members_copy_code",
                    )
                }
            }
        }
    }
}

/** I3: one friend, and the one thing that can be done about them. */
@Composable
private fun FriendRow(
    person: PublicUser,
    media: MediaApi,
    busy: Boolean,
    invited: Boolean,
    dropped: Boolean,
    copy: InviteCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    onInvite: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = InviteSkin.screenEdge, vertical = Space.sm)
            .testTag("invite_members_row_${person.id}"),
    ) {
        AvatarCircle(
            url = person.avatarUrl,
            media = media,
            size = 44.dp,
            fallbackText = person.displayName,
            tag = "invite_members_avatar_${person.id}",
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = Space.m)) {
            Text(
                text = person.displayName,
                style = TextStyle(fontSize = type.rowName, fontWeight = FontWeight.Medium),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            person.username?.let { username ->
                Text(
                    text = "@$username",
                    style = TextStyle(fontSize = type.micro),
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (dropped) {
                Text(
                    text = copy.inviteDropped,
                    style = TextStyle(fontSize = type.micro),
                    color = colors.danger,
                    modifier = Modifier.testTag("invite_members_dropped_${person.id}"),
                )
            }
        }
        InviteAction(
            label = when {
                invited -> copy.invited
                busy -> copy.loading
                else -> copy.invite
            },
            enabled = !invited && !busy,
            colors = colors,
            type = type,
            tag = "invite_members_invite_${person.id}",
            onClick = onInvite,
        )
    }
}

/** The row's action: the accent while it can be pressed, the quiet grey once it has been. */
@Composable
private fun InviteAction(
    label: String,
    enabled: Boolean,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(32.dp)
            .background(if (enabled) colors.accent else colors.surface, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Space.m)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = type.small, fontWeight = FontWeight.SemiBold),
            color = if (enabled) colors.onAccent else colors.secondaryText,
            maxLines = 1,
        )
    }
}
