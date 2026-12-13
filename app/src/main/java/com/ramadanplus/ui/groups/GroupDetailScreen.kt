package com.ramadanplus.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.model.AdminRights
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.JoinRequest
import com.ramadanplus.data.model.GroupChallenge
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.ui.nav.AppDeps
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.ui.chat.ChatRealtimeHub

/**
 * One group: who is in it, its join code, the way into its chat, and the way out.
 *
 * The chat is not created here. The group already carries its conversation id, so the button hands
 * that id to [onOpenChat] and chat owns everything after it - that is the contract's rule, and it
 * is why this screen never calls `chat.groupConversation()`.
 *
 * An owner gets no leave button and does get the delete one: the API refuses a leave to an owner
 * (`conflict` in the contract, `forbidden` in the in-memory service) and there is no ownership
 * transfer in v1, so deleting is the owner's only way out of a group they no longer want.
 *
 * Everything else on this screen - the shared board, the challenges, the khatma, the reminders and
 * the member actions - is the same group, so it lives on the same route. No new route, no new
 * screen for the build stream to register.
 */
@Composable
fun GroupDetailScreen(
    groupId: String,
    onBack: () -> Unit = {},
    onOpenChat: (conversationId: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data = remember(context) { AppDeps.data(context) }
    val media = remember(context) { AppDeps.media(context) }
    val model = remember(groupId, scope) {
        GroupDetailModel(data.groups, scope, groupId, data.friends, media)
    }

    LaunchedEffect(model) { model.load() }

    // A group changed on another phone. The event names the part that changed and the model reads
    // that part again; nothing is drawn from the event itself.
    DisposableEffect(model) {
        val listener: (ChatEvent) -> Unit = { event ->
            if (event is ChatEvent.GroupUpdate && event.groupId == groupId) {
                model.onGroupUpdate(event.kind, event.userId)
            }
        }
        ChatRealtimeHub.addListener(listener)
        onDispose { ChatRealtimeHub.removeListener(listener) }
    }

    val group = model.group

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .testTag("screen_group_detail"),
    ) {
        // A screen with no way out but the system back button is a dead end on a device whose
        // gesture bar is hidden. The label names the place it returns to, like the archived list's.
        TextButton(
            onClick = onBack,
            modifier = Modifier.padding(top = Space.xs).testTag("group_detail_back"),
        ) { Text("رجوع للمجموعات") }

        when {
            model.removed -> RemovedFromGroup()
            model.left -> LeftTheGroup()

            model.deleted -> DeletedTheGroup()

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
                // The group's picture, beside its name. Only an owner or an admin sees the controls;
                // everyone else sees the picture the group has.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = Space.stack),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.stack),
                ) {
                    com.ramadanplus.ui.media.AvatarCircle(
                        url = group.avatarUrl,
                        media = media,
                        size = 56.dp,
                        fallbackText = group.name,
                        tag = "group_avatar",
                    )
                    if (model.canEditInfo) {
                        Column(modifier = Modifier.weight(1f)) {
                            com.ramadanplus.ui.media.AvatarControls(
                                currentUrl = group.avatarUrl,
                                busy = model.avatarBusy,
                                message = null,
                                messageIsError = false,
                                onPick = { uri ->
                                    readGroupPicture(context, uri) { bytes, mime ->
                                        model.changeAvatar(bytes, mime)
                                    }
                                },
                                onRemove = { model.removeAvatar() },
                                tagPrefix = "group_avatar",
                            )
                        }
                    }
                }

                val description = group.description
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xs).testTag("group_detail_description"),
                    )
                }
                // The description is the one piece of group info an owner or an admin can change
                // from here; the name and the picture are set where they are drawn, above.
                if (model.canEditInfo) {
                    var editingDescription by remember { mutableStateOf(false) }
                    var descriptionDraft by remember { mutableStateOf(description.orEmpty()) }
                    if (editingDescription) {
                        OutlinedTextField(
                            value = descriptionDraft,
                            onValueChange = { descriptionDraft = it },
                            label = { Text("وصف المجموعة") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = Space.xs)
                                .testTag("group_description_field"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
                            Button(
                                onClick = {
                                    model.saveDescription(descriptionDraft)
                                    editingDescription = false
                                },
                                enabled = !model.descriptionBusy,
                                modifier = Modifier.testTag("group_description_save"),
                            ) { Text("حفظ") }
                            TextButton(
                                onClick = {
                                    descriptionDraft = description.orEmpty()
                                    editingDescription = false
                                },
                                modifier = Modifier.testTag("group_description_cancel"),
                            ) { Text("إلغاء") }
                        }
                    } else {
                        TextButton(
                            onClick = {
                                descriptionDraft = description.orEmpty()
                                editingDescription = true
                            },
                            modifier = Modifier.padding(top = Space.xs).testTag("group_description_edit"),
                        ) { Text(if (description.isNullOrBlank()) "أضف وصف للمجموعة" else "عدّل الوصف") }
                    }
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
                // Rotating the code is the one action here that hurts somebody else: whoever is
                // holding the old one is turned away the moment it returns. So it asks first, and
                // the wording says exactly that rather than "change the code".
                if (!joinCode.isNullOrBlank() && model.canUseInviteLink) {
                    var confirmingReset by remember { mutableStateOf(false) }
                    if (confirmingReset) {
                        Text(
                            text = "لو غيّرت الكود، اللي معاه القديم مش هيعرف ينضم تاني. مفيش رجوع للكود القديم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = Space.xs).testTag("group_reset_code_warning"),
                        )
                        Row(
                            modifier = Modifier.padding(top = Space.xs),
                            horizontalArrangement = Arrangement.spacedBy(Space.chip),
                        ) {
                            Button(
                                onClick = {
                                    model.resetJoinCode()
                                    confirmingReset = false
                                },
                                enabled = !model.resetBusy,
                                modifier = Modifier.testTag("group_reset_code_confirm"),
                            ) { Text("أيوه، غيّره") }
                            TextButton(
                                onClick = { confirmingReset = false },
                                modifier = Modifier.testTag("group_reset_code_cancel"),
                            ) { Text("إلغاء") }
                        }
                    } else {
                        TextButton(
                            onClick = { confirmingReset = true },
                            modifier = Modifier.padding(top = Space.xs).testTag("group_reset_code"),
                        ) { Text("غيّر كود الانضمام") }
                    }
                }

                GroupPermissions(model)

                val conversationId = group.conversationId
                if (!conversationId.isNullOrBlank()) {
                    Button(
                        onClick = { onOpenChat(conversationId) },
                        modifier = Modifier.padding(top = Space.stack).testTag("group_open_chat"),
                    ) { Text("المحادثة") }
                }

                SharedBoard(model)

                Challenges(model)

                GroupKhatmaCard(model)

                GroupReminders(model)

                SectionHeading("الأعضاء", modifier = Modifier.padding(top = Space.section))
                // Only over a roster that arrived: a search field above "بنجيب الأعضاء…" invites
                // somebody to type into a list that is not there yet.
                if (model.members.isNotEmpty()) {
                    OutlinedTextField(
                        value = model.memberQuery,
                        onValueChange = { model.memberQuery = it },
                        singleLine = true,
                        label = { Text("ابحث في الأعضاء") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Space.stack)
                            .testTag("group_members_search"),
                    )
                }
                if (model.members.isEmpty()) {
                    Text(
                        text = "بنجيب الأعضاء…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.stack).testTag("group_members_loading"),
                    )
                } else if (model.visibleMembers.isEmpty()) {
                    Text(
                        text = "مفيش عضو بالاسم ده.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.stack).testTag("group_members_no_match"),
                    )
                } else {
                    model.visibleMembers.forEach { member -> MemberRow(member, model) }
                }

                JoinRequestsSection(model)

                if (model.canAddMembers) InviteSection(model)

                if (group.myRole == "owner") {
                    OwnerDangerZone(model)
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
private fun SharedBoard(model: GroupDetailModel) {
    SectionHeading("لوحة المجموعة", modifier = Modifier.padding(top = Space.section))
    if (model.standings.isEmpty()) {
        Text(
            text = "اللوحة بتتكوّن لما يبقى في المجموعة نقاط.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.stack).testTag("group_board_empty"),
        )
        return
    }
    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
        model.standings.forEachIndexed { index, standing ->
            Text(
                text = GroupsFormat.standingLine(index + 1, standing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = if (index == 0) Space.hairline else Space.xs)
                    .testTag("group_board_row_${standing.userId}"),
            )
        }
    }
}

@Composable
private fun Challenges(model: GroupDetailModel) {
    SectionHeading("التحديات", modifier = Modifier.padding(top = Space.section))
    if (model.challenges.isEmpty()) {
        Text(
            text = "لسه مفيش تحدّي في المجموعة.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.stack).testTag("group_challenges_empty"),
        )
    } else {
        model.challenges.forEach { challenge ->
            ChallengeCard(challenge, model)
        }
    }
    if (model.canManage) {
        NewChallengeForm(model)
    }
}

@Composable
private fun ChallengeCard(challenge: GroupChallenge, model: GroupDetailModel) {
    val open = model.openChallenge?.takeIf { it.id == challenge.id }
    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
        Text(
            text = challenge.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "الهدف: " + GroupsFormat.challengeTargetLine(challenge),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xxs),
        )
        Text(
            text = GroupsFormat.challengeParticipantsLine(challenge),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xxs),
        )
        Row(
            modifier = Modifier.padding(top = Space.stack),
            horizontalArrangement = Arrangement.spacedBy(Space.chip),
        ) {
            if (open == null) {
                TextButton(
                    onClick = { model.openChallenge(challenge) },
                    modifier = Modifier.testTag("group_challenge_open_${challenge.id}"),
                ) { Text("التقدّم") }
            } else {
                TextButton(
                    onClick = { model.closeChallenge() },
                    modifier = Modifier.testTag("group_challenge_close_${challenge.id}"),
                ) { Text("اقفل التقدّم") }
            }
            TextButton(
                onClick = { model.joinChallenge(challenge) },
                enabled = !model.busy,
                modifier = Modifier.testTag("group_challenge_join_${challenge.id}"),
            ) { Text("انضم للتحدي") }
        }
        if (open != null) {
            open.participants.forEach { participant ->
                Text(
                    text = participant.displayName + " · " + ArabicText.digits(participant.progress) +
                        " من " + ArabicText.digits(open.targetValue),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.xs),
                )
            }
            if (open.participants.isEmpty()) {
                Text(
                    text = "لسه محدش انضم.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.xs),
                )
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

    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
        SectionHeading("تحدّي جديد")
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("اسم التحدي") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = Space.stack).testTag("group_challenge_title"),
        )
        Row(
            modifier = Modifier.padding(top = Space.stack),
            horizontalArrangement = Arrangement.spacedBy(Space.chip),
        ) {
            types.forEachIndexed { index, type ->
                TextButton(
                    onClick = { typeIndex = index },
                    modifier = Modifier.testTag("group_challenge_type_$type"),
                ) {
                    Text(
                        text = GroupsFormat.challengeTargetLabel(type),
                        color = if (typeIndex == index) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
        OutlinedTextField(
            value = target,
            onValueChange = { target = it.filter { character -> character.isDigit() } },
            label = { Text("الهدف (" + GroupsFormat.challengeTargetLabel(types[typeIndex]) + ")") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(top = Space.stack).testTag("group_challenge_target"),
        )
        OutlinedTextField(
            value = days,
            onValueChange = { days = it.filter { character -> character.isDigit() } },
            label = { Text("المدة بالأيام (١ إلى ٣٠)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(top = Space.stack).testTag("group_challenge_days"),
        )
        Button(
            onClick = {
                model.createChallenge(
                    title = title,
                    targetType = types[typeIndex],
                    targetValue = target.toIntOrNull() ?: 0,
                    days = days.toIntOrNull() ?: 1,
                )
            },
            enabled = !model.busy,
            modifier = Modifier.padding(top = Space.stack).testTag("group_challenge_create"),
        ) { Text("ابدأ التحدي") }
    }
}

@Composable
private fun GroupKhatmaCard(model: GroupDetailModel) {
    SectionHeading("ختمة المجموعة", modifier = Modifier.padding(top = Space.section))
    val khatma = model.khatma
    if (khatma == null) {
        RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
            Text(
                text = "مفيش ختمة في المجموعة دي. لو بدأتها، الـ٦٠٤ صفحة بتتقسم على الأعضاء.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("group_khatma_none"),
            )
            if (model.canManage) {
                Button(
                    onClick = { model.startKhatma() },
                    enabled = !model.busy,
                    modifier = Modifier.padding(top = Space.stack).testTag("group_khatma_start"),
                ) { Text("ابدأ ختمة") }
            }
        }
        return
    }
    var pages by remember { mutableStateOf("") }
    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
        Text(
            text = GroupsFormat.khatmaProgressLine(khatma),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("group_khatma_progress"),
        )
        khatma.assignments.forEach { assignment ->
            Text(
                text = assignment.displayName + " · " +
                    GroupsFormat.khatmaShareLine(assignment.fromPage, assignment.toPage, assignment.pagesRead),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs),
            )
        }
        if (khatma.complete) {
            Text(
                text = "الختمة كملت. تقبّل الله.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = Space.xs).testTag("group_khatma_complete"),
            )
        }
        OutlinedTextField(
            value = pages,
            onValueChange = { pages = it.filter { character -> character.isDigit() } },
            label = { Text("قرأت كام صفحة من نصيبك") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(top = Space.stack).testTag("group_khatma_pages"),
        )
        Button(
            onClick = { model.reportPages(pages.toIntOrNull() ?: 0) },
            enabled = !model.busy && pages.isNotBlank(),
            modifier = Modifier.padding(top = Space.stack).testTag("group_khatma_report"),
        ) { Text("حدّث قراءتي") }
    }
}

@Composable
private fun GroupReminders(model: GroupDetailModel) {
    SectionHeading("تذكيرات المجموعة", modifier = Modifier.padding(top = Space.section))
    if (model.reminders.isEmpty()) {
        Text(
            text = "لسه مفيش تذكير في المجموعة.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.stack).testTag("group_reminders_empty"),
        )
    } else {
        RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
            model.reminders.forEach { reminder ->
                Text(
                    text = GroupsFormat.reminderLine(reminder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = Space.xs),
                )
            }
            Text(
                text = "التذكير بيتسجّل على السيرفر. الإشعار منه لحد الأعضاء محتاج محرك الإشعارات، " +
                    "فدلوقتي هو مكتوب هنا على الجهاز اللي كتبه.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs).testTag("group_reminders_note"),
            )
        }
    }
    if (model.canManage) {
        var text by remember { mutableStateOf("") }
        var hours by remember { mutableStateOf("12") }
        RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
            SectionHeading("تذكير جديد")
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("نص التذكير") },
                modifier = Modifier.fillMaxWidth().padding(top = Space.stack).testTag("group_reminder_text"),
            )
            OutlinedTextField(
                value = hours,
                onValueChange = { hours = it.filter { character -> character.isDigit() } },
                label = { Text("بعد كام ساعة (١ إلى ٧٢)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().padding(top = Space.stack).testTag("group_reminder_hours"),
            )
            Button(
                onClick = { model.remind(text, hours.toIntOrNull() ?: 12) },
                enabled = !model.busy,
                modifier = Modifier.padding(top = Space.stack).testTag("group_reminder_create"),
            ) { Text("سجّل التذكير") }
        }
    }
}

/**
 * Who is waiting to be let in.
 *
 * Only someone who may add members sees the section at all, so a member never reads a queue they
 * cannot answer. The count is in the heading because that is what the person came for.
 */
@Composable
private fun JoinRequestsSection(model: GroupDetailModel) {
    if (!model.canApproveJoinRequests) return
    SectionHeading(
        if (model.joinRequests.isEmpty()) "طلبات الانضمام"
        else "طلبات الانضمام (${model.joinRequests.size})",
        modifier = Modifier.padding(top = Space.section),
    )
    when {
        model.requestsBusy && !model.joinRequestsLoaded -> Text(
            text = "بنجيب الطلبات…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.stack).testTag("group_requests_loading"),
        )
        !model.joinRequestsLoaded && model.joinRequests.isEmpty() -> Text(
            text = "معرفناش نجيب الطلبات. جرّب تاني.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = Space.stack).testTag("group_requests_unread"),
        )
        model.joinRequests.isEmpty() -> Text(
            text = "مفيش حد مستني.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.stack).testTag("group_requests_none"),
        )
        else -> model.joinRequests.forEach { request -> JoinRequestRow(request, model) }
    }
}

@Composable
private fun JoinRequestRow(request: JoinRequest, model: GroupDetailModel) {
    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
        Text(
            text = request.displayName,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("group_request_${request.id}"),
        )
        Row(modifier = Modifier.padding(top = Space.stack)) {
            Button(
                onClick = { model.approveRequest(request) },
                enabled = !model.requestsBusy,
                modifier = Modifier.testTag("group_request_${request.id}_approve"),
            ) { Text("موافقة") }
            TextButton(
                onClick = { model.rejectRequest(request) },
                enabled = !model.requestsBusy,
                modifier = Modifier.padding(start = Space.stack)
                    .testTag("group_request_${request.id}_reject"),
            ) { Text("رفض") }
        }
    }
}

@Composable
private fun InviteSection(model: GroupDetailModel) {
    SectionHeading("دعوة أصحاب", modifier = Modifier.padding(top = Space.section))
    Text(
        text = "الدعوة بتوصل للأصدقاء بس. اللي مش صديق، ابعتله كود الانضمام.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Space.stack).testTag("group_invite_help"),
    )
    Button(
        onClick = { model.loadInvitable() },
        enabled = !model.loadingInvitable,
        modifier = Modifier.padding(top = Space.stack).testTag("group_invite_load"),
    ) { Text("هات أصدقائي") }
    if (model.loadingInvitable) {
        Text(
            text = "بنجيب أصدقاءك…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs).testTag("group_invite_loading"),
        )
    }
    model.invitable.forEach { person ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.stack),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = person.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            TextButton(
                onClick = { model.invite(listOf(person.id)) },
                enabled = !model.busy,
                modifier = Modifier.testTag("group_invite_${person.id}"),
            ) { Text("ادعُ") }
        }
    }
}

@Composable
private fun OwnerDangerZone(model: GroupDetailModel) {
    var confirming by remember { mutableStateOf(false) }
    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.section)) {
        Text(
            text = "أنت مالك المجموعة، فمينفعش تغادرها. الإصدار ده مش فيه نقل ملكية، " +
                "فالحذف هو الطريق الوحيد لو مش عايزها.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("group_owner_note"),
        )
        if (!confirming) {
            Button(
                onClick = { confirming = true },
                modifier = Modifier.padding(top = Space.stack).testTag("group_delete_open"),
            ) { Text("حذف المجموعة") }
        } else {
            Text(
                text = "الحذف بيشيل المجموعة وأعضائها ومحادثتها. مفيش رجوع.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = Space.stack).testTag("group_delete_warning"),
            )
            Row(
                modifier = Modifier.padding(top = Space.stack),
                horizontalArrangement = Arrangement.spacedBy(Space.chip),
            ) {
                Button(
                    onClick = { model.deleteGroup() },
                    enabled = !model.busy,
                    modifier = Modifier.testTag("group_delete_confirm"),
                ) { Text("احذف") }
                TextButton(
                    onClick = { confirming = false },
                    modifier = Modifier.testTag("group_delete_cancel"),
                ) { Text("إلغاء") }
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

/**
 * The card for a person somebody else removed.
 *
 * It never says "you left": they did not. The way out of the screen is the back control at the top,
 * which is already there, and re-joining is by the code, as it is for anyone outside the group.
 */
@Composable
private fun RemovedFromGroup() {
    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.screen)) {
        Text(
            text = "مش بقيت عضو في المجموعة دي.",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("group_removed"),
        )
        Text(
            text = "حد شالك منها. مش هتشوف رسايلها ولا أعضائها، وتقدر ترجع تنضم لو حد باعتلك الكود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs),
        )
    }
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
private fun DeletedTheGroup() {
    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.screen)) {
        Text(
            text = "اتحذفت المجموعة. ارجع بالقائمة اللي ورا.",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("group_deleted"),
        )
        Text(
            text = "مفيش أعضاء ولا رسايل بعد كده، والكود بتاعها مبقاش ينفع.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs),
        )
    }
}

/**
 * The four member switches, and the owner's rights over each admin.
 *
 * A section of this screen rather than a screen of its own: every group setting in this app is a
 * section here (members, board, challenges, khatma, reminders), and four switches do not deserve
 * the only separate route of its kind. Only the owner, or an admin holding can_edit_info, gets
 * working switches; everyone else sees the same four, read only.
 */
@Composable
private fun GroupPermissions(model: GroupDetailModel) {
    val group = model.group ?: return
    SectionHeading("صلاحيات المجموعة", modifier = Modifier.padding(top = Space.section))
    val locked = !model.canChangeSwitches || model.switchesBusy
    SwitchRow(
        title = "الأعضاء يبعتوا رسايل",
        subtitle = "لما يتقفل، المشرفين بس اللي يبعتوا في المجموعة",
        checked = group.membersCanSend,
        enabled = !locked,
        tag = "group_switch_send",
        onChange = { model.setMemberSwitch(send = it) },
    )
    SwitchRow(
        title = "الأعضاء يعدّلوا معلومات المجموعة",
        subtitle = "الاسم والوصف والصورة",
        checked = group.membersCanEditInfo,
        enabled = !locked,
        tag = "group_switch_edit_info",
        onChange = { model.setMemberSwitch(editInfo = it) },
    )
    SwitchRow(
        title = "الأعضاء يضيفوا أعضاء",
        subtitle = "دعوة الأصدقاء للمجموعة",
        checked = group.membersCanAddMembers,
        enabled = !locked,
        tag = "group_switch_add_members",
        onChange = { model.setMemberSwitch(addMembers = it) },
    )
    SwitchRow(
        title = "الأعضاء يستخدموا رابط الدعوة",
        subtitle = "تغيير كود الانضمام ومشاركته",
        checked = group.membersCanInviteByLink,
        enabled = !locked,
        tag = "group_switch_invite_by_link",
        onChange = { model.setMemberSwitch(inviteByLink = it) },
    )

    // Not a member switch: how people get in is the group's own rule, so it sits after the four
    // and is drawn with the same read-only treatment for whoever may not change it.
    SwitchRow(
        title = "الموافقة قبل الانضمام",
        subtitle = "الكود بيسيب طلب، والموافقة بتحصل من هنا",
        checked = group.joinRequestsEnabled,
        enabled = !locked,
        tag = "group_switch_join_requests",
        onChange = { model.setJoinRequests(it) },
    )

    // The timer is the group's own rule about how long a message lives, so it sits with the other
    // group settings and not with the four member switches.
    SectionHeading("الرسايل المؤقتة", modifier = Modifier.padding(top = Space.section))
    Text(
        text = GroupsFormat.disappearingLabel(group.disappearingSeconds),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Space.xs).testTag("group_disappearing_state"),
    )
    Row(modifier = Modifier.padding(top = Space.stack)) {
        GroupsFormat.DISAPPEARING_CHOICES.forEach { (seconds, label) ->
            TextButton(
                onClick = { model.setDisappearing(seconds) },
                enabled = model.canEditInfo && !model.switchesBusy,
                modifier = Modifier.testTag("group_disappearing_$seconds"),
            ) { Text(label) }
        }
    }

    val admins = model.members.filter { it.role == "admin" }
    if (model.isOwner && admins.isNotEmpty()) {
        SectionHeading("صلاحيات المشرفين", modifier = Modifier.padding(top = Space.section))
        for (admin in admins) {
            val rights = admin.permissions ?: AdminRights.ALL
            Text(
                text = admin.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = Space.stack).testTag("group_admin_${admin.userId}"),
            )
            SwitchRow(
                title = "يبعت رسايل",
                subtitle = "",
                checked = rights.canSendMessages,
                enabled = !model.switchesBusy,
                tag = "group_admin_send_${admin.userId}",
                onChange = { model.setAdminRights(admin, rights.copy(canSendMessages = it)) },
            )
            SwitchRow(
                title = "يعدّل معلومات المجموعة",
                subtitle = "",
                checked = rights.canEditInfo,
                enabled = !model.switchesBusy,
                tag = "group_admin_edit_info_${admin.userId}",
                onChange = { model.setAdminRights(admin, rights.copy(canEditInfo = it)) },
            )
            SwitchRow(
                title = "يضيف أعضاء",
                subtitle = "",
                checked = rights.canAddMembers,
                enabled = !model.switchesBusy,
                tag = "group_admin_add_members_${admin.userId}",
                onChange = { model.setAdminRights(admin, rights.copy(canAddMembers = it)) },
            )
            SwitchRow(
                title = "يستخدم رابط الدعوة",
                subtitle = "",
                checked = rights.canInviteByLink,
                enabled = !model.switchesBusy,
                tag = "group_admin_invite_by_link_${admin.userId}",
                onChange = { model.setAdminRights(admin, rights.copy(canInviteByLink = it)) },
            )
        }
    }
}

/** One switch with its two lines, the shape the notification settings already use. */
@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun MemberRow(member: GroupMember, model: GroupDetailModel) {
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
        // The owner changes roles; the owner and the admins remove people. The owner is never
        // removable and an admin never removes another admin, which is what the server enforces,
        // so the buttons are not drawn where the call could only fail.
        if (member.role != "owner" && (model.isOwner || model.canManage)) {
            Row(
                modifier = Modifier.padding(top = Space.xs),
                horizontalArrangement = Arrangement.spacedBy(Space.chip),
            ) {
                if (model.isOwner) {
                    TextButton(
                        onClick = {
                            model.setRole(member, if (member.role == "admin") "member" else "admin")
                        },
                        enabled = !model.busy,
                        modifier = Modifier.testTag("group_member_role_${member.userId}"),
                    ) {
                        Text(if (member.role == "admin") "شيل الإشراف" else "خلّيه مشرف")
                    }
                }
                if (member.role != "admin" || model.isOwner) {
                    TextButton(
                        onClick = { model.kick(member) },
                        enabled = !model.busy,
                        modifier = Modifier.testTag("group_member_kick_${member.userId}"),
                    ) { Text("شيله من المجموعة") }
                }
            }
        }
        HairlineRule(modifier = Modifier.padding(top = Space.xs))
    }
}

/** Reads the one picture the system picker handed over, and nothing else. */
internal fun readGroupPicture(
    context: android.content.Context,
    uri: android.net.Uri,
    onBytes: (ByteArray, String?) -> Unit,
) {
    try {
        val mime = context.contentResolver.getType(uri)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
        onBytes(bytes, mime)
    } catch (failure: Exception) {
        onBytes(ByteArray(0), null)
    }
}
