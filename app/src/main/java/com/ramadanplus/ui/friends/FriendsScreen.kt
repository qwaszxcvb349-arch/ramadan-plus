package com.ramadanplus.ui.friends

import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.ui.nav.AppDeps
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.model.FriendRequest
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.model.FriendsShareType
import com.ramadanplus.data.model.ReportReason

/**
 * The friends list: who I am friends with, who is asking to be, and the way to add someone.
 *
 * Everything on it comes from the server through [FriendsApi] - the three lists are the answers to
 * `GET /friends` and the two `GET /friends/requests` directions, and every button is one of the
 * contract's endpoints. Nothing is filled in locally: an account with no friends says so and offers
 * the add action, and a failure says what failed rather than looking like an empty list.
 *
 * The add form offers the three identifiers the contract accepts - a username, a friend code, or a
 * person found by search - and sends exactly one of them per call, because the contract refuses a
 * call carrying two.
 */
@Composable
fun FriendsScreen(
    onOpenChat: (conversationId: String) -> Unit,
    onOpenProfile: (userId: String) -> Unit,
    onOpenStatuses: () -> Unit = {},
    /**
     * The way out. It is nullable because this screen is also a bottom-bar destination, where there
     * is nothing to go back to; the navigation graph passes it when the screen is opened from
     * somewhere that has one. Found in docs/NAVIGATION_MAP.md: the screen had no exit control at all.
     */
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val model: FriendsViewModel = viewModel(factory = FriendsViewModel.Factory(context))
    val state by model.state.collectAsStateWithLifecycle()
    val search by model.search.collectAsStateWithLifecycle()
    // The friends list re-reads itself on a reconnect, under its own name so opening this screen
    // forty times leaves one registration rather than forty.
    val sync = remember(context) { AppDeps.sync(context) }
    LaunchedEffect(sync, model) {
        sync.registerRefresh("friends") { model.refresh() }
    }

    var kind by remember { mutableStateOf(AddKind.USERNAME) }
    var text by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<PublicUser?>(null) }
    var blocking by remember { mutableStateOf<PublicUser?>(null) }
    var reporting by remember { mutableStateOf<PublicUser?>(null) }
    var shareType by remember { mutableStateOf<FriendsShareType?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("friends_screen"),
        contentPadding = PaddingValues(
            start = Space.screen,
            end = Space.screen,
            top = Space.stack,
            bottom = Space.section,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        if (onBack != null) {
            item {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onBack)
                        .padding(horizontal = Space.s, vertical = Space.xs)
                        .testTag("friends_back"),
                ) {
                    Text("‹ رجوع", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        item {
            ScreenHeading(
                title = "الأصدقاء",
                subtitle = "من تتابع تقدمه، ومن يتابعك. الأصدقاء وحدهم يستطيعون مراسلتك وتهديك.",
            )
        }

        // الحالات sits at the top of the friends screen because it is about the same people: a status
        // is written for friends and shown to friends. It used to be reachable from nowhere.
        item {
            RamadanCard(modifier = Modifier.fillMaxWidth().testTag("friends_statuses_card")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenStatuses)
                        .testTag("friends_open_statuses"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.padding(end = Space.sm)) {
                        Text("الحالات", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "حالتك تظهر لأصدقائك ٢٤ ساعة، وشوف حالاتهم هنا.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("‹", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (state.loading && state.view.friends.isEmpty()) {
            item { Text("جارٍ التحميل…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }

        state.messageAr?.let { message ->
            item {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.messageIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("friends_message"),
                )
            }
        }

        // --- add someone --------------------------------------------------------------------
        item {
            RamadanCard(modifier = Modifier.fillMaxWidth().testTag("friends_add_card")) {
                SectionHeading(text = "أضف صديقًا")
                Row(
                    modifier = Modifier.padding(top = Space.xs),
                    horizontalArrangement = Arrangement.spacedBy(Space.chip),
                ) {
                    AddKind.entries.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option; text = "" },
                            label = { Text(addKindLabel(option)) },
                            modifier = Modifier.testTag("friends_add_kind_${option.name}"),
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        if (kind == AddKind.USERNAME) model.search(it)
                    },
                    singleLine = true,
                    label = { Text(addKindHint(kind)) },
                    modifier = Modifier.fillMaxWidth().padding(top = Space.xs).testTag("friends_add_field"),
                )
                Button(
                    onClick = {
                        when (kind) {
                            AddKind.USERNAME -> model.addByUsername(text)
                            AddKind.FRIEND_CODE -> model.addByCode(text)
                            AddKind.USER_ID -> model.addByUserId(text)
                        }
                        text = ""
                    },
                    enabled = text.isNotBlank() && state.busy == null,
                    modifier = Modifier.padding(top = Space.xs).testTag("friends_add_submit"),
                ) {
                    Text("أرسل طلب الصداقة")
                }
                if (kind == AddKind.USERNAME && search.isNotEmpty()) {
                    Text(
                        text = "نتائج البحث",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = Space.sm),
                    )
                    search.forEach { person ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { model.addByUserId(person.id) }
                                .padding(vertical = Space.rowVertical)
                                .testTag("friends_search_${person.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(person.displayName, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                                friendHandleAr(person)?.let {
                                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text("أضف", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        HairlineRule()
                    }
                }
            }
        }

        item {
            RamadanCard(modifier = Modifier.fillMaxWidth().testTag("friends_share_card")) {
                SectionHeading(text = "مشاركة مع صديق")
                Text("اختر إنجازًا أو تقدّم ختمتك، ثم اختر محادثة موجودة.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    TextButton(onClick = { shareType = FriendsShareType.ACHIEVEMENT; model.openSharePicker() }, modifier = Modifier.testTag("friends_share_achievement")) { Text("إنجازاتي") }
                    TextButton(onClick = { shareType = FriendsShareType.KHATMA; model.openSharePicker() }, modifier = Modifier.testTag("friends_share_khatma")) { Text("تقدّم الختمة") }
                }
                state.shareDialogMessageAr?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("friends_share_message"))
                }
            }
        }

        // --- asking me ----------------------------------------------------------------------
        if (state.view.incoming.isNotEmpty()) {
            item { SectionHeading(text = "طلبات بانتظارك", modifier = Modifier.padding(top = Space.section)) }
            items(state.view.incoming, key = { it.id }) { request ->
                RequestRow(
                    request = request,
                    busy = state.busy == request.id,
                    onAccept = { model.accept(request.id) { conversationId -> conversationId?.let(onOpenChat) } },
                    onDecline = { model.decline(request.id) },
                    onOpenProfile = onOpenProfile,
                )
            }
        }

        // --- my friends ---------------------------------------------------------------------
        if (state.view.friends.isNotEmpty()) {
            item { SectionHeading(text = "أصدقاؤك", modifier = Modifier.padding(top = Space.section)) }
            items(state.view.friends, key = { it.id }) { friend ->
                FriendRow(
                    friend = friend,
                    onOpenProfile = { onOpenProfile(friend.id) },
                    onRemove = { removing = friend },
                    onBlock = { blocking = friend },
                    onReport = { reporting = friend },
                )
            }
        }

        // --- who I have blocked -------------------------------------------------------------
        if (state.view.blocked.isNotEmpty()) {
            item { SectionHeading(text = "المحظورون", modifier = Modifier.padding(top = Space.section)) }
            item {
                Text(
                    text = "الحظر بيمنع الرسائل والصداقة. تقدر ترفعه في أي وقت من هنا.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Space.xs).testTag("friends_blocked_help"),
                )
            }
            items(state.view.blocked, key = { "blocked-" + it.id }) { person ->
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("friends_blocked_" + person.id)) {
                    Text(
                        text = person.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(
                        onClick = { model.unblock(person.id, person.displayName) },
                        enabled = state.busy == null,
                        modifier = Modifier.testTag("friends_unblock_" + person.id),
                    ) { Text("إلغاء الحظر") }
                }
            }
        }

        // --- nothing at all -----------------------------------------------------------------
        if (state.view.isEmpty && !state.loading) {
            item {
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("friends_empty")) {
                    Text(
                        text = "لا يوجد أصدقاء بعد.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "ابحث باسم المستخدم أو بكود الصديق من البطاقة أعلاه، أو شارك كودك مع من تعرف.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xs),
                    )
                    TextButton(
                        onClick = { model.refresh() },
                        modifier = Modifier.testTag("friends_empty_refresh"),
                    ) {
                        Text("تحديث")
                    }
                }
            }
        }

        // --- requests I sent -----------------------------------------------------------------
        if (state.view.outgoing.isNotEmpty()) {
            item { SectionHeading(text = "طلبات أرسلتها", modifier = Modifier.padding(top = Space.section)) }
            items(state.view.outgoing, key = { it.id }) { request ->
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("friends_outgoing_${request.id}")) {
                    Text(
                        text = requestNameAr(request),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "بانتظار الموافقة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (state.shareLoading || state.shareConversations.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { model.closeSharePicker(); shareType = null },
            title = { Text("اختر محادثة") },
            text = {
                Column {
                    if (state.shareLoading) Text("جارٍ تحميل المحادثات…")
                    if (state.shareConversations.isEmpty() && !state.shareLoading) {
                        Text(state.shareDialogMessageAr ?: "لا توجد لديك محادثة فردية بعد. ابدأ محادثة أولًا ثم شارك.")
                    }
                    state.shareConversations.forEach { conversation ->
                        TextButton(
                            onClick = {
                                when (shareType) {
                                    FriendsShareType.ACHIEVEMENT -> model.shareAchievement(conversation.id)
                                    FriendsShareType.KHATMA -> model.shareKhatma(conversation.id)
                                    null -> Unit
                                }
                                model.closeSharePicker()
                                shareType = null
                            },
                            modifier = Modifier.testTag("friends_share_conversation_${conversation.id}"),
                        ) { Text(conversation.peer?.displayName ?: "المحادثة") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { model.closeSharePicker(); shareType = null }) { Text("إغلاق") } },
        )
    }

    blocking?.let { friend ->
        AlertDialog(
            onDismissRequest = { blocking = null },
            title = { Text("حظر ${friend.displayName}؟") },
            text = { Text("ستُزال الصداقة والطلبات المعلّقة، ولن تظهر لكما الحالات أو الرسائل.") },
            confirmButton = {
                TextButton(onClick = { model.block(friend.id, friend.displayName); blocking = null }, modifier = Modifier.testTag("friends_block_confirm")) {
                    Text("حظر", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { Button(onClick = { blocking = null }, modifier = Modifier.testTag("friends_block_cancel")) { Text("إلغاء") } },
        )
    }

    reporting?.let { friend ->
        var reason by remember(friend.id) { mutableStateOf(ReportReason.OTHER) }
        var note by remember(friend.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reporting = null },
            title = { Text("الإبلاغ عن ${friend.displayName}") },
            text = {
                Column {
                    ReportReason.entries.forEach { option ->
                        TextButton(
                            onClick = { reason = option },
                            modifier = Modifier.testTag("friends_report_reason_${option.wire}"),
                        ) { Text(if (reason == option) "✓ ${option.labelAr}" else option.labelAr) }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 1000) note = it },
                        label = { Text("تفاصيل اختيارية") },
                        modifier = Modifier.fillMaxWidth().testTag("friends_report_note"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { model.reportUser(friend.id, reason, note); reporting = null },
                    enabled = state.busy == null,
                    modifier = Modifier.testTag("friends_report_submit"),
                ) { Text("إرسال البلاغ", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                Button(onClick = { reporting = null }, modifier = Modifier.testTag("friends_report_cancel")) { Text("إلغاء") }
            },
        )
    }

    removing?.let { friend ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("إزالة ${friend.displayName}؟") },
            text = {
                Text(
                    "تبقى المحادثة بينكما، لكن الإرسال فيها يتوقف حتى تعودا صديقين.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            // The safe answer is the filled one and the destructive one is a text button in the
            // error colour: the dialog exists because this tap is not undoable, so the thumb that
            // lands on it by reflex should land on "إلغاء".
            confirmButton = {
                TextButton(
                    onClick = {
                        model.remove(friend.id, friend.displayName)
                        removing = null
                    },
                    modifier = Modifier.testTag("friends_remove_confirm"),
                ) { Text("أزل", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                Button(
                    onClick = { removing = null },
                    modifier = Modifier.testTag("friends_remove_cancel"),
                ) { Text("إلغاء") }
            },
        )
    }
}

@Composable
internal fun FriendRow(
    friend: PublicUser,
    onOpenProfile: () -> Unit,
    onRemove: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit,
) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("friends_row_${friend.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onOpenProfile() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.padding(end = Space.s)) {
                Text(
                    text = friend.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                friendHandleAr(friend)?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = friendDetailAr(friend),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("friends_detail_${friend.id}"),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            TextButton(onClick = onRemove, modifier = Modifier.testTag("friends_remove_${friend.id}")) {
                Text("إزالة", color = MaterialTheme.colorScheme.error)
            }
            OutlinedButton(onClick = onBlock, modifier = Modifier.testTag("friends_block_${friend.id}")) { Text("حظر") }
            TextButton(onClick = onReport, modifier = Modifier.testTag("friends_report_${friend.id}")) { Text("إبلاغ") }
        }
    }
}

@Composable
internal fun RequestRow(
    request: FriendRequest,
    busy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("friends_request_${request.id}")) {
        Text(
            text = requestNameAr(request),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.clickable { request.otherUser?.id?.let(onOpenProfile) },
        )
        request.message?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
                modifier = Modifier.padding(top = Space.xxs),
            )
        }
        Row(
            modifier = Modifier.padding(top = Space.xs),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            Button(
                onClick = onAccept,
                enabled = !busy,
                modifier = Modifier.testTag("friends_accept_${request.id}"),
            ) { Text("قبول") }
            TextButton(
                onClick = onDecline,
                enabled = !busy,
                modifier = Modifier.testTag("friends_decline_${request.id}"),
            ) { Text("رفض") }
        }
    }
}

internal fun addKindLabel(kind: AddKind): String = when (kind) {
    AddKind.USERNAME -> "اسم المستخدم"
    AddKind.FRIEND_CODE -> "كود الصديق"
    AddKind.USER_ID -> "معرّف المستخدم"
}

internal fun addKindHint(kind: AddKind): String = when (kind) {
    AddKind.USERNAME -> "مثال: ahmed_28"
    AddKind.FRIEND_CODE -> "كود من حساب صديقك، يبدأ بـ RM"
    AddKind.USER_ID -> "المعرّف من نتيجة بحث أو رابط"
}
