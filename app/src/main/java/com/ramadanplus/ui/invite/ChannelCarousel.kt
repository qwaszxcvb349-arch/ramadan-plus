package com.ramadanplus.ui.invite

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.communities.ChannelFilter
import com.ramadanplus.ui.communities.ChannelSummary
import com.ramadanplus.ui.communities.CommunitiesColors
import com.ramadanplus.ui.communities.CommunitiesCopy
import com.ramadanplus.ui.communities.CommunitiesNotice
import com.ramadanplus.ui.communities.CommunitiesSource
import com.ramadanplus.ui.communities.CommunitiesStore
import com.ramadanplus.ui.communities.CommunitiesType
import com.ramadanplus.ui.communities.FollowAction
import com.ramadanplus.ui.communities.ReadState
import com.ramadanplus.ui.communities.SectionLabel
import com.ramadanplus.ui.communities.SquareAvatar
import com.ramadanplus.ui.communities.VerifiedMark
import com.ramadanplus.ui.communities.communitiesColors

/**
 * §37 U3 (frames 244/245): the channels carousel at the top of the updates tab.
 *
 * One card per channel - picture, name, follower count, follow - and a last card, "استكشف المزيد",
 * drawn with a dashed edge because it is a door and not a channel.
 *
 * The list is read through `CommunitiesSource`, which is the interface the channel screens already
 * use. Today the only implementation that ships is `Unavailable`: the app server has no channels
 * endpoint, so the section draws the honest state instead of a row of made-up channels. The carousel
 * itself is finished, so the day that endpoint lands this section starts showing channels without
 * being rewritten.
 */
@Composable
fun UpdatesChannelsSection(
    onOpenChannel: (String) -> Unit,
    onExploreMore: () -> Unit,
    modifier: Modifier = Modifier,
    source: CommunitiesSource = CommunitiesSource.Unavailable,
) {
    val colors = communitiesColors()
    val copy = InviteCopy.current()
    val type = CommunitiesType(copy.arabic)
    val shared = CommunitiesCopy(copy.arabic)
    val scope = rememberCoroutineScope()
    val store = remember(source, scope) { CommunitiesStore(source, scope) }

    LaunchedEffect(store) { store.loadChannels(ChannelFilter.Explore, "") }

    Column(modifier = modifier.fillMaxWidth().testTag("invite_channels_section")) {
        SectionLabel(text = copy.channels, colors = colors, type = type)
        when (val state = store.channels) {
            is ReadState.Loading -> Line(
                text = copy.loading,
                colors = colors,
                type = type,
                tag = "invite_channels_loading",
            )

            is ReadState.Failed -> CommunitiesNotice(
                text = copy.errorLabel(state.error),
                isError = true,
                colors = colors,
                type = type,
                tag = "invite_channels_failed",
                retryLabel = copy.retry,
                onRetry = { store.loadChannels(ChannelFilter.Explore, "") },
            )

            is ReadState.Ready -> if (state.value.isEmpty()) {
                Line(
                    text = copy.noChannels,
                    colors = colors,
                    type = type,
                    tag = "invite_channels_empty",
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    contentPadding = PaddingValues(horizontal = InviteSkin.screenEdge),
                    modifier = Modifier.fillMaxWidth().testTag("invite_channels_row"),
                ) {
                    items(state.value, key = { it.id }) { channel ->
                        ChannelCard(
                            channel = channel,
                            copy = copy,
                            shared = shared,
                            colors = colors,
                            type = type,
                            onOpen = { onOpenChannel(channel.id) },
                            onFollow = { store.follow(channel.id) { store.loadChannels(ChannelFilter.Explore, "") } },
                        )
                    }
                    item(key = "explore") {
                        ExploreCard(
                            copy = copy,
                            colors = colors,
                            type = type,
                            onExploreMore = onExploreMore,
                        )
                    }
                }
            }
        }
    }
}

/** One channel: §37 U3's picture, name, follower count and follow action, in a fixed-width card. */
@Composable
private fun ChannelCard(
    channel: ChannelSummary,
    copy: InviteCopy,
    shared: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    onOpen: () -> Unit,
    onFollow: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(InviteSkin.channelCard)
            .clip(RoundedCornerShape(InviteSkin.cornerCard))
            .background(colors.surface)
            .clickable(onClick = onOpen)
            .padding(Space.m)
            .testTag("invite_channels_card_${channel.id}"),
    ) {
        SquareAvatar(
            name = channel.name,
            imageUrl = channel.avatarUrl,
            size = InviteSkin.channelAvatar,
            colors = colors,
            tag = "invite_channels_avatar_${channel.id}",
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.xxs),
            modifier = Modifier.padding(top = Space.sm),
        ) {
            if (channel.verified) VerifiedMark(colors = colors, label = shared.verified)
            Text(
                text = channel.name,
                style = TextStyle(fontSize = type.rowName, fontWeight = FontWeight.Medium),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        // §30: one place decides how a count is shortened, and the copy's own function is that place.
        Text(
            text = copy.followersLine(channel.followerCount),
            style = TextStyle(fontSize = type.micro),
            color = colors.secondaryText,
            maxLines = 1,
            modifier = Modifier.padding(top = Space.xxs).testTag("invite_channels_followers_${channel.id}"),
        )
        Spacer(Modifier.height(Space.sm))
        FollowAction(
            followed = channel.followed,
            copy = shared,
            colors = colors,
            type = type,
            tag = "invite_channels_follow_${channel.id}",
            onClick = onFollow,
        )
    }
}

/** §37 U3's last card: a dashed edge, because it opens a list rather than a channel. */
@Composable
private fun ExploreCard(
    copy: InviteCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    onExploreMore: () -> Unit,
) {
    val corner = InviteSkin.cornerCard
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .width(InviteSkin.channelCard)
            .height(InviteSkin.channelCard)
            .clip(RoundedCornerShape(corner))
            .background(colors.surface)
            .drawBehind {
                drawRoundRect(
                    color = colors.iconInk,
                    cornerRadius = CornerRadius(corner.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                    ),
                )
            }
            .clickable(onClick = onExploreMore)
            .padding(Space.m)
            .testTag("invite_channels_explore"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(36.dp),
        ) {
            Text(
                text = "+",
                style = TextStyle(fontSize = type.pageTitle, fontWeight = FontWeight.Light),
                color = colors.iconInk,
            )
        }
        Text(
            text = copy.exploreMore,
            style = TextStyle(fontSize = type.small, fontWeight = FontWeight.Medium),
            color = colors.iconInk,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(top = Space.xs),
        )
    }
}

/** One quiet line on the page, for the states that have nothing to scroll. */
@Composable
private fun Line(text: String, colors: CommunitiesColors, type: CommunitiesType, tag: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = type.secondary),
        color = colors.secondaryText,
        modifier = Modifier
            .padding(horizontal = InviteSkin.screenEdge, vertical = Space.sm)
            .testTag(tag),
    )
}
