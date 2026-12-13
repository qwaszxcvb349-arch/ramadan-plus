package com.ramadanplus.ui.communities

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Campaign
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.ramadanplus.core.design.Space

/**
 * §29, 216/217: the communities page.
 *
 * The reference draws this page empty - a bar with a title and a "+", a segment, and an empty state
 * with a drawing, a headline, a line of explanation, a quiet way to see examples and a button to
 * start one - so the empty state is the page's real state, not a placeholder for one. A list appears
 * above it only when the server answers with communities.
 *
 * Two things are here that the reference does not draw, and both are named rather than smuggled in:
 *
 *  - The row to the channel guide at the bottom. In the reference the guide is reached from the
 *    Updates tab's channel carousel (§37 U3), which is another stream's screen; without a door of
 *    its own the guide would be a screen nobody can open.
 *  - The example-communities sheet says there are no examples yet instead of drawing invented ones.
 *    The app server has no communities endpoint, so a made-up list would be the one thing the brief
 *    rules out.
 */
@Composable
fun CommunitiesScreen(
    onOpenCommunity: (communityId: String) -> Unit,
    onNewCommunity: () -> Unit,
    onOpenChannels: () -> Unit,
    source: CommunitiesSource = CommunitiesSource.Unavailable,
    onBack: (() -> Unit)? = null,
) {
    val copy = CommunitiesCopy.current()
    val colors = communitiesColors()
    val type = remember(copy.arabic) { CommunitiesType(copy.arabic) }
    val scope = rememberCoroutineScope()
    val store = remember(source, scope) { CommunitiesStore(source, scope) }
    var examples by remember { mutableStateOf(false) }

    LaunchedEffect(store) { store.loadCommunities() }

    CommunitiesScaffold(
        colors = colors,
        tag = "screen_communities",
        bar = {
            CommunitiesBar(
                colors = colors,
                copy = copy,
                type = type,
                title = copy.communities,
                onBack = onBack,
                backTag = "communities_back",
            ) {
                BarAction(
                    icon = Icons.Outlined.Add,
                    contentDescription = copy.newCommunity,
                    onClick = onNewCommunity,
                    tint = colors.iconInk,
                    tag = "communities_new_action",
                )
            }
        },
    ) {
        CommunitiesSegment(copy = copy, colors = colors, type = type, onCreate = onNewCommunity)

        when (val state = store.communities) {
            ReadState.Loading -> Text(
                text = copy.loading,
                style = TextStyle(fontSize = type.secondary),
                color = colors.secondaryText,
                modifier = Modifier
                    .padding(horizontal = CommunitiesSkin.screenEdge, vertical = Space.l)
                    .testTag("communities_loading"),
            )
            is ReadState.Failed -> CommunitiesNotice(
                text = copy.errorLabel(state.error),
                isError = true,
                colors = colors,
                type = type,
                tag = "communities_error",
                retryLabel = copy.retry,
                onRetry = { store.loadCommunities() },
            )
            is ReadState.Ready -> if (state.value.isEmpty()) {
                Spacer(Modifier.height(Space.xxl))
                CommunitiesEmptyState(
                    copy = copy,
                    colors = colors,
                    type = type,
                    onSeeExamples = { examples = true },
                    onNewCommunity = onNewCommunity,
                )
            } else {
                CommunitiesList(
                    communities = state.value,
                    copy = copy,
                    colors = colors,
                    type = type,
                    onOpenCommunity = onOpenCommunity,
                )
            }
        }

        Spacer(Modifier.height(Space.xl))
        ChannelsDoor(copy = copy, colors = colors, type = type, onOpenChannels = onOpenChannels)
        Spacer(Modifier.height(Space.xl))
    }

    if (examples) {
        CommunitiesSheet(
            onDismiss = { examples = false },
            colors = colors,
            tag = "communities_examples_sheet",
        ) {
            Text(
                text = copy.examplesTitle,
                style = TextStyle(fontSize = type.pageTitle, fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
            )
            Text(
                text = copy.examplesBody,
                style = TextStyle(fontSize = type.secondary, lineHeight = type.bodyLine),
                color = colors.secondaryText,
                modifier = Modifier.padding(top = Space.sm),
            )
            Spacer(Modifier.height(Space.l))
            AccentButton(
                text = copy.close,
                enabled = true,
                onClick = { examples = false },
                colors = colors,
                type = type,
                tag = "communities_examples_close",
            )
        }
    }
}

/** §29 M2: the All/Create segment. The selected half carries the accent. */
@Composable
private fun CommunitiesSegment(
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    onCreate: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CommunitiesSkin.screenEdge)
            .clip(RoundedCornerShape(Space.m))
            .background(colors.surface)
            .padding(Space.xxs)
            .testTag("communities_segment"),
        horizontalArrangement = Arrangement.spacedBy(Space.xxs),
    ) {
        SegmentHalf(
            label = copy.tabAll,
            selected = true,
            onClick = {},
            colors = colors,
            type = type,
            tag = "communities_tab_all",
            modifier = Modifier.weight(1f),
        )
        SegmentHalf(
            label = copy.tabCreate,
            selected = false,
            onClick = onCreate,
            colors = colors,
            type = type,
            tag = "communities_tab_create",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SegmentHalf(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(CommunitiesSkin.chipHeight)
            .clip(RoundedCornerShape(Space.sm))
            .background(if (selected) colors.canvas else colors.surface)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = type.control, fontWeight = FontWeight.Medium),
            color = if (selected) colors.accent else colors.secondaryText,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** The communities the server returned, as one card of §8 rows. */
@Composable
private fun CommunitiesList(
    communities: List<CommunitySummary>,
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    onOpenCommunity: (communityId: String) -> Unit,
) {
    Spacer(Modifier.height(Space.m))
    RowCard(colors = colors, modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge)) {
        communities.forEachIndexed { index, community ->
            if (index > 0) {
                RowDivider(colors = colors, startInset = Space.l + CommunitiesSkin.avatarRow + CommunitiesSkin.rowGap)
            }
            CommunitiesRow(
                title = community.name,
                subtitle = "${copy.communitySubtitle(community.groupCount)} · ${copy.membersLine(community.memberCount)}",
                colors = colors,
                type = type,
                tag = "community_row_${community.id}",
                leading = {
                    SquareAvatar(
                        name = community.name,
                        imageUrl = community.avatarUrl,
                        size = CommunitiesSkin.avatarRow,
                        colors = colors,
                        tag = "community_avatar_${community.id}",
                    )
                },
                onClick = { onOpenCommunity(community.id) },
                trailing = { RowChevron(colors) },
            )
        }
    }
}

/** The door to §29 220/221, which the reference reaches from the Updates carousel instead. */
@Composable
private fun ChannelsDoor(
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    onOpenChannels: () -> Unit,
) {
    RowCard(colors = colors, modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge)) {
        CommunitiesRow(
            title = copy.channels,
            subtitle = copy.searchChannel,
            colors = colors,
            type = type,
            tag = "communities_channels_door",
            leading = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(CommunitiesSkin.avatarRow)
                        .clip(RoundedCornerShape(CommunitiesSkin.cornerAvatar))
                        .background(colors.accent.copy(alpha = 0.16f)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Campaign,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(CommunitiesSkin.rowIcon),
                    )
                }
            },
            onClick = onOpenChannels,
            trailing = { RowChevron(colors) },
        )
    }
}
