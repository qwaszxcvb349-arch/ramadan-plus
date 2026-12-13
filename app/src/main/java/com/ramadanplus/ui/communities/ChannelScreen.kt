package com.ramadanplus.ui.communities

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ramadanplus.core.design.Space

/**
 * §35, 230/231: one channel.
 *
 * The header carries the way back, the channel's avatar, its name with the verification mark when it
 * has one, the follower count and the overflow (K1). Under it, the updates: text, a picture when the
 * update has one, the reaction bar under it with the time at the far end (K2), and a link preview
 * with the domain above the link's own title (K3).
 *
 * There is no composer, and that is deliberate rather than missing: §35 says a channel is answered
 * with emoji reactions and polls, never with a text box, so a text field here would promise something
 * the feature does not do. The reaction bar is sorted by count with the largest first, which is §37's
 * correction to the frame.
 */
@Composable
fun ChannelScreen(
    channelId: String,
    onOpenInfo: () -> Unit,
    onBack: () -> Unit,
    source: CommunitiesSource = CommunitiesSource.Unavailable,
) {
    val copy = CommunitiesCopy.current()
    val colors = communitiesColors()
    val type = remember(copy.arabic) { CommunitiesType(copy.arabic) }
    val scope = rememberCoroutineScope()
    val store = remember(source, scope) { CommunitiesStore(source, scope) }
    var menu by remember { mutableStateOf(false) }
    val state = store.channel
    val headerPage = (state as? ReadState.Ready<ChannelPage>)?.value

    LaunchedEffect(store, channelId) { store.loadChannel(channelId) }

    CommunitiesScaffold(
        colors = colors,
        tag = "screen_channel",
        bar = {
            ChannelHeader(
                page = headerPage,
                copy = copy,
                colors = colors,
                type = type,
                onBack = onBack,
                menu = menu,
                onMenuChange = { menu = it },
                onOpenInfo = onOpenInfo,
            )
        },
    ) {
        when (state) {
            ReadState.Loading -> Text(
                text = copy.loading,
                style = TextStyle(fontSize = type.secondary),
                color = colors.secondaryText,
                modifier = Modifier
                    .padding(horizontal = CommunitiesSkin.screenEdge, vertical = Space.l)
                    .testTag("channel_loading"),
            )
            is ReadState.Failed -> CommunitiesNotice(
                text = copy.errorLabel(state.error),
                isError = true,
                colors = colors,
                type = type,
                tag = "channel_error",
                retryLabel = copy.retry,
                onRetry = { store.loadChannel(channelId) },
            )
            is ReadState.Ready -> {
                val page = state.value
                if (page.updates.isEmpty()) {
                    Text(
                        text = copy.noUpdates,
                        style = TextStyle(fontSize = type.secondary),
                        color = colors.secondaryText,
                        modifier = Modifier
                            .padding(horizontal = CommunitiesSkin.screenEdge, vertical = Space.l)
                            .testTag("channel_empty"),
                    )
                } else {
                    val now = remember(page) { System.currentTimeMillis() }
                    page.updates.forEach { update ->
                        ChannelUpdateCard(
                            update = update,
                            nowMillis = now,
                            copy = copy,
                            colors = colors,
                            type = type,
                        )
                        Spacer(Modifier.height(Space.m))
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.xl))
    }
}

/** §35 K1: the header is the channel's identity, not a page title, so the name sits beside the avatar. */
@Composable
private fun ChannelHeader(
    page: ChannelPage?,
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    onBack: () -> Unit,
    menu: Boolean,
    onMenuChange: (Boolean) -> Unit,
    onOpenInfo: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CommunitiesSkin.barHeight)
            .padding(horizontal = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarAction(
            icon = backIcon(),
            contentDescription = copy.back,
            onClick = onBack,
            tint = colors.iconInk,
            tag = "channel_back",
        )
        if (page != null) {
            SquareAvatar(
                name = page.summary.name,
                imageUrl = page.summary.avatarUrl,
                size = 36.dp,
                colors = colors,
                tag = "channel_header_avatar",
            )
            Spacer(Modifier.width(CommunitiesSkin.rowGap))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = page.summary.name,
                        style = TextStyle(fontSize = type.title, fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // `fill = false` keeps the name as wide as it needs and no wider, so the
                        // verification mark beside it is never pushed off the bar.
                        modifier = Modifier.weight(1f, fill = false).testTag("channel_title"),
                    )
                    if (page.summary.verified) {
                        Spacer(Modifier.width(Space.xs))
                        VerifiedMark(colors = colors, label = copy.verified)
                    }
                }
                Text(
                    text = copy.followersLine(page.summary.followerCount),
                    style = TextStyle(fontSize = type.micro),
                    color = colors.secondaryText,
                    maxLines = 1,
                    modifier = Modifier.testTag("channel_followers"),
                )
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        Box {
            BarAction(
                icon = Icons.Outlined.MoreVert,
                contentDescription = copy.more,
                onClick = { onMenuChange(true) },
                tint = colors.iconInk,
                tag = "channel_more",
            )
            DropdownMenu(expanded = menu, onDismissRequest = { onMenuChange(false) }) {
                DropdownMenuItem(
                    text = { Text(copy.channelInfo, style = TextStyle(fontSize = type.body)) },
                    onClick = {
                        onMenuChange(false)
                        onOpenInfo()
                    },
                    modifier = Modifier.testTag("channel_menu_info"),
                )
            }
        }
    }
}

/** One update: its text, its picture, its link preview, then the reactions and the time. */
@Composable
private fun ChannelUpdateCard(
    update: ChannelUpdate,
    nowMillis: Long,
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
) {
    RowCard(
        colors = colors,
        modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge).testTag("channel_update_${update.id}"),
    ) {
        Column(modifier = Modifier.padding(Space.l)) {
            Text(
                text = update.text,
                style = TextStyle(fontSize = type.body, lineHeight = type.bodyLine),
                color = colors.primaryText,
            )
            val imageUrl = update.imageUrl
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Space.m)
                        .height(180.dp)
                        .clip(RoundedCornerShape(Space.m))
                        .testTag("channel_update_image_${update.id}"),
                )
            }
            update.link?.let { link ->
                LinkPreview(link = link, colors = colors, type = type, tag = "channel_update_link_${update.id}")
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ReactionBar(reactions = update.reactions, copy = copy, colors = colors, type = type)
                Spacer(Modifier.weight(1f))
                Text(
                    text = copy.timeLabel(CommunitiesFormat.relativeBucket(nowMillis, update.atMillis)),
                    style = TextStyle(fontSize = type.micro),
                    color = colors.secondaryText,
                    modifier = Modifier.testTag("channel_update_time_${update.id}"),
                )
            }
        }
    }
}

/**
 * §35 K2 and §37: the reactions on an update, largest first, the heart in its own red and the like in
 * the icon ink.
 */
@Composable
private fun ReactionBar(
    reactions: List<ChannelReaction>,
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
        CommunitiesFormat.sortReactions(reactions).forEach { reaction ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (reaction.kind) {
                    ChannelReactionKind.Heart -> Text(
                        text = "♥",
                        style = TextStyle(fontSize = 13.sp),
                        color = colors.heart,
                    )
                    ChannelReactionKind.Like -> Icon(
                        imageVector = Icons.Outlined.ThumbUp,
                        contentDescription = copy.reactionLabel(reaction.kind),
                        tint = colors.iconInk,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Spacer(Modifier.width(Space.xs))
                Text(
                    text = copy.reactionCount(reaction.count),
                    style = TextStyle(fontSize = type.small),
                    color = colors.secondaryText,
                )
            }
        }
    }
}

/** §35 K3: the domain above, the link's own title below, and the preview's picture when there is one. */
@Composable
private fun LinkPreview(
    link: ChannelLinkPreview,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Space.m)
            .clip(RoundedCornerShape(Space.m))
            .background(colors.surface)
            .border(CommunitiesSkin.hairline, colors.hairline, RoundedCornerShape(Space.m))
            .testTag(tag),
    ) {
        val imageUrl = link.imageUrl
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(140.dp),
            )
        }
        Column(modifier = Modifier.padding(Space.m)) {
            Text(
                text = link.domain,
                style = TextStyle(fontSize = type.small),
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = link.title,
                style = TextStyle(fontSize = type.body, fontWeight = FontWeight.Medium),
                color = colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = Space.xxs),
            )
        }
    }
}

/**
 * §38, 250/251: the sheet that explains following once, before it happens.
 *
 * It says the two things the inventory records and nothing more: that the follow shows to the
 * channel's admins as a total rather than a name, and that reactions are counted without names. The
 * app stores that it was read per channel, so it is drawn once and not every time.
 */
@Composable
fun FirstFollowSheet(
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    onAgree: () -> Unit,
    onDismiss: () -> Unit,
) {
    CommunitiesSheet(onDismiss = onDismiss, colors = colors, tag = "channel_consent_sheet") {
        Text(
            text = copy.consentTitle,
            style = TextStyle(fontSize = type.pageTitle, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
        )
        Text(
            text = copy.consentBody,
            style = TextStyle(fontSize = type.secondary, lineHeight = type.bodyLine),
            color = colors.secondaryText,
            modifier = Modifier.padding(top = Space.sm).testTag("channel_consent_body"),
        )
        Spacer(Modifier.height(Space.l))
        AccentButton(
            text = copy.agreeAndContinue,
            enabled = true,
            onClick = onAgree,
            colors = colors,
            type = type,
            tag = "channel_consent_agree",
        )
        Spacer(Modifier.height(Space.xs))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            QuietAction(
                text = copy.cancel,
                onClick = onDismiss,
                colors = colors,
                type = type,
                tag = "channel_consent_cancel",
            )
        }
    }
}
