package com.ramadanplus.ui.communities

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.ramadanplus.core.design.Space

/**
 * §38, 248/249: what a person sees about a channel they are looking at.
 *
 * The avatar, the name with its verification mark, the follower count and the kind of channel (C1);
 * the mute switch, the channel's visibility and the reader's own profile privacy (C2); and the card
 * that holds the two things that change the relationship - unfollow and report (C3).
 *
 * Two notes on how the frames are read here. The mute switch follows §36's rule and does not flip
 * with the paragraph. And where the reference only draws "unfollow", a channel the reader does not
 * follow yet gets a follow button in the same place instead, because the page is reachable from the
 * guide and a page that cannot start the relationship it describes would be a dead end.
 */
@Composable
fun ChannelInfoScreen(
    channelId: String,
    onBack: () -> Unit,
    source: CommunitiesSource = CommunitiesSource.Unavailable,
    onUnfollowed: () -> Unit = {},
) {
    val context = LocalContext.current
    val copy = CommunitiesCopy.current()
    val colors = communitiesColors()
    val type = remember(copy.arabic) { CommunitiesType(copy.arabic) }
    val scope = rememberCoroutineScope()
    val store = remember(source, scope) { CommunitiesStore(source, scope) }
    var consent by remember { mutableStateOf(false) }

    LaunchedEffect(store, channelId) { store.loadChannel(channelId) }

    CommunitiesScaffold(
        colors = colors,
        tag = "screen_channel_info",
        bar = {
            CommunitiesBar(
                colors = colors,
                copy = copy,
                type = type,
                title = copy.channelInfo,
                onBack = onBack,
                backTag = "channel_info_back",
            )
        },
    ) {
        store.actionError?.let { error ->
            CommunitiesNotice(
                text = copy.errorLabel(error),
                isError = true,
                colors = colors,
                type = type,
                tag = "channel_info_action_error",
            )
        }

        when (val state = store.channel) {
            ReadState.Loading -> Text(
                text = copy.loading,
                style = TextStyle(fontSize = type.secondary),
                color = colors.secondaryText,
                modifier = Modifier
                    .padding(horizontal = CommunitiesSkin.screenEdge, vertical = Space.l)
                    .testTag("channel_info_loading"),
            )
            is ReadState.Failed -> CommunitiesNotice(
                text = copy.errorLabel(state.error),
                isError = true,
                colors = colors,
                type = type,
                tag = "channel_info_error",
                retryLabel = copy.retry,
                onRetry = { store.loadChannel(channelId) },
            )
            is ReadState.Ready -> {
                val page = state.value
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = Space.m),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SquareAvatar(
                        name = page.summary.name,
                        imageUrl = page.summary.avatarUrl,
                        size = CommunitiesSkin.avatarHero,
                        colors = colors,
                        tag = "channel_info_avatar",
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = Space.m),
                    ) {
                        Text(
                            text = page.summary.name,
                            style = TextStyle(fontSize = type.pageTitle, fontWeight = FontWeight.SemiBold),
                            color = colors.primaryText,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("channel_info_name"),
                        )
                        if (page.summary.verified) {
                            Spacer(Modifier.width(Space.xs))
                            VerifiedMark(colors = colors, label = copy.verified)
                        }
                    }
                    Text(
                        text = "${copy.followersLine(page.summary.followerCount)} · ${copy.publicChannel}",
                        style = TextStyle(fontSize = type.secondary),
                        color = colors.secondaryText,
                        modifier = Modifier.padding(top = Space.xxs).testTag("channel_info_followers"),
                    )
                }

                Spacer(Modifier.height(Space.l))

                if (!page.summary.followed) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = CommunitiesSkin.screenEdge),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        AccentButton(
                            text = copy.follow,
                            enabled = !store.busy,
                            onClick = {
                                if (CommunitiesPrefs.consentSeen(context, channelId)) {
                                    store.follow(channelId) { store.loadChannel(channelId) }
                                } else {
                                    consent = true
                                }
                            },
                            colors = colors,
                            type = type,
                            tag = "channel_info_follow",
                        )
                    }
                    Spacer(Modifier.height(Space.l))
                }

                // C2: the switch, the channel's kind, and whether the reader's profile is visible.
                RowCard(colors = colors, modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge)) {
                    CommunitiesRow(
                        title = copy.muteNotifications,
                        subtitle = if (page.muted) copy.muteOn else null,
                        colors = colors,
                        type = type,
                        tag = "channel_info_mute",
                        trailing = {
                            CommunitiesSwitch(
                                checked = page.muted,
                                onCheckedChange = { wanted ->
                                    store.setMuted(channelId, wanted) { store.loadChannel(channelId) }
                                },
                                colors = colors,
                                tag = "channel_info_mute_switch",
                            )
                        },
                    )
                    RowDivider(colors = colors)
                    CommunitiesRow(
                        title = copy.publicChannel,
                        colors = colors,
                        type = type,
                        tag = "channel_info_public",
                        trailing = {
                            Text(
                                text = if (page.publicChannel) copy.publicChannel else copy.channel,
                                style = TextStyle(fontSize = type.small),
                                color = colors.secondaryText,
                            )
                        },
                    )
                    RowDivider(colors = colors)
                    CommunitiesRow(
                        title = copy.profilePrivacy,
                        subtitle = if (page.profileHidden) copy.profileHidden else copy.profileVisible,
                        colors = colors,
                        type = type,
                        tag = "channel_info_privacy",
                    )
                }

                Spacer(Modifier.height(Space.l))

                // C3: the danger card. Its two rows are drawn in the doc's red because both of them
                // end the relationship rather than change it.
                RowCard(colors = colors, modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge)) {
                    CommunitiesRow(
                        title = copy.unfollow,
                        colors = colors.copy(primaryText = colors.danger),
                        type = type,
                        tag = "channel_info_unfollow",
                        onClick = {
                            store.unfollow(channelId) {
                                onUnfollowed()
                                store.loadChannel(channelId)
                            }
                        },
                    )
                    RowDivider(colors = colors)
                    CommunitiesRow(
                        title = copy.reportChannel,
                        colors = colors.copy(primaryText = colors.danger),
                        type = type,
                        tag = "channel_info_report",
                        onClick = { store.reportChannel(channelId) },
                    )
                }
            }
        }
        Spacer(Modifier.height(Space.xl))
    }

    if (consent) {
        FirstFollowSheet(
            copy = copy,
            colors = colors,
            type = type,
            onAgree = {
                CommunitiesPrefs.markConsentSeen(context, channelId)
                consent = false
                store.follow(channelId) { store.loadChannel(channelId) }
            },
            onDismiss = { consent = false },
        )
    }
}
