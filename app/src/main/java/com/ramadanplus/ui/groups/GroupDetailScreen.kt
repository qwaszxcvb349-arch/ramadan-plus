package com.ramadanplus.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.ui.nav.AppDeps

/**
 * One group: who is in it, its join code, the way into its chat, and the way out.
 *
 * The chat is not created here. The group already carries its conversation id, so the button hands
 * that id to [onOpenChat] and chat owns everything after it - that is the contract's rule, and it
 * is why this screen never calls `chat.groupConversation()`.
 *
 * An owner gets no leave button. The API refuses it (`conflict` in the contract, `forbidden` in the
 * in-memory service) and this version has no transfer and no delete, so the screen says that
 * plainly rather than showing a button that could only fail.
 */
@Composable
fun GroupDetailScreen(
    groupId: String,
    onOpenChat: (conversationId: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember(context) { AppDeps.data(context).groups }
    val model = remember(api, scope, groupId) { GroupDetailModel(api, scope, groupId) }

    LaunchedEffect(model) { model.load() }

    val group = model.group

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .testTag("screen_group_detail"),
    ) {
        when {
            model.left -> LeftTheGroup()

            group == null && model.loading -> Text(
                text = "بنجيب المجموعة…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.screen).testTag("group_detail_loading"),
            )

            group == null -> Column(modifier = Modifier.padding(top = Space.screen)) {
                Notice(model.notice, model.noticeIsError)
                Button(
                    onClick = { model.load() },
                    modifier = Modifier.padding(top = Space.stack).testTag("group_detail_retry"),
                ) { Text("جرّب تاني") }
            }

            else -> {
                ScreenHeading(
                    title = group.name,
                    subtitle = GroupsFormat.membersLine(group.memberCount) +
                        " · " + GroupsFormat.roleLabel(group.myRole),
                    modifier = Modifier.padding(top = Space.screen),
                )
                val description = group.description
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xs).testTag("group_detail_description"),
                    )
                }

                Notice(model.notice, model.noticeIsError, Modifier.padding(top = Space.stack))

                val joinCode = group.joinCode
                if (!joinCode.isNullOrBlank()) {
                    JoinCodeCard(
                        groupName = group.name,
                        joinCode = joinCode,
                        modifier = Modifier.padding(top = Space.stack),
                    )
                }

                val conversationId = group.conversationId
                if (!conversationId.isNullOrBlank()) {
                    Button(
                        onClick = { onOpenChat(conversationId) },
                        modifier = Modifier.padding(top = Space.stack).testTag("group_open_chat"),
                    ) { Text("المحادثة") }
                }

                SectionHeading("الأعضاء", modifier = Modifier.padding(top = Space.section))
                if (model.members.isEmpty()) {
                    Text(
                        text = "بنجيب الأعضاء…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.stack).testTag("group_members_loading"),
                    )
                } else {
                    model.members.forEach { member -> MemberRow(member) }
                }

                if (group.myRole == "owner") {
                    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.section)) {
                        Text(
                            text = "أنت مالك المجموعة، فمينفعش تغادرها. الإصدار ده لسه مش فيه نقل " +
                                "ملكية ولا حذف، فالمغادرة هتتاح لما يتضافوا.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("group_owner_note"),
                        )
                    }
                } else {
                    Button(
                        onClick = { model.leave() },
                        enabled = !model.busy,
                        modifier = Modifier.padding(top = Space.section).testTag("group_leave"),
                    ) { Text("مغادرة المجموعة") }
                }
            }
        }
    }
}

@Composable
private fun Notice(text: String?, isError: Boolean, modifier: Modifier = Modifier) {
    if (text == null) return
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = modifier.testTag("group_detail_notice"),
    )
}

@Composable
private fun LeftTheGroup() {
    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.screen)) {
        Text(
            text = "غادرت المجموعة. ارجع بالقائمة اللي ورا.",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("group_left"),
        )
        Text(
            text = "مش هتشوف رسايلها ولا أعضائها تاني، وتقدر ترجع تنضم لو حد باعتلك الكود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs),
        )
    }
}

@Composable
private fun MemberRow(member: GroupMember) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = member.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = GroupsFormat.roleLabel(member.role),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = "${ArabicText.digits(member.points)} نقطة",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xxs),
        )
        HairlineRule(modifier = Modifier.padding(top = Space.xs))
    }
}
