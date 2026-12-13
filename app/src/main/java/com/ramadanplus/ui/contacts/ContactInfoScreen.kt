package com.ramadanplus.ui.contacts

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.data.model.ReportReason
import com.ramadanplus.ui.chat.ChatAvatar
import com.ramadanplus.ui.chat.media.MediaLanguage
import com.ramadanplus.ui.groups.GlassCircleButton
import com.ramadanplus.ui.groups.GroupsCard
import com.ramadanplus.ui.groups.GroupsDivider
import com.ramadanplus.ui.groups.GroupsNoticeLine
import com.ramadanplus.ui.groups.GroupsSkin
import com.ramadanplus.ui.groups.InfoRow
import com.ramadanplus.ui.groups.SkinButton
import com.ramadanplus.ui.groups.groupsColors
import com.ramadanplus.ui.nav.AppDeps

/**
 * §32 P1 to P6: one person's page (frames 224/225).
 *
 * P1 - back, the title, and the more action. P2 - a 70 picture, the name, and the line under it.
 * P3 - message, call and video. P4 - media and starred messages. P5 - temporary messages and
 * notifications. P6 - a red card with block and report.
 *
 * **What is real, and what is drawn as a state.** Three rows write to the service: the mute switch
 * (a conversation setting), block and report (both `FriendsApi` operations). Four do not, and each
 * says so in place rather than pretending: there is no shared-media list, no starred-message list,
 * no per-chat disappearing timer, and the calls tab already says the service carries no calls. The
 * call and video shortcuts are drawn because the reference's row has three and a missing pair reads
 * as half-built, and they are not tappable, which is the same ruling `GroupDetailScreen` makes for
 * its own call circles.
 *
 * **P2's number.** The service never returns a phone number to any endpoint, so the line under the
 * name shows the account's handle when it has one and says there is no number when it does not.
 * Nothing here invents a number for a person.
 *
 * The signature is the screen's whole contract: a conversation id, the two ways out, and the
 * language. Navigation is the shell's business, so this file asks for no route.
 */
@Composable
fun ContactInfoScreen(
    conversationId: String,
    onBack: () -> Unit = {},
    onOpenChat: (String) -> Unit = {},
    language: MediaLanguage = MediaLanguage.Arabic,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data = remember(context) { AppDeps.data(context) }
    val model = remember(conversationId, scope) {
        ContactInfoModel(data.chat, data.friends, conversationId, scope)
    }
    LaunchedEffect(model) { model.load() }

    val colors = groupsColors()
    val clipboard = LocalClipboardManager.current
    var moreOpen by remember { mutableStateOf(false) }
    var blockOpen by remember { mutableStateOf(false) }
    var reportOpen by remember { mutableStateOf(false) }
    var removeOpen by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

    val name = ContactsFormat.displayName(model.peer).ifBlank { ContactsCopy.unknownName(language) }
    val handle = ContactsFormat.handle(model.peer?.username)
    val isFriend = model.peer?.isFriend == true
    val blockedNow = model.blocked == true

    Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GroupsSkin.screenEdge)
                .testTag("screen_contact_info"),
        ) {
            // P1: the page's bar.
            ContactsPageBar(
                title = ContactsCopy.title(language),
                backTag = "contact_info_back",
                backLabel = ContactsCopy.back(language),
                onBack = onBack,
                action = {
                    Box {
                        GlassCircleButton(
                            diameter = GroupsSkin.glassCircle,
                            tag = "contact_info_more",
                            onClick = { moreOpen = true },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = ContactsCopy.more(language),
                                tint = colors.primaryText,
                                modifier = Modifier.size(GroupsSkin.barGlyph),
                            )
                        }
                        DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                            if (handle != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = ContactsCopy.copyUsername(language),
                                            style = TextStyle(fontSize = 15.sp),
                                        )
                                    },
                                    onClick = {
                                        clipboard.setText(AnnotatedString(handle))
                                        moreOpen = false
                                        copied = true
                                    },
                                    modifier = Modifier.testTag("contact_menu_copy"),
                                )
                            }
                            if (isFriend) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = ContactsCopy.removeFriend(language),
                                            style = TextStyle(fontSize = 15.sp),
                                        )
                                    },
                                    onClick = {
                                        moreOpen = false
                                        removeOpen = true
                                    },
                                    modifier = Modifier.testTag("contact_menu_remove"),
                                )
                            }
                            if (handle == null && !isFriend) {
                                // A menu with nothing in it would be a control that opens nothing.
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = ContactsCopy.noActions(language),
                                            style = TextStyle(fontSize = 15.sp),
                                        )
                                    },
                                    onClick = { moreOpen = false },
                                    modifier = Modifier.testTag("contact_menu_empty"),
                                )
                            }
                        }
                    }
                },
            )

            when {
                model.conversation == null && model.loading -> Text(
                    text = ContactsCopy.loading(language),
                    style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = 24.dp).testTag("contact_info_loading"),
                )

                model.conversation == null -> Column(modifier = Modifier.padding(top = 24.dp)) {
                    GroupsNoticeLine(
                        text = model.loadFailed?.let { ContactsCopy.errorText(it, language) },
                        isError = true,
                        tag = "contact_info_load_error",
                    )
                    SkinButton(
                        text = ContactsCopy.retry(language),
                        onClick = { model.load() },
                        tag = "contact_info_retry",
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }

                // A page about one person cannot describe a group; the group's own page does that.
                !model.isDirect -> GroupsCard(modifier = Modifier.padding(top = 16.dp)) {
                    Text(
                        text = ContactsCopy.groupConversation(language),
                        style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                        color = colors.secondaryText,
                        modifier = Modifier.testTag("contact_info_group_note"),
                    )
                }

                else -> {
                    // P2: the picture, the name, and the line under it.
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) {
                        ChatAvatar(
                            title = name,
                            conversationId = conversationId,
                            avatarUrl = model.peer?.avatarUrl,
                            size = ContactInfoSpec.avatar,
                        )
                        Text(
                            text = name,
                            style = TextStyle(
                                fontSize = GroupsSkin.groupNameSize,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.primaryText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp).testTag("contact_info_name"),
                        )
                        Text(
                            text = ContactsFormat.numberLine(
                                // No endpoint returns a phone number, so there is never one to draw;
                                // the line falls back to the handle and then to the empty state.
                                phone = null,
                                username = model.peer?.username,
                                language = language,
                            ),
                            style = TextStyle(
                                fontSize = GroupsSkin.smallLabelSize,
                                fontWeight = GroupsSkin.groupMetaWeight,
                            ),
                            color = colors.subtitle,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 2.dp).testTag("contact_info_number"),
                        )
                    }

                    // P3: message, call and video. Only the first one can be pressed.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(GroupsSkin.actionGap),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    ) {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(GroupsSkin.actionGap),
                            ) {
                                ShortcutCircle(
                                    icon = Icons.Outlined.Message,
                                    label = ContactsCopy.message(language),
                                    tag = "contact_action_message",
                                    onClick = { onOpenChat(conversationId) },
                                )
                                ShortcutCircle(
                                    icon = Icons.Outlined.Phone,
                                    label = ContactsCopy.call(language),
                                    tag = "contact_action_call",
                                    onClick = null,
                                )
                                ShortcutCircle(
                                    icon = Icons.Outlined.Videocam,
                                    label = ContactsCopy.video(language),
                                    tag = "contact_action_video",
                                    onClick = null,
                                )
                            }
                        }
                    }
                    GroupsNoticeLine(
                        text = ContactsCopy.callsUnavailable(language),
                        isError = false,
                        tag = "contact_info_calls_note",
                        modifier = Modifier.padding(top = 6.dp),
                    )

                    if (copied) {
                        GroupsNoticeLine(
                            text = ContactsCopy.copied(language),
                            isError = false,
                            tag = "contact_info_copied",
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    // P4: media and starred messages. The service lists neither.
                    GroupsCard(modifier = Modifier.padding(top = 12.dp)) {
                        InfoRow(
                            icon = Icons.Outlined.Visibility,
                            title = ContactsCopy.mediaRow(language),
                            tag = "contact_info_media",
                            trailing = { UnavailableLine(language) },
                        )
                        GroupsDivider()
                        InfoRow(
                            icon = Icons.Outlined.StarBorder,
                            title = ContactsCopy.starredRow(language),
                            tag = "contact_info_starred",
                            trailing = { UnavailableLine(language) },
                        )
                    }

                    // P5: the timer (not in this build) and this conversation's notifications,
                    // which are the one notification setting the server stores.
                    GroupsCard(modifier = Modifier.padding(top = 8.dp)) {
                        InfoRow(
                            icon = Icons.Outlined.Timer,
                            title = ContactsCopy.temporaryRow(language),
                            tag = "contact_info_temporary",
                            trailing = {
                                Text(
                                    text = ContactsCopy.temporaryOff(language),
                                    style = TextStyle(fontSize = GroupsSkin.rowMetaSize),
                                    color = colors.secondaryText,
                                    maxLines = 1,
                                )
                            },
                        )
                        GroupsDivider()
                        InfoRow(
                            icon = Icons.Outlined.Notifications,
                            title = ContactsCopy.notificationsRow(language),
                            tag = "contact_info_notifications",
                            trailing = {
                                Switch(
                                    checked = model.muted,
                                    onCheckedChange = { on -> model.setMuted(on) },
                                    enabled = !model.busy,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.onAction,
                                        checkedTrackColor = colors.action,
                                    ),
                                    modifier = Modifier.testTag("contact_info_mute_switch"),
                                )
                            },
                        )
                    }
                    GroupsNoticeLine(
                        text = ContactsCopy.temporaryUnavailable(language),
                        isError = false,
                        tag = "contact_info_temporary_note",
                        modifier = Modifier.padding(top = 6.dp),
                    )

                    // P6: the danger card. Both rows are red and both are real.
                    GroupsCard(modifier = Modifier.padding(top = 8.dp)) {
                        DangerRow(
                            icon = Icons.Outlined.Block,
                            title = if (blockedNow) {
                                ContactsCopy.unblock(name, language)
                            } else {
                                ContactsCopy.block(name, language)
                            },
                            tag = "contact_info_block",
                            onClick = { blockOpen = true },
                        )
                        GroupsDivider()
                        DangerRow(
                            icon = Icons.Outlined.Flag,
                            title = ContactsCopy.report(language),
                            tag = "contact_info_report",
                            onClick = { reportOpen = true },
                        )
                    }

                    GroupsNoticeLine(
                        text = model.notice?.let { ContactsCopy.notice(it, language) },
                        isError = model.notice is ContactNotice.Failed,
                        tag = "contact_info_notice",
                        modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
                    )
                }
            }
        }
    }

    if (blockOpen) {
        AlertDialog(
            onDismissRequest = { blockOpen = false },
            title = {
                Text(
                    if (blockedNow) {
                        ContactsCopy.unblockTitle(name, language)
                    } else {
                        ContactsCopy.blockTitle(name, language)
                    },
                )
            },
            text = {
                Text(
                    if (blockedNow) {
                        ContactsCopy.unblockBody(language)
                    } else {
                        ContactsCopy.blockBody(language)
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        blockOpen = false
                        model.setBlocked(!blockedNow)
                    },
                    modifier = Modifier.testTag("contact_block_confirm"),
                ) {
                    Text(
                        if (blockedNow) {
                            ContactsCopy.confirmUnblock(language)
                        } else {
                            ContactsCopy.confirmBlock(language)
                        },
                        color = colors.danger,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { blockOpen = false },
                    modifier = Modifier.testTag("contact_block_cancel"),
                ) {
                    Text(ContactsCopy.cancel(language))
                }
            },
        )
    }

    if (reportOpen) {
        AlertDialog(
            onDismissRequest = { reportOpen = false },
            title = { Text(ContactsCopy.reportTitle(name, language)) },
            text = {
                Column {
                    Text(
                        text = ContactsCopy.reportBody(language),
                        style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                        color = colors.secondaryText,
                    )
                    for (reason in ReportReason.entries) {
                        Text(
                            text = ContactsCopy.reportReason(reason, language),
                            style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
                            color = colors.primaryText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    reportOpen = false
                                    model.report(reason)
                                }
                                .padding(vertical = 10.dp)
                                .testTag("contact_report_${reason.wire}"),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { reportOpen = false },
                    modifier = Modifier.testTag("contact_report_cancel"),
                ) {
                    Text(ContactsCopy.cancel(language))
                }
            },
        )
    }

    if (removeOpen) {
        AlertDialog(
            onDismissRequest = { removeOpen = false },
            title = { Text(ContactsCopy.removeTitle(name, language)) },
            text = { Text(ContactsCopy.removeBody(language)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        removeOpen = false
                        model.removeFriend()
                    },
                    modifier = Modifier.testTag("contact_remove_confirm"),
                ) {
                    Text(ContactsCopy.confirmRemove(language), color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { removeOpen = false },
                    modifier = Modifier.testTag("contact_remove_cancel"),
                ) {
                    Text(ContactsCopy.cancel(language))
                }
            },
        )
    }
}

/**
 * §32's numbers that the shared skin does not carry.
 *
 * P2 is the only one: the doc gives the picture's size as 70.
 */
object ContactInfoSpec {
    val avatar = 70.dp
}

/**
 * P1's bar: a glass circle carrying the way out, the title, and the page's own action at the far
 * end.
 *
 * It is written here rather than reusing `GroupsPageBar` for one reason: that bar hardcodes the
 * back control's spoken description as Arabic, and this page has to speak the interface language.
 * Everything it draws comes from the same skin values.
 */
@Composable
private fun ContactsPageBar(
    title: String,
    backTag: String,
    backLabel: String,
    onBack: () -> Unit,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = groupsColors()
    Row(
        modifier = Modifier.fillMaxWidth().height(GroupsSkin.barHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircleButton(diameter = GroupsSkin.glassCircle, tag = backTag, onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = backLabel,
                tint = colors.primaryText,
                modifier = Modifier.size(GroupsSkin.barGlyph),
            )
        }
        Text(
            text = title,
            style = TextStyle(fontSize = GroupsSkin.barTitleSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).padding(horizontal = GroupsSkin.barInset),
        )
        if (action != null) {
            action()
        } else {
            // The empty slot keeps the title centred whether or not the page has an action.
            Box(Modifier.size(GroupsSkin.glassCircle))
        }
    }
}

/** P3: one glass circle of the shortcut row, dimmed when there is nothing behind it. */
@Composable
private fun ShortcutCircle(
    icon: ImageVector,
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

/**
 * P6: a row whose label and icon are both the danger colour.
 *
 * `InfoRow` draws its icon in the skin's icon ink and its label in the primary text colour, which is
 * correct for a setting and wrong for a destructive action, so this row is drawn here instead of
 * bending that one.
 */
@Composable
private fun DangerRow(
    icon: ImageVector,
    title: String,
    tag: String,
    onClick: (() -> Unit)?,
) {
    val colors = groupsColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = 10.dp)
            .testTag(tag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.danger,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = title,
            style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
            color = colors.danger,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
    }
}

/** What a row carries when the thing behind it is not in this build, in the interface language. */
@Composable
private fun UnavailableLine(language: MediaLanguage) {
    Text(
        text = ContactsCopy.notInBuild(language),
        style = TextStyle(fontSize = GroupsSkin.microSize),
        color = groupsColors().tertiaryText,
        maxLines = 1,
    )
}
