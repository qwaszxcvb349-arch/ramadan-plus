package com.ramadanplus.ui.groups

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Sizes
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.model.Group
import com.ramadanplus.ui.nav.AppDeps
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.ui.chat.ChatRealtimeHub

private enum class GroupsMode { Browsing, Creating, Joining }

/**
 * My groups: the list, creating one, and joining one by its code.
 *
 * The join code is the point of the screen, so it is drawn big, in groups of three, inside a
 * selection container, with copy and share beside it. It is not an image and it is not in a toast:
 * someone has to be able to read it across a room or send it to a friend.
 *
 * Reaching the server goes through [AppDeps] only, never a URL or a client built here. A failure is
 * drawn as its own line - including `not_configured` - because an empty list would read as "you
 * have no groups" and that would be false.
 */
@Composable
fun GroupsScreen(onOpenGroup: (groupId: String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember(context) { AppDeps.data(context).groups }
    val media = remember(context) { AppDeps.media(context) }
    val model = remember(api, scope, media) { GroupsListModel(api, scope, media) }
    var mode by remember { mutableStateOf(GroupsMode.Browsing) }

    LaunchedEffect(model) { model.refresh() }

    // The list holds every group, so it is where a rename or a roster change lands even when the
    // group's own screen was never opened.
    DisposableEffect(model) {
        val listener: (ChatEvent) -> Unit = { event ->
            if (event is ChatEvent.GroupUpdate) model.onGroupUpdate()
        }
        ChatRealtimeHub.addListener(listener)
        onDispose { ChatRealtimeHub.removeListener(listener) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .testTag("screen_groups"),
    ) {
        ScreenHeading(
            title = "المجموعات",
            subtitle = "اجمع أصحابك أو عيلتك في مجموعة واحدة، وكل واحد يشوف تقدّم التاني.",
            modifier = Modifier.padding(top = Space.screen),
        )

        GroupsNotice(model.notice, model.noticeIsError, Modifier.padding(top = Space.stack))

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.stack),
            horizontalArrangement = Arrangement.spacedBy(Space.chip),
        ) {
            Button(
                onClick = {
                    mode = if (mode == GroupsMode.Creating) GroupsMode.Browsing else GroupsMode.Creating
                    model.clearNotice()
                },
                modifier = Modifier.testTag("groups_open_create"),
            ) { Text("أنشئ مجموعة") }
            Button(
                onClick = {
                    mode = if (mode == GroupsMode.Joining) GroupsMode.Browsing else GroupsMode.Joining
                    model.clearNotice()
                },
                modifier = Modifier.testTag("groups_open_join"),
            ) { Text("انضم بكود") }
        }

        if (mode == GroupsMode.Creating) {
            CreateGroupForm(
                busy = model.busy,
                onCreate = { name, description, avatarBytes, avatarMime ->
                    model.create(name, description, avatarBytes, avatarMime)
                },
                onCancel = {
                    mode = GroupsMode.Browsing
                    model.clearNotice()
                },
            )
        }
        if (mode == GroupsMode.Joining) {
            JoinGroupForm(
                busy = model.busy,
                onJoin = { code ->
                    model.join(code) { joined ->
                        mode = GroupsMode.Browsing
                        onOpenGroup(joined.id)
                    }
                },
                onCancel = {
                    mode = GroupsMode.Browsing
                    model.clearNotice()
                },
            )
        }

        val created = model.created
        val createdCode = created?.joinCode
        if (created != null && createdCode != null) {
            JoinCodeCard(
                groupName = created.name,
                joinCode = createdCode,
                modifier = Modifier.padding(top = Space.stack),
                onOpenGroup = { onOpenGroup(created.id) },
                onDismiss = model::closeCreated,
            )
        }

        SectionHeading("مجموعاتك", modifier = Modifier.padding(top = Space.section))

        when {
            model.loading && model.groups.isEmpty() -> {
                Text(
                    text = "بنجيب مجموعاتك…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.stack).testTag("groups_loading"),
                )
            }
            model.groups.isEmpty() -> {
                Text(
                    text = "لسه مفيش مجموعات. أنشئ واحدة أو انضم بكود من فوق.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.stack).testTag("groups_empty"),
                )
            }
            else -> {
                model.groups.forEach { group ->
                    GroupRow(group = group, media = media, onClick = { onOpenGroup(group.id) })
                }
            }
        }
    }
}

@Composable
private fun GroupsNotice(text: String?, isError: Boolean, modifier: Modifier = Modifier) {
    if (text == null) return
    RamadanCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("groups_notice"),
        )
    }
}

@Composable
private fun CreateGroupForm(
    busy: Boolean,
    onCreate: (name: String, description: String, avatarBytes: ByteArray?, avatarMime: String?) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    // The picture is chosen here, before the group exists, because the prompt asks for a group made
    // with a name, a picture and a code in one step. It is uploaded once the server has given the
    // group an id, and the row that was left out of this form is the one a person with three groups
    // notices first: three identical rows with no picture on any of them.
    var avatarBytes by remember { mutableStateOf<ByteArray?>(null) }
    var avatarMime by remember { mutableStateOf<String?>(null) }
    var avatarProblem by remember { mutableStateOf<String?>(null) }

    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
        SectionHeading("مجموعة جديدة")
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("اسم المجموعة") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = Space.stack).testTag("groups_name_field"),
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("وصف (اختياري)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = Space.stack).testTag("groups_description_field"),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.stack),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            NewGroupAvatar(bytes = avatarBytes, name = name)
            com.ramadanplus.ui.media.AvatarControls(
                currentUrl = null,
                busy = busy,
                message = avatarProblem
                    ?: avatarBytes?.let { "الصورة هتتحفظ مع المجموعة." },
                messageIsError = avatarProblem != null,
                onPick = { uri ->
                    readGroupPicture(context, uri) { bytes, mime ->
                        val problem = com.ramadanplus.ui.media.AvatarRules.problem(bytes, mime)
                        avatarProblem = problem
                        if (problem == null) {
                            avatarBytes = bytes
                            avatarMime = mime
                        }
                    }
                },
                onRemove = {
                    avatarBytes = null
                    avatarMime = null
                    avatarProblem = null
                },
                tagPrefix = "group_new_avatar",
            )
        }
        Row(
            modifier = Modifier.padding(top = Space.stack),
            horizontalArrangement = Arrangement.spacedBy(Space.chip),
        ) {
            Button(
                onClick = { onCreate(name, description, avatarBytes, avatarMime) },
                enabled = !busy && name.isNotBlank(),
                modifier = Modifier.testTag("groups_create_submit"),
            ) { Text("إنشاء") }
            TextButton(onClick = onCancel, modifier = Modifier.testTag("groups_create_cancel")) {
                Text("إلغاء")
            }
        }
    }
}

@Composable
private fun JoinGroupForm(
    busy: Boolean,
    onJoin: (code: String) -> Unit,
    onCancel: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    val problem = if (code.isBlank()) null else GroupsFormat.joinCodeProblem(code)

    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.stack)) {
        SectionHeading("الانضمام بكود")
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            label = { Text("كود المجموعة") },
            singleLine = true,
            isError = problem != null,
            modifier = Modifier.fillMaxWidth().padding(top = Space.stack).testTag("groups_code_field"),
        )
        Text(
            text = problem ?: "اكتب الكود زي ما هو مكتوب عند صاحب المجموعة. الحروف الكبيرة والصغيرة واحد.",
            style = MaterialTheme.typography.bodySmall,
            color = if (problem != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(top = Space.xs).testTag("groups_code_help"),
        )
        Row(
            modifier = Modifier.padding(top = Space.stack),
            horizontalArrangement = Arrangement.spacedBy(Space.chip),
        ) {
            Button(
                onClick = { onJoin(code) },
                enabled = !busy && code.isNotBlank(),
                modifier = Modifier.testTag("groups_join_submit"),
            ) { Text("انضم") }
            TextButton(onClick = onCancel, modifier = Modifier.testTag("groups_join_cancel")) {
                Text("إلغاء")
            }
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
    var copied by remember(joinCode) { mutableStateOf(false) }

    RamadanCard(modifier = modifier.fillMaxWidth()) {
        SectionHeading("كود الانضمام")
        SelectionContainer {
            Text(
                text = GroupsFormat.isolatedJoinCode(joinCode),
                style = MaterialTheme.typography.displaySmall,
                letterSpacing = 6.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = Space.stack).testTag("group_join_code"),
            )
        }
        Text(
            text = "أي حد عنده الكود ده يقدر ينضم للمجموعة.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs),
        )
        if (GroupsFormat.hasAmbiguousCharacters(joinCode)) {
            Text(
                text = "الكود فيه حرف سهل يتقرأ غلط. استخدم زر النسخ بدل ما تقراه بصوت عالي.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = Space.xs).testTag("group_join_code_ambiguous"),
            )
        }
        Row(
            modifier = Modifier.padding(top = Space.stack),
            horizontalArrangement = Arrangement.spacedBy(Space.chip),
        ) {
            TextButton(
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText("كود المجموعة", GroupsFormat.formatJoinCode(joinCode)),
                    )
                    copied = true
                },
                modifier = Modifier.testTag("group_join_code_copy"),
            ) { Text(if (copied) "تم النسخ" else "نسخ الكود") }
            TextButton(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, GroupsFormat.shareText(groupName, joinCode))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(Intent.createChooser(send, "مشاركة كود المجموعة"))
                },
                modifier = Modifier.testTag("group_join_code_share"),
            ) { Text("مشاركة") }
            if (onOpenGroup != null) {
                TextButton(onClick = onOpenGroup, modifier = Modifier.testTag("group_join_code_open")) {
                    Text("افتح المجموعة")
                }
            }
        }
        if (onDismiss != null) {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("group_join_code_done")) {
                Text("تمام")
            }
        }
    }
}

@Composable
private fun GroupRow(
    group: Group,
    media: com.ramadanplus.data.api.MediaApi,
    onClick: () -> Unit,
) {
    RamadanCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Space.chip)
            .clickable(onClick = onClick)
            .testTag("group_row_${group.id}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.ramadanplus.ui.media.AvatarCircle(
                url = group.avatarUrl,
                media = media,
                size = Sizes.medallion,
                fallbackText = group.name,
                tag = "group_row_avatar_${group.id}",
            )
            Column(modifier = Modifier.padding(start = Space.m)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = GroupsFormat.membersLine(group.memberCount) + " · " + GroupsFormat.roleLabel(group.myRole),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.xxs),
                )
            }
        }
    }
}

/**
 * What the chosen picture looks like, before the group exists.
 *
 * The picture is decoded from the bytes that will be uploaded, not from the URI: what is shown is
 * what will be sent, so a file that cannot be decoded here would not have uploaded either.
 */
@Composable
private fun NewGroupAvatar(bytes: ByteArray?, name: String) {
    val bitmap = remember(bytes) {
        bytes?.let { data ->
            android.graphics.BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap()
        }
    }
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), CircleShape)
            .testTag("group_new_avatar_preview"),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else {
            Text(
                text = name.trim().take(1).ifBlank { "؟" },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
