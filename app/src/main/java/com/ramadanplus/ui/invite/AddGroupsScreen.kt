package com.ramadanplus.ui.invite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.model.Group
import com.ramadanplus.ui.communities.CommunitiesBar
import com.ramadanplus.ui.communities.CommunitiesColors
import com.ramadanplus.ui.communities.CommunitiesCopy
import com.ramadanplus.ui.communities.CommunitiesNotice
import com.ramadanplus.ui.communities.CommunitiesScaffold
import com.ramadanplus.ui.communities.CommunitiesSearchField
import com.ramadanplus.ui.communities.CommunitiesType
import com.ramadanplus.ui.communities.SquareAvatar
import com.ramadanplus.ui.communities.communitiesColors
import com.ramadanplus.ui.nav.AppDeps

/**
 * §37 G1-G3 (frames 242/243): picking existing groups to add to a community.
 *
 * The picker is real - the list is `GET /groups`, filtered to the groups this account owns or
 * admins, with the search field and the "١/١٠٠" counter the reference draws. The commit is not:
 * the app server has no communities at all (`CommunitiesSource.Unavailable` is the whole surface
 * today), so [onAdd] is what an integrator passes once that endpoint exists. Until then the action
 * is drawn inert with the reason on the page, the same way the group screens draw a switch the
 * service cannot honour.
 */
@Composable
fun AddGroupsScreen(
    onClose: () -> Unit,
    onAdd: ((List<String>) -> Unit)? = null,
) {
    val context = LocalContext.current
    val colors = communitiesColors()
    val copy = InviteCopy.current()
    val type = CommunitiesType(copy.arabic)
    val shared = CommunitiesCopy(copy.arabic)
    val scope = rememberCoroutineScope()
    val model = remember(context) { AddGroupsModel(AppDeps.data(context).groups, scope) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(model) { model.load() }

    val shown = InviteFormat.filterByName(model.managed, query) { it.name }
    val canAdd = onAdd != null && model.selection.isNotEmpty()

    CommunitiesScaffold(
        colors = colors,
        tag = "invite_add_groups",
        bar = {
            CommunitiesBar(
                colors = colors,
                copy = shared,
                type = type,
                title = copy.addGroups,
                onBack = onClose,
                backTag = "invite_add_groups_close",
                leading = Icons.Outlined.Close,
                trailing = {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(InviteSkin.touch)
                            .clickable(enabled = canAdd) {
                                onAdd?.invoke(model.selection.toList())
                            }
                            .padding(horizontal = Space.m)
                            .testTag("invite_add_groups_confirm"),
                    ) {
                        Text(
                            text = copy.add,
                            style = TextStyle(fontSize = type.control, fontWeight = FontWeight.SemiBold),
                            color = if (canAdd) colors.accent else colors.tertiaryText,
                        )
                    }
                },
            )
        },
    ) {
        // G2: the counter sits beside the section's own title, not in the bar.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InviteSkin.screenEdge, vertical = Space.sm),
        ) {
            Text(
                text = copy.groupsYouManage,
                style = TextStyle(fontSize = type.small, fontWeight = FontWeight.SemiBold),
                color = colors.secondaryText,
                modifier = Modifier.weight(1f).testTag("invite_add_groups_title"),
            )
            Text(
                text = copy.counter(model.selection.size, AddGroupsModel.LIMIT),
                style = TextStyle(fontSize = type.small, fontWeight = FontWeight.SemiBold),
                color = colors.secondaryText,
                modifier = Modifier.testTag("invite_add_groups_counter"),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = InviteSkin.screenEdge),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            CommunitiesSearchField(
                value = query,
                onValueChange = { query = it },
                hint = copy.searchGroups,
                colors = colors,
                type = type,
                tag = "invite_add_groups_search",
            )
            if (onAdd == null) {
                Text(
                    text = copy.communityNotOnServer,
                    style = TextStyle(fontSize = type.micro),
                    color = colors.tertiaryText,
                    modifier = Modifier.testTag("invite_add_groups_no_endpoint"),
                )
            }
            Text(
                text = copy.groupsLimit,
                style = TextStyle(fontSize = type.micro),
                color = colors.tertiaryText,
                modifier = Modifier.testTag("invite_add_groups_limit"),
            )
        }

        model.failed?.let { error ->
            CommunitiesNotice(
                text = copy.errorLabel(error),
                isError = true,
                colors = colors,
                type = type,
                tag = "invite_add_groups_failed",
                retryLabel = copy.retry,
                onRetry = { model.load() },
            )
        }

        when {
            model.loading -> Text(
                text = copy.loading,
                style = TextStyle(fontSize = type.secondary),
                color = colors.secondaryText,
                modifier = Modifier
                    .padding(horizontal = InviteSkin.screenEdge, vertical = Space.m)
                    .testTag("invite_add_groups_loading"),
            )

            shown.isEmpty() -> Text(
                text = copy.noManagedGroups,
                style = TextStyle(fontSize = type.secondary),
                color = colors.secondaryText,
                modifier = Modifier
                    .padding(horizontal = InviteSkin.screenEdge, vertical = Space.m)
                    .testTag("invite_add_groups_empty"),
            )

            else -> shown.forEach { group ->
                GroupPickRow(
                    group = group,
                    selected = group.id in model.selection,
                    colors = colors,
                    type = type,
                    copy = copy,
                    onToggle = { model.toggle(group.id) },
                )
            }
        }
        Spacer(Modifier.height(Space.xl))
    }
}

/** G3: one group, its picture and its size, and the circle that says whether it is picked. */
@Composable
private fun GroupPickRow(
    group: Group,
    selected: Boolean,
    colors: CommunitiesColors,
    type: CommunitiesType,
    copy: InviteCopy,
    onToggle: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = InviteSkin.screenEdge, vertical = Space.sm)
            .testTag("invite_add_groups_row_${group.id}"),
    ) {
        SquareAvatar(
            name = group.name,
            imageUrl = group.avatarUrl,
            size = 44.dp,
            colors = colors,
            tag = "invite_add_groups_avatar_${group.id}",
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = Space.m)) {
            Text(
                text = group.name,
                style = TextStyle(fontSize = type.rowName, fontWeight = FontWeight.Medium),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = membersLine(copy, group.memberCount),
                style = TextStyle(fontSize = type.micro),
                color = colors.secondaryText,
                maxLines = 1,
            )
        }
        SelectionCircle(
            selected = selected,
            colors = colors,
            tag = "invite_add_groups_check_${group.id}",
            onClick = onToggle,
        )
    }
}

/** "٤ أعضاء" beside a group's name, with the small counts in the words Arabic uses. */
private fun membersLine(copy: InviteCopy, count: Int): String = when {
    !copy.arabic -> if (count == 1) "1 member" else "$count members"
    count <= 0 -> "مفيش أعضاء"
    count == 1 -> "عضو واحد"
    count == 2 -> "عضوان"
    count <= 10 -> copy.digits(count) + " أعضاء"
    else -> copy.digits(count) + " عضوًا"
}

/**
 * §35 S4's selection circle, drawn rather than pulled from a component: a ring while it is empty,
 * the accent with a tick when it is not.
 */
@Composable
private fun SelectionCircle(
    selected: Boolean,
    colors: CommunitiesColors,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(InviteSkin.touch)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .testTag(tag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .background(if (selected) colors.accent else colors.canvas, CircleShape)
                .border(
                    width = if (selected) 0.dp else 1.5.dp,
                    color = if (selected) colors.accent else colors.iconInk,
                    shape = CircleShape,
                ),
        ) {
            if (selected) {
                Text(
                    text = "✓",
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = colors.onAccent,
                )
            }
        }
    }
}
