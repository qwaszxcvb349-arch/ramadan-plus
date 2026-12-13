package com.ramadanplus.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.model.GroupChallenge
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.JoinRequest
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.ui.media.AvatarCircle

/**
 * The rest of a group's page: the sheet that adds people (§36 A1-A4), and the sections this app has
 * that the reference frame has no picture of - the join queue, the permissions, the shared board,
 * the challenges, the khatma and the reminders.
 *
 * They are drawn with the same surfaces and the same type as the frame's own rows, so the page reads
 * as one screen instead of a skin with the app's old cards underneath it. Nothing here changes what
 * a call does; every control is the one the model already exposed.
 */

// --- §36 A1 to A4: adding members ------------------------------------------------------------

@Composable
internal fun AddMembersSheet(
    model: GroupDetailModel,
    media: MediaApi,
    onClose: () -> Unit,
) {
    val colors = groupsColors()
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    val scrim = remember { MutableInteractionSource() }
    val sheet = remember { MutableInteractionSource() }

    LaunchedEffect(model) { model.loadInvitable() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            .clickable(interactionSource = scrim, indication = null, onClick = onClose)
            .testTag("group_add_members_scrim"),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    colors.canvas,
                    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                )
                // A tap inside the sheet must not reach the scrim behind it, or the sheet closes
                // every time somebody misses a row.
                .clickable(interactionSource = sheet, indication = null) { }
                .padding(horizontal = GroupsSkin.screenEdge, vertical = 16.dp)
                .testTag("group_add_members_sheet"),
        ) {
            // A2: the title, and the way out of the sheet.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "إضافة أعضاء",
                    style = TextStyle(fontSize = GroupsSkin.barTitleSize, fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText,
                    modifier = Modifier.weight(1f),
                )
                GlassCircleButton(
                    diameter = GroupsSkin.glassCircle,
                    tag = "group_add_members_close",
                    onClick = onClose,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "إغلاق",
                        tint = colors.primaryText,
                        modifier = Modifier.size(GroupsSkin.barGlyph),
                    )
                }
            }
            Text(
                text = "الدعوة بتوصل للأصدقاء بس. اللي مش صديق، ابعتله كود الانضمام.",
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.secondaryText,
                modifier = Modifier.padding(top = 4.dp),
            )

            when {
                model.loadingInvitable && model.invitable.isEmpty() -> Text(
                    text = "بنجيب أصدقاءك…",
                    style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = 12.dp).testTag("group_invite_loading"),
                )

                model.invitableLoaded && model.invitable.isEmpty() -> Text(
                    text = "مفيش صديق لسه مش في المجموعة. ابعت كود الانضمام لأي حد تاني.",
                    style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = 12.dp).testTag("group_invite_empty"),
                )

                else -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 4.dp),
                ) {
                    model.invitable.forEach { person ->
                        AddMemberRow(
                            person = person,
                            media = media,
                            selected = person.id in selected,
                            onToggle = {
                                selected = if (person.id in selected) {
                                    selected - person.id
                                } else {
                                    selected + person.id
                                }
                            },
                        )
                    }
                }
            }

            // A3: the row the reference draws with its switch on. The service has no flag for
            // sending a group's history to the people joining it, so the switch is drawn off and
            // not usable, with the reason under it rather than a promise in a switch that lies.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "إرسال آخر الرسائل",
                        style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
                        color = colors.primaryText,
                    )
                    Text(
                        text = "الخدمة مش بتدعم إرسال رسايل المجموعة القديمة للأعضاء الجداد، " +
                            "فالرسايل اللي قبل الانضمام مش هتوصلهم.",
                        style = TextStyle(fontSize = GroupsSkin.microSize),
                        color = colors.tertiaryText,
                        modifier = Modifier.padding(top = 2.dp).testTag("group_invite_history_note"),
                    )
                }
                Switch(
                    checked = false,
                    onCheckedChange = null,
                    enabled = false,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAction,
                        checkedTrackColor = colors.action,
                    ),
                    modifier = Modifier.testTag("group_invite_send_history"),
                )
            }

            // A4: the primary action at the end of the sheet.
            SkinButton(
                text = "إضافة",
                onClick = {
                    model.invite(selected.toList())
                    onClose()
                },
                tag = "group_invite_add",
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                enabled = selected.isNotEmpty() && !model.busy,
            )
        }
    }
}

/** A2: one person the sheet can add, with the selection circle of §35 S4. */
@Composable
private fun AddMemberRow(
    person: PublicUser,
    media: MediaApi,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    val colors = groupsColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(vertical = GroupsSkin.memberRowPad)
            .testTag("group_invite_row_${person.id}"),
    ) {
        AvatarCircle(
            url = person.avatarUrl,
            media = media,
            size = GroupsSkin.memberAvatar,
            fallbackText = person.displayName,
            tag = "group_invite_avatar_${person.id}",
        )
        Text(
            text = person.displayName,
            style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = GroupsSkin.rowGap),
        )
        SelectionCircle(
            selected = selected,
            tag = "group_invite_check_${person.id}",
            onClick = onToggle,
        )
    }
}

// --- the join queue --------------------------------------------------------------------------

@Composable
internal fun GroupJoinRequestsSection(model: GroupDetailModel) {
    if (!model.canApproveJoinRequests) return
    val colors = groupsColors()
    GroupsSectionHeader(
        text = if (model.joinRequests.isEmpty()) {
            "طلبات الانضمام"
        } else {
            "طلبات الانضمام (" + ArabicText.digits(model.joinRequests.size) + ")"
        },
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
    when {
        model.requestsBusy && !model.joinRequestsLoaded -> Text(
            text = "بنجيب الطلبات…",
            style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
            color = colors.secondaryText,
            modifier = Modifier.testTag("group_requests_loading"),
        )

        !model.joinRequestsLoaded && model.joinRequests.isEmpty() -> Text(
            text = "معرفناش نجيب الطلبات. جرّب تاني.",
            style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
            color = colors.danger,
            modifier = Modifier.testTag("group_requests_unread"),
        )

        model.joinRequests.isEmpty() -> Text(
            text = "مفيش حد مستني.",
            style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
            color = colors.secondaryText,
            modifier = Modifier.testTag("group_requests_none"),
        )

        else -> Column(verticalArrangement = Arrangement.spacedBy(GroupsSkin.cardGap)) {
            model.joinRequests.forEach { request ->
                JoinRequestCard(request = request, model = model)
            }
        }
    }
}

@Composable
private fun JoinRequestCard(request: JoinRequest, model: GroupDetailModel) {
    val colors = groupsColors()
    GroupsCard {
        Text(
            text = request.displayName,
            style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            modifier = Modifier.testTag("group_request_${request.id}"),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            SkinButton(
                text = "موافقة",
                onClick = { model.approveRequest(request) },
                tag = "group_request_${request.id}_approve",
                enabled = !model.requestsBusy,
            )
            SkinButton(
                text = "رفض",
                onClick = { model.rejectRequest(request) },
                tag = "group_request_${request.id}_reject",
                filled = false,
                enabled = !model.requestsBusy,
            )
        }
    }
}

// --- the group's rules -----------------------------------------------------------------------

@Composable
internal fun GroupPermissionsSection(model: GroupDetailModel) {
    val group = model.group ?: return
    val colors = groupsColors()
    GroupsSectionHeader(
        text = "صلاحيات المجموعة",
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
    )
    val locked = !model.canChangeSwitches || model.switchesBusy
    GroupsCard {
        SkinSwitchRow(
            title = "الأعضاء يبعتوا رسايل",
            subtitle = "لما يتقفل، المشرفين بس اللي يبعتوا في المجموعة",
            checked = group.membersCanSend,
            enabled = !locked,
            tag = "group_switch_send",
            onChange = { model.setMemberSwitch(send = it) },
        )
        SkinSwitchRow(
            title = "الأعضاء يعدّلوا معلومات المجموعة",
            subtitle = "الاسم والوصف والصورة",
            checked = group.membersCanEditInfo,
            enabled = !locked,
            tag = "group_switch_edit_info",
            onChange = { model.setMemberSwitch(editInfo = it) },
        )
        SkinSwitchRow(
            title = "الأعضاء يضيفوا أعضاء",
            subtitle = "دعوة الأصدقاء للمجموعة",
            checked = group.membersCanAddMembers,
            enabled = !locked,
            tag = "group_switch_add_members",
            onChange = { model.setMemberSwitch(addMembers = it) },
        )
        SkinSwitchRow(
            title = "الأعضاء يستخدموا رابط الدعوة",
            subtitle = "تغيير كود الانضمام ومشاركته",
            checked = group.membersCanInviteByLink,
            enabled = !locked,
            tag = "group_switch_invite_by_link",
            onChange = { model.setMemberSwitch(inviteByLink = it) },
        )
        SkinSwitchRow(
            title = "الموافقة قبل الانضمام",
            subtitle = "الكود بيسيب طلب، والموافقة بتحصل من هنا",
            checked = group.joinRequestsEnabled,
            enabled = !locked,
            tag = "group_switch_join_requests",
            onChange = { model.setJoinRequests(it) },
        )
    }

    GroupsSectionHeader(
        text = "الرسائل المؤقتة",
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
    Text(
        text = GroupsFormat.disappearingLabel(group.disappearingSeconds),
        style = TextStyle(fontSize = GroupsSkin.microSize),
        color = colors.secondaryText,
        modifier = Modifier.testTag("group_disappearing_state"),
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 8.dp),
    ) {
        GroupsFormat.DISAPPEARING_CHOICES.forEach { (seconds, label) ->
            ChoiceChip(
                text = label,
                selected = group.disappearingSeconds == seconds,
                tag = "group_disappearing_$seconds",
                enabled = model.canEditInfo && !model.switchesBusy,
                onClick = { model.setDisappearing(seconds) },
            )
        }
    }

    val admins = model.members.filter { it.role == "admin" }
    if (model.isOwner && admins.isNotEmpty()) {
        GroupsSectionHeader(
            text = "صلاحيات المشرفين",
            modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
        )
        admins.forEach { admin -> AdminRightsCard(admin = admin, model = model) }
    }
}

@Composable
private fun AdminRightsCard(admin: GroupMember, model: GroupDetailModel) {
    val colors = groupsColors()
    val rights = admin.permissions ?: com.ramadanplus.data.model.AdminRights.ALL
    GroupsCard(modifier = Modifier.padding(bottom = GroupsSkin.cardGap)) {
        Text(
            text = admin.displayName,
            style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            modifier = Modifier.padding(bottom = 4.dp).testTag("group_admin_${admin.userId}"),
        )
        SkinSwitchRow(
            title = "يبعت رسايل",
            subtitle = "",
            checked = rights.canSendMessages,
            enabled = !model.switchesBusy,
            tag = "group_admin_send_${admin.userId}",
            onChange = { model.setAdminRights(admin, rights.copy(canSendMessages = it)) },
        )
        SkinSwitchRow(
            title = "يعدّل معلومات المجموعة",
            subtitle = "",
            checked = rights.canEditInfo,
            enabled = !model.switchesBusy,
            tag = "group_admin_edit_info_${admin.userId}",
            onChange = { model.setAdminRights(admin, rights.copy(canEditInfo = it)) },
        )
        SkinSwitchRow(
            title = "يضيف أعضاء",
            subtitle = "",
            checked = rights.canAddMembers,
            enabled = !model.switchesBusy,
            tag = "group_admin_add_members_${admin.userId}",
            onChange = { model.setAdminRights(admin, rights.copy(canAddMembers = it)) },
        )
        SkinSwitchRow(
            title = "يستخدم رابط الدعوة",
            subtitle = "",
            checked = rights.canInviteByLink,
            enabled = !model.switchesBusy,
            tag = "group_admin_invite_by_link_${admin.userId}",
            onChange = { model.setAdminRights(admin, rights.copy(canInviteByLink = it)) },
        )
    }
}

// --- the shared board ------------------------------------------------------------------------

@Composable
internal fun GroupBoardSection(model: GroupDetailModel) {
    val colors = groupsColors()
    GroupsSectionHeader(
        text = "لوحة المجموعة",
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
    if (model.standings.isEmpty()) {
        Text(
            text = "اللوحة بتتكوّن لما يبقى في المجموعة نقاط.",
            style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
            color = colors.secondaryText,
            modifier = Modifier.testTag("group_board_empty"),
        )
        return
    }
    GroupsCard {
        model.standings.forEachIndexed { index, standing ->
            if (index > 0) GroupsDivider()
            Text(
                text = GroupsFormat.standingLine(index + 1, standing),
                style = TextStyle(fontSize = GroupsSkin.rowMetaSize),
                color = colors.primaryText,
                modifier = Modifier.padding(vertical = 8.dp).testTag("group_board_row_${standing.userId}"),
            )
        }
    }
}

// --- the challenges --------------------------------------------------------------------------

@Composable
internal fun GroupChallengesSection(model: GroupDetailModel) {
    val colors = groupsColors()
    GroupsSectionHeader(
        text = "التحديات",
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
    if (model.challenges.isEmpty()) {
        Text(
            text = "لسه مفيش تحدّي في المجموعة.",
            style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
            color = colors.secondaryText,
            modifier = Modifier.testTag("group_challenges_empty"),
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(GroupsSkin.cardGap)) {
            model.challenges.forEach { challenge ->
                ChallengeCard(challenge = challenge, model = model)
            }
        }
    }
    if (model.canManage) {
        NewChallengeForm(model)
    }
}

@Composable
private fun ChallengeCard(challenge: GroupChallenge, model: GroupDetailModel) {
    val colors = groupsColors()
    val open = model.openChallenge?.takeIf { it.id == challenge.id }
    GroupsCard {
        Text(
            text = challenge.title,
            style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
        )
        Text(
            text = "الهدف: " + GroupsFormat.challengeTargetLine(challenge),
            style = TextStyle(fontSize = GroupsSkin.rowMetaSize),
            color = colors.secondaryText,
            modifier = Modifier.padding(top = 2.dp),
        )
        Text(
            text = GroupsFormat.challengeParticipantsLine(challenge),
            style = TextStyle(fontSize = GroupsSkin.microSize),
            color = colors.tertiaryText,
            modifier = Modifier.padding(top = 2.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            if (open == null) {
                SkinTextAction(
                    text = "التقدّم",
                    enabled = true,
                    tag = "group_challenge_open_${challenge.id}",
                    onClick = { model.openChallenge(challenge) },
                )
            } else {
                SkinTextAction(
                    text = "اقفل التقدّم",
                    enabled = true,
                    tag = "group_challenge_close_${challenge.id}",
                    onClick = { model.closeChallenge() },
                )
            }
            SkinTextAction(
                text = "انضم للتحدي",
                enabled = !model.busy,
                tag = "group_challenge_join_${challenge.id}",
                onClick = { model.joinChallenge(challenge) },
            )
        }
        if (open != null) {
            if (open.participants.isEmpty()) {
                Text(
                    text = "لسه محدش انضم.",
                    style = TextStyle(fontSize = GroupsSkin.microSize),
                    color = colors.tertiaryText,
                    modifier = Modifier.padding(top = 4.dp),
                )
            } else {
                open.participants.forEach { participant ->
                    Text(
                        text = participant.displayName + " · " +
                            ArabicText.digits(participant.progress) + " من " +
                            ArabicText.digits(open.targetValue),
                        style = TextStyle(fontSize = GroupsSkin.microSize),
                        color = colors.secondaryText,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NewChallengeForm(model: GroupDetailModel) {
    var title by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var typeIndex by remember { mutableStateOf(0) }
    var days by remember { mutableStateOf("7") }
    val types = GroupChallenge.TARGET_TYPES

    GroupsCard(modifier = Modifier.padding(top = GroupsSkin.cardGap)) {
        GroupsSectionHeader("تحدّي جديد")
        OutlinedGroupField(
            value = title,
            onValueChange = { title = it },
            placeholder = "اسم التحدي",
            tag = "group_challenge_title",
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            types.forEachIndexed { index, type ->
                ChoiceChip(
                    text = GroupsFormat.challengeTargetLabel(type),
                    selected = typeIndex == index,
                    tag = "group_challenge_type_$type",
                    enabled = true,
                    onClick = { typeIndex = index },
                )
            }
        }
        OutlinedGroupField(
            value = target,
            onValueChange = { typed -> target = typed.filter { it.isDigit() } },
            placeholder = "الهدف (" + GroupsFormat.challengeTargetLabel(types[typeIndex]) + ")",
            tag = "group_challenge_target",
            modifier = Modifier.padding(top = 8.dp),
            numeric = true,
        )
        OutlinedGroupField(
            value = days,
            onValueChange = { typed -> days = typed.filter { it.isDigit() } },
            placeholder = "المدة بالأيام (١ إلى ٣٠)",
            tag = "group_challenge_days",
            modifier = Modifier.padding(top = 8.dp),
            numeric = true,
        )
        SkinButton(
            text = "ابدأ التحدي",
            onClick = {
                model.createChallenge(
                    title = title,
                    targetType = types[typeIndex],
                    targetValue = target.toIntOrNull() ?: 0,
                    days = days.toIntOrNull() ?: 1,
                )
            },
            tag = "group_challenge_create",
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            enabled = !model.busy,
        )
    }
}

// --- the group's khatma ----------------------------------------------------------------------

@Composable
internal fun GroupKhatmaSection(model: GroupDetailModel) {
    val colors = groupsColors()
    GroupsSectionHeader(
        text = "ختمة المجموعة",
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
    val khatma = model.khatma
    if (khatma == null) {
        GroupsCard {
            Text(
                text = "مفيش ختمة في المجموعة دي. لو بدأتها، الـ٦٠٤ صفحة بتتقسم على الأعضاء.",
                style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                color = colors.secondaryText,
                modifier = Modifier.testTag("group_khatma_none"),
            )
            if (model.canManage) {
                SkinButton(
                    text = "ابدأ ختمة",
                    onClick = { model.startKhatma() },
                    tag = "group_khatma_start",
                    modifier = Modifier.padding(top = 12.dp),
                    enabled = !model.busy,
                )
            }
        }
        return
    }
    var pages by remember { mutableStateOf("") }
    GroupsCard {
        Text(
            text = GroupsFormat.khatmaProgressLine(khatma),
            style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            modifier = Modifier.testTag("group_khatma_progress"),
        )
        khatma.assignments.forEach { assignment ->
            Text(
                text = assignment.displayName + " · " +
                    GroupsFormat.khatmaShareLine(assignment.fromPage, assignment.toPage, assignment.pagesRead),
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.secondaryText,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (khatma.complete) {
            Text(
                text = "الختمة كملت. تقبّل الله.",
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.action,
                modifier = Modifier.padding(top = 4.dp).testTag("group_khatma_complete"),
            )
        }
        OutlinedGroupField(
            value = pages,
            onValueChange = { typed -> pages = typed.filter { it.isDigit() } },
            placeholder = "قرأت كام صفحة من نصيبك",
            tag = "group_khatma_pages",
            modifier = Modifier.padding(top = 12.dp),
            numeric = true,
        )
        SkinButton(
            text = "حدّث قراءتي",
            onClick = { model.reportPages(pages.toIntOrNull() ?: 0) },
            tag = "group_khatma_report",
            modifier = Modifier.padding(top = 8.dp),
            enabled = !model.busy && pages.isNotBlank(),
        )
    }
}

// --- the reminders ---------------------------------------------------------------------------

@Composable
internal fun GroupRemindersSection(model: GroupDetailModel) {
    val colors = groupsColors()
    GroupsSectionHeader(
        text = "تذكيرات المجموعة",
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
    if (model.reminders.isEmpty()) {
        Text(
            text = "لسه مفيش تذكير في المجموعة.",
            style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
            color = colors.secondaryText,
            modifier = Modifier.testTag("group_reminders_empty"),
        )
    } else {
        GroupsCard {
            model.reminders.forEach { reminder ->
                Text(
                    text = GroupsFormat.reminderLine(reminder),
                    style = TextStyle(fontSize = GroupsSkin.rowMetaSize),
                    color = colors.primaryText,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            Text(
                text = "التذكير بيتسجّل على السيرفر. الإشعار منه لحد الأعضاء محتاج محرك الإشعارات، " +
                    "فدلوقتي هو مكتوب هنا على الجهاز اللي كتبه.",
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.tertiaryText,
                modifier = Modifier.padding(top = 4.dp).testTag("group_reminders_note"),
            )
        }
    }
    if (model.canManage) {
        var text by remember { mutableStateOf("") }
        var hours by remember { mutableStateOf("12") }
        GroupsCard(modifier = Modifier.padding(top = GroupsSkin.cardGap)) {
            GroupsSectionHeader("تذكير جديد")
            OutlinedGroupField(
                value = text,
                onValueChange = { text = it },
                placeholder = "نص التذكير",
                tag = "group_reminder_text",
                modifier = Modifier.padding(top = 8.dp),
            )
            OutlinedGroupField(
                value = hours,
                onValueChange = { typed -> hours = typed.filter { it.isDigit() } },
                placeholder = "بعد كام ساعة (١ إلى ٧٢)",
                tag = "group_reminder_hours",
                modifier = Modifier.padding(top = 8.dp),
                numeric = true,
            )
            SkinButton(
                text = "سجّل التذكير",
                onClick = { model.remind(text, hours.toIntOrNull() ?: 12) },
                tag = "group_reminder_create",
                modifier = Modifier.padding(top = 8.dp),
                enabled = !model.busy,
            )
        }
    }
}

// --- the small pieces ------------------------------------------------------------------------

/** One switch with its two lines, in the skin's colours. */
@Composable
private fun SkinSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    val colors = groupsColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
                color = colors.primaryText,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = TextStyle(fontSize = GroupsSkin.microSize),
                    color = colors.tertiaryText,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAction,
                checkedTrackColor = colors.action,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}

/** A pill that is one of a small set of choices - the timer, a challenge's target. */
@Composable
private fun ChoiceChip(
    text: String,
    selected: Boolean,
    tag: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = groupsColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(GroupsSkin.chipHeight)
            .background(
                if (selected) colors.action else colors.surfaceHigh,
                RoundedCornerShape(GroupsSkin.chipRadius),
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(tag),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = GroupsSkin.chipLabelSize),
            color = if (selected) colors.onAction else colors.primaryText,
            maxLines = 1,
        )
    }
}

/** A confirmation, in the skin's words, over the page that asked for it. */
@Composable
internal fun GroupConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    tag: String,
    danger: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = groupsColors()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold)) },
        text = { Text(text = body, style = TextStyle(fontSize = GroupsSkin.smallLabelSize)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(tag)) {
                Text(
                    text = confirmLabel,
                    style = TextStyle(fontSize = GroupsSkin.buttonLabelSize, fontWeight = FontWeight.SemiBold),
                    color = if (danger) colors.danger else colors.action,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("${tag}_cancel")) {
                Text(text = "رجوع", style = TextStyle(fontSize = GroupsSkin.buttonLabelSize))
            }
        },
    )
}

/** §27 G1's more action: the two changes the page's own rows do not carry. */
@Composable
internal fun RenameGroupDialog(
    current: String,
    busy: Boolean,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(current) { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "اسم المجموعة",
                style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
            )
        },
        text = {
            Column {
                OutlinedGroupField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "اسم المجموعة",
                    tag = "group_rename_field",
                )
                Text(
                    text = "الحد " + ArabicText.digits(GroupDetailModel.NAME_MAX) + " حرف.",
                    style = TextStyle(fontSize = GroupsSkin.microSize),
                    color = groupsColors().tertiaryText,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onRename(name) },
                enabled = name.isNotBlank() && !busy,
                modifier = Modifier.testTag("group_rename_save"),
            ) {
                Text(
                    text = "حفظ",
                    style = TextStyle(fontSize = GroupsSkin.buttonLabelSize, fontWeight = FontWeight.SemiBold),
                    color = groupsColors().action,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("group_rename_cancel")) {
                Text(text = "إلغاء", style = TextStyle(fontSize = GroupsSkin.buttonLabelSize))
            }
        },
    )
}
