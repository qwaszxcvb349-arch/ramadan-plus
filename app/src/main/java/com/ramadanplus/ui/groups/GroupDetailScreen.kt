package com.ramadanplus.ui.groups

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.ui.chat.ChatRealtimeHub
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.nav.AppDeps

/**
 * One group's own page, drawn to section 27 of the iPhone skin (frames 212/213), with the add-member
 * sheet of section 36 (frames 234/235) over it.
 *
 * The chat is not created here. The group already carries its conversation id, so the button hands
 * that id to [onOpenChat] and chat owns everything after it - that is the contract's rule, and it is
 * why this screen never calls `chat.groupConversation()`.
 *
 * An owner gets no leave button and does get the delete one: the API refuses a leave to an owner
 * (`conflict` in the contract, `forbidden` in the in-memory service) and there is no ownership
 * transfer in v1, so deleting is the owner's only way out of a group they no longer want.
 *
 * The reference's own frame carries three rows this build cannot fill - media, starred messages and
 * a per-group notification screen. The first two are drawn as status rows saying they are not in
 * this version, because a row that opens nothing is the fake control the project's spec forbids;
 * the notification row is real, because the mute already lives on the group's conversation.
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
        GroupDetailModel(data.groups, scope, groupId, data.friends, media, data.chat)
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

    val colors = groupsColors()
    val group = model.group

    var moreOpen by remember { mutableStateOf(false) }
    var addMembersOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var resetOpen by remember { mutableStateOf(false) }
    var leaveOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var membersSearchOpen by remember { mutableStateOf(false) }

    // The system's photo picker, so the app is handed one picture and never a whole gallery.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            readGroupPicture(context, uri) { bytes, mime -> model.changeAvatar(bytes, mime) }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GroupsSkin.screenEdge)
                .testTag("screen_group_detail"),
        ) {
            // §27 G1: the page's bar - back, the title, and the more action at the far end.
            GroupsPageBar(
                title = "معلومات المجموعة",
                backIcon = Icons.AutoMirrored.Outlined.ArrowBack,
                backTag = "group_detail_back",
                onBack = onBack,
                action = {
                    Box {
                        GlassCircleButton(
                            diameter = GroupsSkin.glassCircle,
                            tag = "group_detail_more",
                            onClick = { moreOpen = true },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "المزيد",
                                tint = colors.primaryText,
                                modifier = Modifier.size(GroupsSkin.barGlyph),
                            )
                        }
                        GroupMoreMenu(
                            expanded = moreOpen,
                            canRename = model.canEditInfo,
                            canResetCode = model.canUseInviteLink && !group?.joinCode.isNullOrBlank(),
                            onDismiss = { moreOpen = false },
                            onRename = {
                                moreOpen = false
                                renameOpen = true
                            },
                            onResetCode = {
                                moreOpen = false
                                resetOpen = true
                            },
                        )
                    }
                },
            )

            when {
                model.removed -> GroupStateCard(
                    tag = "group_removed",
                    title = "مش بقيت عضو في المجموعة دي.",
                    body = "حد شالك منها. مش هتشوف رسايلها ولا أعضائها، وتقدر ترجع تنضم لو حد " +
                        "باعتلك الكود.",
                )

                model.left -> GroupStateCard(
                    tag = "group_left",
                    title = "غادرت المجموعة. ارجع بالقائمة اللي ورا.",
                    body = "مش هتشوف رسايلها ولا أعضائها تاني، وتقدر ترجع تنضم لو حد باعتلك الكود.",
                )

                model.deleted -> GroupStateCard(
                    tag = "group_deleted",
                    title = "اتحذفت المجموعة. ارجع بالقائمة اللي ورا.",
                    body = "مفيش أعضاء ولا رسايل بعد كده، والكود بتاعها مبقاش ينفع.",
                )

                group == null && model.loading -> Text(
                    text = "بنجيب المجموعة…",
                    style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = 24.dp).testTag("group_detail_loading"),
                )

                group == null -> Column(modifier = Modifier.padding(top = 24.dp)) {
                    GroupsNoticeLine(
                        text = model.notice,
                        isError = model.noticeIsError,
                        tag = "group_detail_notice",
                    )
                    SkinButton(
                        text = "جرّب تاني",
                        onClick = { model.load() },
                        tag = "group_detail_retry",
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }

                else -> GroupInfoPage(
                    group = group,
                    model = model,
                    media = media,
                    membersSearchOpen = membersSearchOpen,
                    onToggleMembersSearch = { membersSearchOpen = !membersSearchOpen },
                    onAddMembers = { addMembersOpen = true },
                    onPickPicture = {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onOpenChat = onOpenChat,
                    onLeave = { leaveOpen = true },
                    onDelete = { deleteOpen = true },
                )
            }
        }

        if (addMembersOpen) {
            AddMembersSheet(
                model = model,
                media = media,
                onClose = { addMembersOpen = false },
            )
        }
    }

    if (renameOpen) {
        RenameGroupDialog(
            current = group?.name.orEmpty(),
            busy = model.renameBusy,
            onRename = { wanted ->
                model.rename(wanted)
                renameOpen = false
            },
            onDismiss = { renameOpen = false },
        )
    }
    if (resetOpen) {
        GroupConfirmDialog(
            title = "تغيير كود الانضمام؟",
            body = "لو غيّرت الكود، اللي معاه القديم مش هيعرف ينضم تاني. مفيش رجوع للكود القديم.",
            confirmLabel = "أيوه، غيّره",
            tag = "group_reset_code_confirm",
            danger = false,
            onConfirm = {
                model.resetJoinCode()
                resetOpen = false
            },
            onDismiss = { resetOpen = false },
        )
    }
    if (leaveOpen) {
        GroupConfirmDialog(
            title = "مغادرة المجموعة؟",
            body = "مش هتشوف رسايلها ولا أعضائها تاني، وتقدر ترجع تنضم لو حد باعتلك الكود.",
            confirmLabel = "مغادرة",
            tag = "group_leave_confirm",
            danger = true,
            onConfirm = {
                model.leave()
                leaveOpen = false
            },
            onDismiss = { leaveOpen = false },
        )
    }
    if (deleteOpen) {
        GroupConfirmDialog(
            title = "حذف المجموعة؟",
            body = "الحذف بيشيل المجموعة وأعضائها ومحادثتها. مفيش رجوع. " +
                "الإصدار ده مش فيه نقل ملكية، فالحذف هو الطريق الوحيد لو مش عايزها.",
            confirmLabel = "احذف",
            tag = "group_delete_confirm",
            danger = true,
            onConfirm = {
                model.deleteGroup()
                deleteOpen = false
            },
            onDismiss = { deleteOpen = false },
        )
    }
}

// --- §27 G2 to G6: the page ------------------------------------------------------------------

@Composable
private fun GroupInfoPage(
    group: Group,
    model: GroupDetailModel,
    media: MediaApi,
    membersSearchOpen: Boolean,
    onToggleMembersSearch: () -> Unit,
    onAddMembers: () -> Unit,
    onPickPicture: () -> Unit,
    onOpenChat: (conversationId: String) -> Unit,
    onLeave: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = groupsColors()
    val context = LocalContext.current

    // §27 G2: the group's own block - an 84 picture, the name at 21, and the line under it.
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(GroupsSkin.groupAvatar)
                .then(
                    if (model.canEditInfo) {
                        Modifier.clickable(role = Role.Button, onClick = onPickPicture)
                    } else {
                        Modifier
                    },
                )
                .testTag("group_avatar"),
        ) {
            AvatarCircle(
                url = group.avatarUrl,
                media = media,
                size = GroupsSkin.groupAvatar,
                fallbackText = group.name,
                tag = "group_avatar_picture",
            )
        }
        Text(
            text = group.name,
            style = TextStyle(fontSize = GroupsSkin.groupNameSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp).testTag("group_detail_name"),
        )
        Text(
            text = GroupsFormat.groupKindLine(group.memberCount),
            style = TextStyle(
                fontSize = GroupsSkin.smallLabelSize,
                fontWeight = GroupsSkin.groupMetaWeight,
            ),
            color = colors.subtitle,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp).testTag("group_detail_members_line"),
        )
        if (model.canEditInfo) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                SkinTextAction(
                    text = "غيّر الصورة",
                    enabled = !model.avatarBusy,
                    tag = "group_avatar_change",
                    onClick = onPickPicture,
                )
                if (!group.avatarUrl.isNullOrBlank()) {
                    SkinTextAction(
                        text = "امسح الصورة",
                        enabled = !model.avatarBusy,
                        tag = "group_avatar_remove",
                        onClick = { model.removeAvatar() },
                    )
                }
            }
        }
    }

    // §27 G3: the action row. Search narrows the member list; add member opens the sheet of §36.
    // The two call circles are drawn because the reference row has four and a missing pair is the
    // half-built look, and they are not tappable because this app has no group calling yet - the
    // same ruling the conversation header's call capsule is drawn under.
    Row(
        horizontalArrangement = Arrangement.spacedBy(GroupsSkin.actionGap),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(GroupsSkin.actionGap)) {
                GroupActionCircle(
                    icon = Icons.Outlined.Phone,
                    label = "مكالمة صوتية",
                    tag = "group_action_call",
                    onClick = null,
                )
                GroupActionCircle(
                    icon = Icons.Outlined.Videocam,
                    label = "فيديو",
                    tag = "group_action_video",
                    onClick = null,
                )
                GroupActionCircle(
                    icon = Icons.Outlined.PersonAdd,
                    label = "إضافة عضو",
                    tag = "group_action_add_member",
                    onClick = if (model.canAddMembers) onAddMembers else null,
                )
                GroupActionCircle(
                    icon = Icons.Outlined.Search,
                    label = "بحث",
                    tag = "group_action_search",
                    onClick = onToggleMembersSearch,
                )
            }
        }
    }

    val conversationId = group.conversationId
    if (!conversationId.isNullOrBlank()) {
        SkinButton(
            text = "المحادثة",
            onClick = { onOpenChat(conversationId) },
            tag = "group_open_chat",
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
    }

    GroupsNoticeLine(
        text = model.notice,
        isError = model.noticeIsError,
        tag = "group_detail_notice",
        modifier = Modifier.padding(top = 12.dp),
    )

    // §27 G4: media and starred messages.
    GroupsCard(modifier = Modifier.padding(top = 12.dp)) {
        InfoRow(
            icon = Icons.Outlined.PhotoLibrary,
            title = "الوسائط والروابط والمستندات",
            tag = "group_info_media",
            trailing = { UnavailableTag() },
        )
        GroupsDivider()
        InfoRow(
            icon = Icons.Outlined.StarBorder,
            title = "الرسائل المميزة بنجمة",
            tag = "group_info_starred",
            trailing = { UnavailableTag() },
        )
    }

    // §27 G5: this group's notifications, and the way to invite somebody by its code.
    GroupsCard(modifier = Modifier.padding(top = 8.dp)) {
        InfoRow(
            icon = Icons.Outlined.NotificationsNone,
            title = "الإشعارات",
            tag = "group_info_notifications",
            trailing = {
                if (model.notificationsLoaded) {
                    Switch(
                        checked = model.muted,
                        onCheckedChange = { on -> model.changeMuted(on) },
                        enabled = !model.notificationsBusy,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAction,
                            checkedTrackColor = colors.action,
                        ),
                        modifier = Modifier.testTag("group_switch_notifications"),
                    )
                } else {
                    UnavailableTag()
                }
            },
        )
        GroupsDivider()
        // §27 G5's "invite by link". This app invites by its join code, so the row sends the code
        // rather than pretending to make a link, and it is offered to whoever can read the code.
        val code = group.joinCode
        InfoRow(
            icon = Icons.Outlined.Link,
            title = "دعوة بكود الانضمام",
            tag = "group_info_invite",
            trailing = {
                Text(
                    text = GroupsFormat.formatJoinCode(code.orEmpty()),
                    style = TextStyle(fontSize = GroupsSkin.rowMetaSize),
                    color = colors.secondaryText,
                    maxLines = 1,
                )
            },
            onClick = if (code.isNullOrBlank()) {
                null
            } else {
                { shareJoinCode(context, group.name, code) }
            },
        )
    }

    val joinCode = group.joinCode
    if (!joinCode.isNullOrBlank()) {
        JoinCodeCard(
            groupName = group.name,
            joinCode = joinCode,
            modifier = Modifier.padding(top = 12.dp),
        )
    }

    val description = group.description
    if (!description.isNullOrBlank()) {
        Text(
            text = description,
            style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
            color = colors.secondaryText,
            modifier = Modifier.padding(top = 12.dp).testTag("group_detail_description"),
        )
    }
    if (model.canEditInfo) {
        var editingDescription by remember { mutableStateOf(false) }
        var descriptionDraft by remember { mutableStateOf(description.orEmpty()) }
        if (editingDescription) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                OutlinedGroupField(
                    value = descriptionDraft,
                    onValueChange = { descriptionDraft = it },
                    placeholder = "وصف المجموعة",
                    tag = "group_description_field",
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    SkinTextAction(
                        text = "حفظ",
                        enabled = !model.descriptionBusy,
                        tag = "group_description_save",
                        onClick = {
                            model.saveDescription(descriptionDraft)
                            editingDescription = false
                        },
                    )
                    SkinTextAction(
                        text = "إلغاء",
                        enabled = true,
                        tag = "group_description_cancel",
                        onClick = {
                            descriptionDraft = description.orEmpty()
                            editingDescription = false
                        },
                    )
                }
            }
        } else {
            SkinTextAction(
                text = if (description.isNullOrBlank()) "أضف وصف للمجموعة" else "عدّل الوصف",
                enabled = true,
                tag = "group_description_edit",
                onClick = {
                    descriptionDraft = description.orEmpty()
                    editingDescription = true
                },
            )
        }
    }

    MembersSection(
        model = model,
        media = media,
        searchOpen = membersSearchOpen,
    )

    GroupJoinRequestsSection(model)

    GroupPermissionsSection(model)

    GroupBoardSection(model)

    GroupChallengesSection(model)

    GroupKhatmaSection(model)

    GroupRemindersSection(model)

    // The way out. An owner has no leave, so the owner's card explains why the delete is the only
    // route and offers it; everybody else gets the leave action.
    if (group.myRole == "owner") {
        GroupsCard(modifier = Modifier.padding(top = 20.dp, bottom = 24.dp)) {
            Text(
                text = "أنت مالك المجموعة، فمينفعش تغادرها. الإصدار ده مش فيه نقل ملكية، " +
                    "فالحذف هو الطريق الوحيد لو مش عايزها.",
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.secondaryText,
                modifier = Modifier.testTag("group_owner_note"),
            )
            SkinButton(
                text = "حذف المجموعة",
                onClick = onDelete,
                tag = "group_delete_open",
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                filled = false,
            )
        }
    } else {
        SkinButton(
            text = "مغادرة المجموعة",
            onClick = onLeave,
            tag = "group_leave",
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 24.dp),
            filled = false,
            enabled = !model.busy,
        )
    }
}

/** §27 G3: one glass circle of the action row, with its label spoken for a screen reader. */
@Composable
private fun GroupActionCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tag: String,
    onClick: (() -> Unit)?,
) {
    val colors = groupsColors()
    GlassCircleButton(diameter = GroupsSkin.actionCircle, tag = tag, onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (onClick == null) colors.tertiaryText else colors.primaryText,
            modifier = Modifier.size(GroupsSkin.actionGlyph),
        )
    }
}

// --- §27 G6: the members ---------------------------------------------------------------------

@Composable
private fun MembersSection(
    model: GroupDetailModel,
    media: MediaApi,
    searchOpen: Boolean,
) {
    val colors = groupsColors()
    var memberMenuFor by remember { mutableStateOf<String?>(null) }

    GroupsSectionHeader(
        text = GroupsFormat.membersLine(model.members.size),
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp).testTag("group_members_heading"),
    )

    // Only over a roster that arrived: a search field above "بنجيب الأعضاء…" invites somebody to
    // type into a list that is not there yet.
    if (searchOpen && model.members.isNotEmpty()) {
        GroupsSearchField(
            value = model.memberQuery,
            onValueChange = { model.memberQuery = it },
            placeholder = "ابحث في الأعضاء",
            tag = "group_members_search",
        )
    }

    when {
        model.members.isEmpty() -> Text(
            text = "بنجيب الأعضاء…",
            style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
            color = colors.secondaryText,
            modifier = Modifier.padding(vertical = 8.dp).testTag("group_members_loading"),
        )

        model.visibleMembers.isEmpty() -> Text(
            text = "مفيش عضو بالاسم ده.",
            style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
            color = colors.secondaryText,
            modifier = Modifier.padding(vertical = 8.dp).testTag("group_members_no_match"),
        )

        else -> GroupsCard {
            model.visibleMembers.forEachIndexed { index, member ->
                if (index > 0) GroupsDivider()
                MemberRow(
                    member = member,
                    model = model,
                    media = media,
                    menuOpen = memberMenuFor == member.userId,
                    onOpenMenu = { memberMenuFor = member.userId },
                    onDismissMenu = { memberMenuFor = null },
                )
            }
        }
    }
}

/** §27 G6: one member - a picture, a name, and the admin tag when there is one. */
@Composable
private fun MemberRow(
    member: GroupMember,
    model: GroupDetailModel,
    media: MediaApi,
    menuOpen: Boolean,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
) {
    val colors = groupsColors()
    // The owner changes roles; the owner and the admins remove people. The owner is never removable
    // and an admin never removes another admin, which is what the server enforces, so the menu is
    // not drawn where the call could only fail.
    val canPromote = model.isOwner && member.role != "owner"
    val canRemove = member.role != "owner" && (model.isOwner || (model.canManage && member.role != "admin"))
    val hasMenu = canPromote || canRemove

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = GroupsSkin.memberRowPad)
            .testTag("group_member_${member.userId}"),
    ) {
        AvatarCircle(
            url = member.avatarUrl,
            media = media,
            size = GroupsSkin.memberAvatar,
            fallbackText = member.displayName,
            tag = "group_member_avatar_${member.userId}",
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = GroupsSkin.rowGap)) {
            Text(
                text = member.displayName,
                style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = com.ramadanplus.core.design.ArabicText.digits(member.points) + " نقطة",
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.tertiaryText,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        // §27 G6: the admin tag. A plain member gets no tag, for the same reason the list row writes
        // no role for one: the word would be on every row and say nothing.
        if (member.role != "member") {
            RoleTag(text = GroupsFormat.roleLabel(member.role))
        }
        if (hasMenu) {
            Box {
                GlassCircleButton(
                    diameter = 32.dp,
                    tag = "group_member_menu_${member.userId}",
                    onClick = onOpenMenu,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "إجراءات ${member.displayName}",
                        tint = colors.secondaryText,
                        modifier = Modifier.size(16.dp),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = onDismissMenu) {
                    if (canPromote) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (member.role == "admin") "شيل الإشراف" else "خلّيه مشرف",
                                    style = TextStyle(fontSize = 15.sp),
                                )
                            },
                            onClick = {
                                onDismissMenu()
                                model.setRole(member, if (member.role == "admin") "member" else "admin")
                            },
                            modifier = Modifier.testTag("group_member_role_${member.userId}"),
                        )
                    }
                    if (canRemove) {
                        DropdownMenuItem(
                            text = { Text(text = "شيله من المجموعة", style = TextStyle(fontSize = 15.sp)) },
                            onClick = {
                                onDismissMenu()
                                model.kick(member)
                            },
                            modifier = Modifier.testTag("group_member_kick_${member.userId}"),
                        )
                    }
                }
            }
        }
    }
}

/** The small pill beside an admin's or the owner's name. */
@Composable
private fun RoleTag(text: String) {
    val colors = groupsColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(20.dp)
            .widthIn(min = 34.dp)
            .background(colors.surfaceHigh, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = GroupsSkin.microSize, fontWeight = FontWeight.Medium),
            color = colors.secondaryText,
            maxLines = 1,
        )
    }
}

// --- the more menu, the dialogs, and the small pieces ----------------------------------------

@Composable
private fun GroupMoreMenu(
    expanded: Boolean,
    canRename: Boolean,
    canResetCode: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onResetCode: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (canRename) {
            DropdownMenuItem(
                text = { Text(text = "تعديل اسم المجموعة", style = TextStyle(fontSize = 15.sp)) },
                onClick = onRename,
                modifier = Modifier.testTag("group_menu_rename"),
            )
        }
        if (canResetCode) {
            DropdownMenuItem(
                text = { Text(text = "غيّر كود الانضمام", style = TextStyle(fontSize = 15.sp)) },
                onClick = onResetCode,
                modifier = Modifier.testTag("group_menu_reset_code"),
            )
        }
        if (!canRename && !canResetCode) {
            // A menu with nothing in it would be a control that opens nothing. This line says so
            // instead of leaving the person tapping a ⋮ that does not answer.
            DropdownMenuItem(
                text = {
                    Text(
                        text = "مفيش إجراءات إضافية عندك",
                        style = TextStyle(fontSize = 15.sp),
                    )
                },
                onClick = onDismiss,
                modifier = Modifier.testTag("group_menu_empty"),
            )
        }
    }
}

/** A page-level message for a group that is no longer readable, drawn as a card. */
@Composable
private fun GroupStateCard(tag: String, title: String, body: String) {
    val colors = groupsColors()
    GroupsCard(modifier = Modifier.padding(top = 24.dp)) {
        Text(
            text = title,
            style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            modifier = Modifier.testTag(tag),
        )
        Text(
            text = body,
            style = TextStyle(fontSize = GroupsSkin.microSize),
            color = colors.secondaryText,
            modifier = Modifier.padding(top = 4.dp),
        )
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

/** The skin's text field for the two places a group's words are edited. */
@Composable
internal fun OutlinedGroupField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    tag: String,
    modifier: Modifier = Modifier,
    numeric: Boolean = false,
) {
    val colors = groupsColors()
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = if (numeric) {
            androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
            )
        } else {
            androidx.compose.foundation.text.KeyboardOptions.Default
        },
        textStyle = TextStyle(fontSize = GroupsSkin.rowLabelSize, color = colors.primaryText),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.action),
        modifier = modifier.fillMaxWidth().testTag(tag),
        decorationBox = { field ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface, RoundedCornerShape(GroupsSkin.cardRadius))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
                        color = colors.tertiaryText,
                        maxLines = 1,
                    )
                }
                field()
            }
        },
    )
}
