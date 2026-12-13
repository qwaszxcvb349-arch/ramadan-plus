package com.ramadanplus.ui.communities

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.ramadanplus.core.design.Space
import kotlinx.coroutines.delay

/**
 * §29, 220/221: the channel guide.
 *
 * A bar with a way back and the title (K1), a search field on a glass card (K2), the four filter
 * chips with the first one selected (K3), and a card of rows carrying an avatar, a name, the
 * verification mark when it is there, the follower count and a follow action (K4).
 *
 * §30 rules three things on this screen and all three are followed here: the follower count is
 * shortened to one decimal and "ألف", the verification mark is the accent green rather than a blue,
 * and the follow action is drawn in the icon ink rather than the accent, because it is a row action
 * and not a status.
 *
 * Following asks the one-time sheet first (§38 250/251), from here as well as from the channel
 * itself: a person who follows from the guide has the same thing to agree to.
 */
@Composable
fun ChannelsGuideScreen(
    onOpenChannel: (channelId: String) -> Unit,
    onBack: () -> Unit,
    source: CommunitiesSource = CommunitiesSource.Unavailable,
) {
    val context = LocalContext.current
    val copy = CommunitiesCopy.current()
    val colors = communitiesColors()
    val type = remember(copy.arabic) { CommunitiesType(copy.arabic) }
    val scope = rememberCoroutineScope()
    val store = remember(source, scope) { CommunitiesStore(source, scope) }
    var filter by remember { mutableStateOf(ChannelFilter.Explore) }
    var query by remember { mutableStateOf("") }
    var consentFor by remember { mutableStateOf<ChannelSummary?>(null) }

    // A keystroke should not be a request. 300ms is long enough that typing a name is one read.
    LaunchedEffect(store, filter, query) {
        delay(300)
        store.loadChannels(filter, query)
    }

    CommunitiesScaffold(
        colors = colors,
        tag = "screen_channels",
        bar = {
            CommunitiesBar(
                colors = colors,
                copy = copy,
                type = type,
                title = copy.channels,
                onBack = onBack,
                backTag = "channels_back",
            )
        },
    ) {
        Box(modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge)) {
            CommunitiesSearchField(
                value = query,
                onValueChange = { query = it },
                hint = copy.searchChannel,
                colors = colors,
                type = type,
                tag = "channels_search",
            )
        }

        Spacer(Modifier.height(Space.m))

        // §29 K3: the chips. The row scrolls rather than squeezing four labels into a narrow phone.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = CommunitiesSkin.screenEdge),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelFilter.entries.forEach { entry ->
                CommunitiesChip(
                    label = copy.filterLabel(entry),
                    selected = entry == filter,
                    onClick = { filter = entry },
                    colors = colors,
                    type = type,
                    tag = "channels_filter_${entry.name.lowercase()}",
                )
            }
        }

        Spacer(Modifier.height(Space.m))

        store.actionError?.let { error ->
            CommunitiesNotice(
                text = copy.errorLabel(error),
                isError = true,
                colors = colors,
                type = type,
                tag = "channels_action_error",
            )
        }

        when (val state = store.channels) {
            ReadState.Loading -> Text(
                text = copy.loading,
                style = TextStyle(fontSize = type.secondary),
                color = colors.secondaryText,
                modifier = Modifier
                    .padding(horizontal = CommunitiesSkin.screenEdge, vertical = Space.l)
                    .testTag("channels_loading"),
            )
            is ReadState.Failed -> CommunitiesNotice(
                text = copy.errorLabel(state.error),
                isError = true,
                colors = colors,
                type = type,
                tag = "channels_error",
                retryLabel = copy.retry,
                onRetry = { store.loadChannels(filter, query) },
            )
            is ReadState.Ready -> if (state.value.isEmpty()) {
                Text(
                    text = copy.noChannels,
                    style = TextStyle(fontSize = type.secondary),
                    color = colors.secondaryText,
                    modifier = Modifier
                        .padding(horizontal = CommunitiesSkin.screenEdge, vertical = Space.l)
                        .testTag("channels_empty"),
                )
            } else {
                RowCard(
                    colors = colors,
                    modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge),
                ) {
                    state.value.forEachIndexed { index, channel ->
                        if (index > 0) {
                            RowDivider(
                                colors = colors,
                                startInset = Space.l + CommunitiesSkin.avatarRow + CommunitiesSkin.rowGap,
                            )
                        }
                        CommunitiesRow(
                            title = channel.name,
                            subtitle = copy.followersLine(channel.followerCount),
                            colors = colors,
                            type = type,
                            tag = "channel_row_${channel.id}",
                            leading = {
                                SquareAvatar(
                                    name = channel.name,
                                    imageUrl = channel.avatarUrl,
                                    size = CommunitiesSkin.avatarRow,
                                    colors = colors,
                                    tag = "channel_avatar_${channel.id}",
                                )
                            },
                            onClick = { onOpenChannel(channel.id) },
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (channel.verified) {
                                        VerifiedMark(colors = colors, label = copy.verified)
                                        Spacer(Modifier.width(Space.xs))
                                    }
                                    FollowAction(
                                        followed = channel.followed,
                                        copy = copy,
                                        colors = colors,
                                        type = type,
                                        tag = "channel_follow_${channel.id}",
                                        onClick = {
                                            if (channel.followed) {
                                                store.unfollow(channel.id) { store.loadChannels(filter, query) }
                                            } else if (CommunitiesPrefs.consentSeen(context, channel.id)) {
                                                store.follow(channel.id) { store.loadChannels(filter, query) }
                                            } else {
                                                consentFor = channel
                                            }
                                        },
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.xl))
    }

    consentFor?.let { channel ->
        FirstFollowSheet(
            copy = copy,
            colors = colors,
            type = type,
            onAgree = {
                CommunitiesPrefs.markConsentSeen(context, channel.id)
                consentFor = null
                store.follow(channel.id) { store.loadChannels(filter, query) }
            },
            onDismiss = { consentFor = null },
        )
    }
}

/**
 * §30: the follow action is a row action, so it is the icon ink and not the accent green.
 *
 * A channel already followed says so in the secondary grey and does nothing when tapped, rather than
 * offering a second follow the server would refuse.
 */
@Composable
fun FollowAction(
    followed: Boolean,
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
    onClick: () -> Unit,
) {
    if (followed) {
        Text(
            text = copy.following,
            style = TextStyle(fontSize = type.small, fontWeight = FontWeight.Medium),
            color = colors.secondaryText,
            modifier = Modifier.padding(horizontal = Space.sm).testTag(tag),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(CommunitiesSkin.chipHeight)
                .clip(RoundedCornerShape(CommunitiesSkin.chipHeight / 2))
                .border(
                    width = CommunitiesSkin.hairline,
                    color = colors.hairline,
                    shape = RoundedCornerShape(CommunitiesSkin.chipHeight / 2),
                )
                .background(colors.surface)
                .clickable(onClick = onClick)
                .padding(horizontal = Space.m)
                .testTag(tag),
        ) {
            Text(
                text = copy.follow,
                style = TextStyle(fontSize = type.small, fontWeight = FontWeight.Medium),
                color = colors.iconInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
