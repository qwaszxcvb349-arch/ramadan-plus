package com.ramadanplus.ui.communities

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.Space

/**
 * §38, 252/253 and §36, 236/237: the two creation screens.
 *
 * The channel's screen is the one the doc marks as a suggestion rather than a copy: the inventory
 * records that creating a channel takes a name, a description and an icon, but the order and the
 * shape of the fields were never drawn, so what is here is the community's layout applied to the
 * channel's fields and said so in the report.
 *
 * Both bars carry their own action: "إنشاء" is drawn disabled until the name is usable, which is the
 * state the reference draws it in and the state that stops a request the server would refuse.
 */

/** §38 K1/K2: a new channel - the icon, its name and its description. */
@Composable
fun NewChannelScreen(
    onBack: () -> Unit,
    onCreated: (channelId: String) -> Unit,
    source: CommunitiesSource = CommunitiesSource.Unavailable,
) {
    val copy = CommunitiesCopy.current()
    val colors = communitiesColors()
    val type = remember(copy.arabic) { CommunitiesType(copy.arabic) }
    val scope = rememberCoroutineScope()
    val store = remember(source, scope) { CommunitiesStore(source, scope) }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    val problem = CommunitiesFormat.nameProblem(name)
    val canCreate = problem == null

    CommunitiesScaffold(
        colors = colors,
        tag = "screen_new_channel",
        bar = {
            CommunitiesBar(
                colors = colors,
                copy = copy,
                type = type,
                title = copy.newChannel,
                onBack = onBack,
                backTag = "new_channel_back",
            ) {
                QuietAction(
                    text = copy.create,
                    enabled = canCreate && !store.busy,
                    onClick = { store.createChannel(name.trim(), description.trim(), onCreated) },
                    colors = colors,
                    type = type,
                    tag = "new_channel_create",
                )
            }
        },
    ) {
        Spacer(Modifier.height(Space.m))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CommunitiesSkin.screenEdge),
            horizontalArrangement = Arrangement.Center,
        ) {
            CreatableIcon(
                name = name.ifBlank { copy.channel },
                colors = colors,
                tag = "new_channel_icon",
                onEdit = { notice = copy.iconPickerSoon },
                editLabel = copy.changeIcon,
            )
        }
        Spacer(Modifier.height(Space.l))

        notice?.let { text ->
            CommunitiesNotice(
                text = text,
                isError = false,
                colors = colors,
                type = type,
                tag = "new_channel_notice",
            )
            Spacer(Modifier.height(Space.m))
        }
        store.actionError?.let { error ->
            CommunitiesNotice(
                text = copy.errorLabel(error),
                isError = true,
                colors = colors,
                type = type,
                tag = "new_channel_error",
            )
            Spacer(Modifier.height(Space.m))
        }

        Column(modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge)) {
            FieldLabel(text = copy.channelName, colors = colors, type = type)
            CommunitiesField(
                value = name,
                onValueChange = { name = it },
                hint = copy.channelName,
                colors = colors,
                type = type,
                tag = "new_channel_name",
            )
            TooLongLine(problem = problem, copy = copy, colors = colors, type = type, tag = "new_channel_name_problem")

            Spacer(Modifier.height(Space.m))
            FieldLabel(text = copy.channelDescription, colors = colors, type = type)
            CommunitiesField(
                value = description,
                onValueChange = { description = it },
                hint = copy.channelDescription,
                colors = colors,
                type = type,
                tag = "new_channel_description",
                singleLine = false,
                minHeight = 96.dp,
            )
        }
        Spacer(Modifier.height(Space.xl))
    }
}

/** §36 M1-M4: a new community - its icon, its name with the counter, and its description. */
@Composable
fun NewCommunityScreen(
    onBack: () -> Unit,
    onCreated: (communityId: String) -> Unit,
    source: CommunitiesSource = CommunitiesSource.Unavailable,
) {
    val copy = CommunitiesCopy.current()
    val colors = communitiesColors()
    val type = remember(copy.arabic) { CommunitiesType(copy.arabic) }
    val scope = rememberCoroutineScope()
    val store = remember(source, scope) { CommunitiesStore(source, scope) }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    val problem = CommunitiesFormat.nameProblem(name)
    val canCreate = problem == null

    CommunitiesScaffold(
        colors = colors,
        tag = "screen_new_community",
        bar = {
            CommunitiesBar(
                colors = colors,
                copy = copy,
                type = type,
                title = copy.newCommunity,
                onBack = onBack,
                backTag = "new_community_close",
                leading = Icons.Outlined.Close,
            ) {
                QuietAction(
                    text = copy.create,
                    enabled = canCreate && !store.busy,
                    onClick = { store.createCommunity(name.trim(), description.trim(), onCreated) },
                    colors = colors,
                    type = type,
                    tag = "new_community_create",
                )
            }
        },
    ) {
        Spacer(Modifier.height(Space.m))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CommunitiesSkin.screenEdge),
            horizontalArrangement = Arrangement.Center,
        ) {
            CreatableIcon(
                name = name.ifBlank { copy.community },
                colors = colors,
                tag = "new_community_icon",
                onEdit = { notice = copy.iconPickerSoon },
                editLabel = copy.changeIcon,
            )
        }
        Spacer(Modifier.height(Space.l))

        notice?.let { text ->
            CommunitiesNotice(
                text = text,
                isError = false,
                colors = colors,
                type = type,
                tag = "new_community_notice",
            )
            Spacer(Modifier.height(Space.m))
        }
        store.actionError?.let { error ->
            CommunitiesNotice(
                text = copy.errorLabel(error),
                isError = true,
                colors = colors,
                type = type,
                tag = "new_community_error",
            )
            Spacer(Modifier.height(Space.m))
        }

        Column(modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge)) {
            FieldLabel(text = copy.communityName, colors = colors, type = type)
            CommunitiesField(
                value = name,
                onValueChange = { name = it },
                hint = copy.communityName,
                colors = colors,
                type = type,
                tag = "new_community_name",
            )
            // §36 M3: the counter is drawn here and not on a group's name, which is the difference
            // the doc calls out. §30 keeps it in the interface's own digits, isolated left to right.
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.xs),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = copy.letterCounter(name.trim().length, CommunitiesFormat.NAME_LIMIT),
                    style = TextStyle(fontSize = type.micro),
                    color = colors.secondaryText,
                    modifier = Modifier.testTag("new_community_counter"),
                )
            }
            TooLongLine(problem = problem, copy = copy, colors = colors, type = type, tag = "new_community_name_problem")

            Spacer(Modifier.height(Space.m))
            FieldLabel(text = copy.communityDescription, colors = colors, type = type)
            CommunitiesField(
                value = description,
                onValueChange = { description = it },
                hint = copy.communityDescription,
                colors = colors,
                type = type,
                tag = "new_community_description",
                singleLine = false,
                minHeight = 96.dp,
            )

            // §36 M4: the limits, stated where they matter rather than after a refusal.
            Text(
                text = copy.communityLimits,
                style = TextStyle(fontSize = type.small, lineHeight = type.bodyLine),
                color = colors.secondaryText,
                modifier = Modifier.padding(top = Space.m).testTag("new_community_limits"),
            )
        }
        Spacer(Modifier.height(Space.xl))
    }
}

/** The name under a field, so the field still says what it is once something is typed in it. */
@Composable
private fun FieldLabel(text: String, colors: CommunitiesColors, type: CommunitiesType) {
    Text(
        text = text,
        style = TextStyle(fontSize = type.small, fontWeight = FontWeight.Medium),
        color = colors.secondaryText,
        modifier = Modifier.padding(bottom = Space.xs),
    )
}

/** A name that is too long says so under its field; a blank one only keeps the button disabled. */
@Composable
private fun TooLongLine(
    problem: NameProblem?,
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
) {
    if (problem == NameProblem.TooLong) {
        Text(
            text = copy.nameProblemLabel(problem),
            style = TextStyle(fontSize = type.micro),
            color = colors.danger,
            modifier = Modifier.padding(top = Space.xs).testTag(tag),
        )
    }
}
