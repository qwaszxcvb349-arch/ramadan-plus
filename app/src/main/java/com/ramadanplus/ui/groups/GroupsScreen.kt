package com.ramadanplus.ui.groups

import com.ramadanplus.core.design.Space
import androidx.compose.material3.MaterialTheme
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.ui.chat.ChatRealtimeHub
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.nav.AppDeps

/**
 * My groups, drawn to sections 20, 27 (the new-group frames), 35 and 36 of the iPhone skin.
 *
 * Three steps live on this one route because the navigation contract gives groups one destination:
 * the list (frame 170), picking the people a new group starts with (228/229), and naming it
 * (214/215). Nothing here opens a route of its own; the group's own page is the only way out, and
 * it is [onOpenGroup].
 *
 * Reaching the server goes through [AppDeps] only, never a URL or a client built here. A failure is
 * drawn as its own line - including `not_configured` - because an empty list would read as "you have
 * no groups" and that would be false.
 */
@Composable
fun GroupsScreen(
    onOpenGroup: (groupId: String) -> Unit,
    /**
     * The way out, passed by the navigation graph. The screen had no exit control at all - it could
     * not draw one, because it took no callback for it - which docs/NAVIGATION_MAP.md listed as a
     * dead end. Null keeps it usable as a surface with nothing above it.
     */
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data = remember(context) { AppDeps.data(context) }
    val api = remember(data) { data.groups }
    val media = remember(context) { AppDeps.media(context) }
    val model = remember(api, scope, media, data) { GroupsListModel(api, scope, media, data.friends) }

    var step by remember { mutableStateOf(GroupsStep.List) }
    var chosen by remember { mutableStateOf<List<PublicUser>>(emptyList()) }

    LaunchedEffect(model) { model.refresh() }

    // And again on a reconnect, under a name: the groups list is another screen a person leaves open
    // while the connection comes and goes, and forty visits must leave one registration.
    val sync = remember(context) { AppDeps.sync(context) }
    LaunchedEffect(sync, model) { sync.registerRefresh("groups") { model.refresh() } }

    // The list holds every group, so it is where a rename or a roster change lands even when the
    // group's own screen was never opened.
    DisposableEffect(model) {
        val listener: (ChatEvent) -> Unit = { event ->
            if (event is ChatEvent.GroupUpdate) model.onGroupUpdate()
        }
        ChatRealtimeHub.addListener(listener)
        onDispose { ChatRealtimeHub.removeListener(listener) }
    }

    Box(Modifier.fillMaxSize().background(groupsColors().canvas)) {
        when (step) {
            GroupsStep.List -> GroupsListBody(
                model = model,
                media = media,
                onOpenGroup = onOpenGroup,
                onBack = onBack,
                onCreate = {
                    model.clearNotice()
                    model.loadFriends()
                    step = GroupsStep.PickMembers
                },
                onJoin = {
                    model.clearNotice()
                    step = GroupsStep.Join
                },
            )

            GroupsStep.PickMembers -> MemberPickerStep(
                model = model,
                media = media,
                chosen = chosen,
                onToggle = { person ->
                    chosen = if (chosen.any { it.id == person.id }) {
                        chosen.filterNot { it.id == person.id }
                    } else {
                        chosen + person
                    }
                },
                onClose = {
                    chosen = emptyList()
                    model.clearNotice()
                    step = GroupsStep.List
                },
                onNext = { step = GroupsStep.Name },
            )

            GroupsStep.Name -> NewGroupStep(
                model = model,
                chosen = chosen,
                onRemove = { person -> chosen = chosen.filterNot { it.id == person.id } },
                onClose = { step = GroupsStep.PickMembers },
                onCreate = { name, description, avatarBytes, avatarMime ->
                    // The chosen people are handed to the model before the selection is cleared:
                    // the create call reads them into its own coroutine, and a list emptied first
                    // would create a group nobody was invited to.
                    model.create(name, description, avatarBytes, avatarMime, chosen.map { it.id })
                    chosen = emptyList()
                    step = GroupsStep.List
                },
            )

            GroupsStep.Join -> JoinStep(
                model = model,
                onClose = {
                    model.clearNotice()
                    step = GroupsStep.List
                },
                onJoined = { joined ->
                    step = GroupsStep.List
                    onOpenGroup(joined.id)
                },
            )
        }
    }
}

private enum class GroupsStep { List, PickMembers, Name, Join }

// --- frame 170: the list ---------------------------------------------------------------------

@Composable
private fun GroupsListBody(
    model: GroupsListModel,
    media: MediaApi,
    onOpenGroup: (groupId: String) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val colors = groupsColors()
    val created = model.created
    val createdCode = created?.joinCode

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = GroupsSkin.screenEdge)
            .testTag("screen_groups"),
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = Space.s, vertical = Space.xs)
                    .testTag("groups_back"),
            ) {
                Text("‹ رجوع", style = MaterialTheme.typography.labelLarge)
            }
        }
        // §4/§6: a list screen opens on its name at 34/700. The reference shrinks it as the list
        // scrolls; this build keeps one size, because the shrink is motion and the numbers here are
        // the ones the doc measured.
        Text(
            text = "المجموعات",
            style = TextStyle(fontSize = GroupsSkin.largeTitleSize, fontWeight = FontWeight.Bold),
            color = colors.primaryText,
            modifier = Modifier.padding(top = 20.dp),
        )

        // §20 G7: the two ways in, both 46 tall with a 23 radius - the accent one filled, the code
        // one glass.
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(GroupsSkin.cardGap),
        ) {
            SkinButton(
                text = "مجموعة جديدة",
                onClick = onCreate,
                tag = "groups_open_create",
                modifier = Modifier.weight(1f),
            )
            SkinButton(
                text = "الانضمام بكود",
                onClick = onJoin,
                tag = "groups_open_join",
                modifier = Modifier.weight(1f),
                filled = false,
            )
        }

        GroupsNoticeLine(
            text = model.notice,
            isError = model.noticeIsError,
            tag = "groups_notice",
            modifier = Modifier.padding(top = 12.dp),
        )

        // A group that was just made carries a code somebody has to read out loud, so the code is
        // shown here rather than only on the group's own page.
        if (created != null && createdCode != null) {
            JoinCodeCard(
                groupName = created.name,
                joinCode = createdCode,
                modifier = Modifier.padding(top = 12.dp),
                onOpenGroup = { onOpenGroup(created.id) },
                onDismiss = model::closeCreated,
            )
        }

        GroupsSectionHeader(text = "مجموعاتك", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))

        when {
            model.loading && model.groups.isEmpty() -> Text(
                text = "بنجيب مجموعاتك…",
                style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                color = colors.secondaryText,
                modifier = Modifier.padding(vertical = 8.dp).testTag("groups_loading"),
            )

            model.groups.isEmpty() -> Text(
                text = "لسه مفيش مجموعات. أنشئ واحدة أو انضم بكود من فوق.",
                style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                color = colors.secondaryText,
                modifier = Modifier.padding(vertical = 8.dp).testTag("groups_empty"),
            )

            else -> Column(verticalArrangement = Arrangement.spacedBy(GroupsSkin.cardGap)) {
                model.groups.forEach { group ->
                    GroupRowCard(
                        group = group,
                        media = media,
                        onClick = { onOpenGroup(group.id) },
                    )
                }
            }
        }

        // §20 G9: one line under the list, saying what a code is for.
        Text(
            text = "أي حد عنده كود المجموعة يقدر ينضم بيها.",
            style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
            color = colors.tertiaryText,
            modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
        )
    }
}

/** §20 G8: one group - a 46 picture, the name, "count · role" and the time at the far end. */
@Composable
private fun GroupRowCard(group: Group, media: MediaApi, onClick: () -> Unit) {
    val colors = groupsColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, RoundedCornerShape(GroupsSkin.cardRadius))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = GroupsSkin.cardPadH, vertical = GroupsSkin.cardPadV)
            .testTag("group_row_${group.id}"),
    ) {
        AvatarCircle(
            url = group.avatarUrl,
            media = media,
            size = GroupsSkin.rowAvatar,
            fallbackText = group.name,
            tag = "group_row_avatar_${group.id}",
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = GroupsSkin.rowGap)) {
            Text(
                text = group.name,
                style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = GroupsFormat.groupRowMeta(group.memberCount, group.myRole),
                style = TextStyle(fontSize = GroupsSkin.rowMetaSize, fontWeight = FontWeight.Medium),
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        val time = GroupsFormat.rowTime(group.lastMessageAt)
        if (time.isNotEmpty()) {
            Text(
                text = time,
                style = TextStyle(fontSize = GroupsSkin.rowTimeSize),
                color = colors.tertiaryText,
                maxLines = 1,
            )
        }
    }
}

// --- frames 228/229: choosing the people a new group starts with -----------------------------

@Composable
private fun MemberPickerStep(
    model: GroupsListModel,
    media: MediaApi,
    chosen: List<PublicUser>,
    onToggle: (PublicUser) -> Unit,
    onClose: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = groupsColors()
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = GroupsSkin.screenEdge)) {
        // §35 S1: close, the title, and "التالي" - which lights up only once somebody is chosen.
        GroupsPageBar(
            title = "مجموعة جديدة",
            backIcon = Icons.Outlined.Close,
            backTag = "groups_pick_close",
            onBack = onClose,
            action = {
                SkinTextAction(
                    text = "التالي",
                    enabled = chosen.isNotEmpty(),
                    tag = "groups_pick_next",
                    onClick = onNext,
                )
            },
        )

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            GroupsSearchField(
                value = model.friendsQuery,
                onValueChange = { model.friendsQuery = it },
                placeholder = "ابحث عن اسم",
                tag = "groups_pick_search",
            )

            if (chosen.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 12.dp)
                        .testTag("groups_pick_chips"),
                ) {
                    chosen.forEach { person ->
                        MemberChip(
                            name = person.displayName,
                            tag = "groups_pick_chip_${person.id}",
                            onRemove = { onToggle(person) },
                        )
                    }
                }
            }

            // §35 S3: "٣ مختارين من ٨". Only over a list that arrived: a counter above
            // "بنجيب أصدقاءك…" would read "مفيش حد مختار من ٠" and mean nothing.
            if (model.friends.isNotEmpty()) {
                Text(
                    text = GroupsFormat.selectionCounter(chosen.size, model.friends.size),
                    style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = 12.dp).testTag("groups_pick_counter"),
                )
            }

            // A refused read of the friends says so here rather than leaving an empty list that
            // reads as "you have no friends".
            GroupsNoticeLine(
                text = model.notice,
                isError = model.noticeIsError,
                tag = "groups_pick_notice",
                modifier = Modifier.padding(top = 12.dp),
            )

            when {
                model.friendsLoading && model.friends.isEmpty() -> Text(
                    text = "بنجيب أصدقاءك…",
                    style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = 12.dp).testTag("groups_pick_loading"),
                )

                model.friendsLoaded && model.friends.isEmpty() -> Text(
                    text = "مفيش أصدقاء يظهروا هنا. ضيف أصحابك من صفحة الأصدقاء، أو أنشئ المجموعة " +
                        "وابعتلهم كود الانضمام.",
                    style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = 12.dp).testTag("groups_pick_empty"),
                )

                model.visibleFriends.isEmpty() -> Text(
                    text = "مفيش حد بالاسم ده.",
                    style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = 12.dp).testTag("groups_pick_no_match"),
                )

                else -> Column(modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)) {
                    model.visibleFriends.forEach { person ->
                        PickPersonRow(
                            person = person,
                            media = media,
                            selected = chosen.any { it.id == person.id },
                            onToggle = { onToggle(person) },
                        )
                    }
                }
            }
        }
    }
}

/** §35 S4: a person, and the selection circle at the far end of the row. */
@Composable
private fun PickPersonRow(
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
            .testTag("groups_pick_row_${person.id}"),
    ) {
        AvatarCircle(
            url = person.avatarUrl,
            media = media,
            size = GroupsSkin.memberAvatar,
            fallbackText = person.displayName,
            tag = "groups_pick_avatar_${person.id}",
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
            tag = "groups_pick_check_${person.id}",
            onClick = onToggle,
        )
    }
}

// --- frames 214/215: naming the group --------------------------------------------------------

@Composable
private fun NewGroupStep(
    model: GroupsListModel,
    chosen: List<PublicUser>,
    onRemove: (PublicUser) -> Unit,
    onClose: () -> Unit,
    onCreate: (name: String, description: String, avatarBytes: ByteArray?, avatarMime: String?) -> Unit,
) {
    val context = LocalContext.current
    val colors = groupsColors()
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var avatarBytes by remember { mutableStateOf<ByteArray?>(null) }
    var avatarMime by remember { mutableStateOf<String?>(null) }
    var avatarProblem by remember { mutableStateOf<String?>(null) }

    // The system's own photo picker: the app is handed the one picture that was chosen and nothing
    // else, so it never asks to read a whole gallery.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            readGroupPicture(context, uri) { bytes, mime ->
                val problem = com.ramadanplus.ui.media.AvatarRules.problem(bytes, mime)
                avatarProblem = problem
                if (problem == null) {
                    avatarBytes = bytes
                    avatarMime = mime
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = GroupsSkin.screenEdge)) {
        // §27 N1: close, "مجموعة جديدة", and "إنشاء" - off while the name is empty (N5).
        GroupsPageBar(
            title = "مجموعة جديدة",
            backIcon = Icons.Outlined.Close,
            backTag = "groups_name_close",
            onBack = onClose,
            action = {
                SkinTextAction(
                    text = "إنشاء",
                    enabled = name.isNotBlank() && !model.busy,
                    tag = "groups_create_submit",
                    onClick = { onCreate(name, description, avatarBytes, avatarMime) },
                )
            },
        )

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            // §27 N2: the people already chosen, each with the X that takes them back out.
            if (chosen.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("groups_name_chips"),
                ) {
                    chosen.forEach { person ->
                        MemberChip(
                            name = person.displayName,
                            tag = "groups_name_chip_${person.id}",
                            onRemove = { onRemove(person) },
                        )
                    }
                }
            }

            // §27 N3: the group's picture beside the name field, and the field underlined in the
            // accent. The circle is the control: tapping it opens the picker.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(colors.surface)
                        .clickable(role = Role.Button) {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        }
                        .testTag("group_new_avatar_pick"),
                ) {
                    NewGroupAvatar(bytes = avatarBytes, name = name)
                }
                UnderlinedField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "اسم المجموعة",
                    tag = "groups_name_field",
                    modifier = Modifier.weight(1f),
                )
            }

            GroupsNoticeLine(
                text = avatarProblem,
                isError = true,
                tag = "group_new_avatar_problem",
                modifier = Modifier.padding(top = 4.dp),
            )
            if (avatarBytes != null) {
                Text(
                    text = "الصورة هتتحفظ مع المجموعة.",
                    style = TextStyle(fontSize = GroupsSkin.microSize),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = 4.dp).testTag("group_new_avatar_message"),
                )
            }

            UnderlinedField(
                value = description,
                onValueChange = { description = it },
                placeholder = "وصف (اختياري)",
                tag = "groups_description_field",
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
            )

            // §27 N4: the two settings a group carries. They are set on the group's own page after
            // it exists - the create call takes a name, a description and a picture and nothing
            // else - so the rows show the state they will start in rather than a control that
            // could only fail here.
            GroupsCard(modifier = Modifier.padding(top = 20.dp)) {
                InfoRow(
                    icon = Icons.Outlined.Timer,
                    title = "الرسائل المؤقتة",
                    tag = "group_new_disappearing",
                    trailing = {
                        Text(
                            text = "مقفولة دلوقتي",
                            style = TextStyle(fontSize = GroupsSkin.rowMetaSize),
                            color = colors.secondaryText,
                        )
                    },
                )
                GroupsDivider()
                InfoRow(
                    icon = Icons.Outlined.Lock,
                    title = "أذونات المجموعة",
                    tag = "group_new_permissions",
                    trailing = {
                        Text(
                            text = "زي ما هي",
                            style = TextStyle(fontSize = GroupsSkin.rowMetaSize),
                            color = colors.secondaryText,
                        )
                    },
                )
            }
            Text(
                text = "الرسائل المؤقتة وأذونات المجموعة بتتظبط من معلومات المجموعة بعد ما تتعمل.",
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.tertiaryText,
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp).testTag("group_new_settings_note"),
            )
        }
    }
}

/** A field with the accent under it, which is what §27 N3 draws instead of a box. */
@Composable
private fun UnderlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val colors = groupsColors()
    Column(modifier = modifier) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = GroupsSkin.rowLabelSize, color = colors.primaryText),
            cursorBrush = SolidColor(colors.action),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag(tag),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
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
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.action))
    }
}

// --- joining by a code -----------------------------------------------------------------------

@Composable
private fun JoinStep(
    model: GroupsListModel,
    onClose: () -> Unit,
    onJoined: (Group) -> Unit,
) {
    val colors = groupsColors()
    var code by remember { mutableStateOf("") }
    val problem = if (code.isBlank()) null else GroupsFormat.joinCodeProblem(code)

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = GroupsSkin.screenEdge)) {
        GroupsPageBar(
            title = "الانضمام بكود",
            backIcon = Icons.Outlined.Close,
            backTag = "groups_join_cancel",
            onBack = onClose,
        )
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(
                text = "اكتب الكود زي ما هو مكتوب عند صاحب المجموعة.",
                style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                color = colors.secondaryText,
                modifier = Modifier.padding(top = 8.dp),
            )
            UnderlinedField(
                value = code,
                onValueChange = { code = it },
                placeholder = "كود المجموعة",
                tag = "groups_code_field",
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
            Text(
                text = problem ?: "الحروف الكبيرة والصغيرة واحد.",
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = if (problem != null) colors.danger else colors.secondaryText,
                modifier = Modifier.padding(top = 8.dp).testTag("groups_code_help"),
            )
            SkinButton(
                text = "انضم",
                onClick = { model.join(code, onJoined) },
                tag = "groups_join_submit",
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                enabled = !model.busy && code.isNotBlank(),
            )
            GroupsNoticeLine(
                text = model.notice,
                isError = model.noticeIsError,
                tag = "groups_notice",
                modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
            )
        }
    }
}

/**
 * The code, big enough to read off the screen, selectable, copyable and shareable.
 *
 * Groups of three with wide letter spacing so the eye can hold it, wrapped in left-to-right
 * isolates so the Arabic around it cannot reorder it. If a code ever carries a character that is
 * easy to misread (`I`, `l`, `O`, `0`, `1` - the service does not use them) the card says to copy
 * it instead of reading it aloud, rather than quietly rewriting the code.
 */
@Composable
internal fun JoinCodeCard(
    groupName: String,
    joinCode: String,
    modifier: Modifier = Modifier,
    onOpenGroup: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val colors = groupsColors()
    var copied by remember(joinCode) { mutableStateOf(false) }

    GroupsCard(modifier = modifier) {
        GroupsSectionHeader("كود الانضمام")
        SelectionContainer {
            Text(
                text = GroupsFormat.isolatedJoinCode(joinCode),
                style = TextStyle(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 6.sp,
                ),
                color = colors.primaryText,
                modifier = Modifier.padding(top = 8.dp).testTag("group_join_code"),
            )
        }
        Text(
            text = "أي حد عنده الكود ده يقدر ينضم للمجموعة.",
            style = TextStyle(fontSize = GroupsSkin.microSize),
            color = colors.secondaryText,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (GroupsFormat.hasAmbiguousCharacters(joinCode)) {
            Text(
                text = "الكود فيه حرف سهل يتقرأ غلط. استخدم زر النسخ بدل ما تقراه بصوت عالي.",
                style = TextStyle(fontSize = GroupsSkin.microSize),
                color = colors.danger,
                modifier = Modifier.padding(top = 4.dp).testTag("group_join_code_ambiguous"),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            SkinTextAction(
                text = if (copied) "تم النسخ" else "نسخ الكود",
                enabled = true,
                tag = "group_join_code_copy",
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText("كود المجموعة", GroupsFormat.formatJoinCode(joinCode)),
                    )
                    copied = true
                },
            )
            SkinTextAction(
                text = "مشاركة",
                enabled = true,
                tag = "group_join_code_share",
                onClick = { shareJoinCode(context, groupName, joinCode) },
            )
            if (onOpenGroup != null) {
                SkinTextAction(
                    text = "افتح المجموعة",
                    enabled = true,
                    tag = "group_join_code_open",
                    onClick = onOpenGroup,
                )
            }
        }
        if (onDismiss != null) {
            SkinTextAction(
                text = "تمام",
                enabled = true,
                tag = "group_join_code_done",
                onClick = onDismiss,
            )
        }
    }
}

/**
 * Hands the group's code to whichever app the person picks.
 *
 * One function for the two places the code can be sent from - the card that shows it and the invite
 * row on the group's page - so the words that go out are the same words either way.
 */
internal fun shareJoinCode(
    context: android.content.Context,
    groupName: String,
    joinCode: String,
) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, GroupsFormat.shareText(groupName, joinCode))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(Intent.createChooser(send, "مشاركة كود المجموعة"))
}

/**
 * What the chosen picture looks like, before the group exists.
 *
 * The picture is decoded from the bytes that will be uploaded, not from the URI: what is shown is
 * what will be sent, so a file that cannot be decoded here would not have uploaded either.
 */
@Composable
private fun NewGroupAvatar(bytes: ByteArray?, name: String) {
    val colors = groupsColors()
    val bitmap = remember(bytes) {
        bytes?.let { data ->
            android.graphics.BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap()
        }
    }
    val initial = name.trim().take(1)
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(CircleShape).testTag("group_new_avatar_preview"),
        )
    } else if (initial.isNotEmpty()) {
        Text(
            text = initial,
            style = TextStyle(fontSize = GroupsSkin.groupNameSize, fontWeight = FontWeight.SemiBold),
            color = colors.secondaryText,
            modifier = Modifier.testTag("group_new_avatar_preview"),
        )
    } else {
        Icon(
            imageVector = Icons.Outlined.PhotoCamera,
            contentDescription = "اختار صورة للمجموعة",
            tint = colors.iconInk,
            modifier = Modifier.size(22.dp).testTag("group_new_avatar_preview"),
        )
    }
}
