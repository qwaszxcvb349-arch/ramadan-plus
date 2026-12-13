package com.ramadanplus.ui.communities

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Send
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.ramadanplus.core.design.Space

/**
 * §29, 218/219: one community.
 *
 * The bar carries no title because the name sits under the avatar (H1). Under it: the community's
 * square avatar at 84 with its name and "مجتمع · ٤ جروبات" (H2), the announcements row with the
 * accent's send action for an admin (H3), the groups (H4), and the row that adds one (H5).
 *
 * The overflow holds the three entries the reference says it holds - community info, invite members,
 * community settings - and none of them is built: §31 lists all three as gaps with no frame, and the
 * inventory itself warns against building a community model from these frames alone. So each one says
 * so on the page instead of opening a screen that does not exist.
 */
@Composable
fun CommunityScreen(
    communityId: String,
    onOpenChat: (conversationId: String) -> Unit,
    onBack: () -> Unit,
    source: CommunitiesSource = CommunitiesSource.Unavailable,
    onAddGroup: (() -> Unit)? = null,
) {
    val copy = CommunitiesCopy.current()
    val colors = communitiesColors()
    val type = remember(copy.arabic) { CommunitiesType(copy.arabic) }
    val scope = rememberCoroutineScope()
    val store = remember(source, scope) { CommunitiesStore(source, scope) }
    var menu by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(store, communityId) { store.loadCommunity(communityId) }

    CommunitiesScaffold(
        colors = colors,
        tag = "screen_community",
        bar = {
            CommunitiesBar(
                colors = colors,
                copy = copy,
                type = type,
                title = null,
                onBack = onBack,
                backTag = "community_back",
            ) {
                Box {
                    BarAction(
                        icon = Icons.Outlined.MoreVert,
                        contentDescription = copy.more,
                        onClick = { menu = true },
                        tint = colors.iconInk,
                        tag = "community_more",
                    )
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(copy.communityInfo, style = TextStyle(fontSize = type.body)) },
                            onClick = {
                                menu = false
                                notice = copy.notBuilt
                            },
                            modifier = Modifier.testTag("community_menu_info"),
                        )
                        DropdownMenuItem(
                            text = { Text(copy.inviteMembers, style = TextStyle(fontSize = type.body)) },
                            onClick = {
                                menu = false
                                notice = copy.notBuilt
                            },
                            modifier = Modifier.testTag("community_menu_invite"),
                        )
                        DropdownMenuItem(
                            text = { Text(copy.communitySettings, style = TextStyle(fontSize = type.body)) },
                            onClick = {
                                menu = false
                                notice = copy.notBuilt
                            },
                            modifier = Modifier.testTag("community_menu_settings"),
                        )
                    }
                }
            }
        },
    ) {
        notice?.let { text ->
            CommunitiesNotice(
                text = text,
                isError = false,
                colors = colors,
                type = type,
                tag = "community_notice",
            )
        }

        when (val state = store.community) {
            ReadState.Loading -> Text(
                text = copy.loading,
                style = TextStyle(fontSize = type.secondary),
                color = colors.secondaryText,
                modifier = Modifier
                    .padding(horizontal = CommunitiesSkin.screenEdge, vertical = Space.l)
                    .testTag("community_loading"),
            )
            is ReadState.Failed -> CommunitiesNotice(
                text = copy.errorLabel(state.error),
                isError = true,
                colors = colors,
                type = type,
                tag = "community_error",
                retryLabel = copy.retry,
                onRetry = { store.loadCommunity(communityId) },
            )
            is ReadState.Ready -> CommunityBody(
                page = state.value,
                copy = copy,
                colors = colors,
                type = type,
                onOpenChat = onOpenChat,
                onAddGroup = {
                    val add = onAddGroup
                    if (add != null) add() else notice = copy.notBuilt
                },
            )
        }
        Spacer(Modifier.height(Space.xl))
    }
}

@Composable
private fun CommunityBody(
    page: CommunityPage,
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    onOpenChat: (conversationId: String) -> Unit,
    onAddGroup: () -> Unit,
) {
    // §29 H2: the avatar, the name, and the line that says what this is.
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Space.m),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SquareAvatar(
            name = page.summary.name,
            imageUrl = page.summary.avatarUrl,
            size = CommunitiesSkin.avatarHero,
            colors = colors,
            tag = "community_avatar",
        )
        Text(
            text = page.summary.name,
            style = TextStyle(fontSize = type.pageTitle, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Space.m).testTag("community_name"),
        )
        Text(
            text = copy.communitySubtitle(page.summary.groupCount),
            style = TextStyle(fontSize = type.secondary),
            color = colors.secondaryText,
            modifier = Modifier.padding(top = Space.xxs).testTag("community_subtitle"),
        )
    }

    Spacer(Modifier.height(Space.l))

    // §29 H3: announcements, with the send action in the accent and only for an admin.
    val announcementsChannel = page.announcementsChannelId
    val openAnnouncements: (() -> Unit)? = if (announcementsChannel != null) {
        ({ onOpenChat(announcementsChannel) })
    } else {
        null
    }
    RowCard(colors = colors, modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge)) {
        CommunitiesRow(
            title = copy.announcements,
            subtitle = copy.announcementsHint,
            colors = colors,
            type = type,
            tag = "community_announcements",
            leading = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(CommunitiesSkin.avatarRow)
                        .clip(RoundedCornerShape(CommunitiesSkin.cornerAvatar))
                        .background(colors.accent.copy(alpha = 0.16f)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Send,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(CommunitiesSkin.rowIcon),
                    )
                }
            },
            onClick = openAnnouncements,
            trailing = {
                if (page.viewerIsAdmin) {
                    BarAction(
                        icon = Icons.Outlined.Send,
                        contentDescription = copy.announcements,
                        onClick = {
                            if (announcementsChannel != null) onOpenChat(announcementsChannel)
                        },
                        tint = colors.accent,
                        tag = "community_announcement_send",
                    )
                }
            },
        )
    }

    // §29 H4: the groups, then H5: the row that adds one.
    SectionLabel(text = copy.groupsSection, colors = colors, type = type)
    RowCard(colors = colors, modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge)) {
        page.groups.forEachIndexed { index, group ->
            val conversation = group.conversationId
            val openGroup: (() -> Unit)? = if (conversation != null) {
                ({ onOpenChat(conversation) })
            } else {
                null
            }
            if (index > 0) {
                RowDivider(colors = colors, startInset = Space.l + CommunitiesSkin.avatarRow + CommunitiesSkin.rowGap)
            }
            CommunitiesRow(
                title = group.name,
                subtitle = copy.membersLine(group.memberCount),
                colors = colors,
                type = type,
                tag = "community_group_${group.id}",
                leading = {
                    SquareAvatar(
                        name = group.name,
                        imageUrl = null,
                        size = CommunitiesSkin.avatarRow,
                        colors = colors,
                        tag = "community_group_avatar_${group.id}",
                    )
                },
                onClick = openGroup,
                trailing = { RowChevron(colors) },
            )
        }
        if (page.groups.isNotEmpty()) {
            RowDivider(colors = colors, startInset = Space.l)
        }
        CommunitiesRow(
            title = copy.addGroup,
            colors = colors,
            type = type,
            tag = "community_add_group",
            leading = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(CommunitiesSkin.avatarRow)
                        .clip(RoundedCornerShape(CommunitiesSkin.cornerAvatar))
                        .background(colors.surface),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = colors.iconInk,
                        modifier = Modifier.size(CommunitiesSkin.rowIcon),
                    )
                }
            },
            onClick = onAddGroup,
        )
    }
}
