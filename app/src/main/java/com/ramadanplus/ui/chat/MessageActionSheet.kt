package com.ramadanplus.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Forward
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Reply
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.chat.media.MediaActionRules
import com.ramadanplus.ui.chat.media.MediaAction
import com.ramadanplus.ui.chat.media.ChatMediaSpec

/**
 * §17: what a long press on a message opens.
 *
 * Two things at once, as the doc draws them: the reaction strip above, the menu below, and the
 * pressed message still legible above both. Everything behind is dimmed. The doc also asks for a
 * blur; `Modifier.blur` only draws on Android 12 and up, so this dims the backdrop on every phone
 * and does not pretend to blur on the ones that cannot.
 *
 * The menu is the doc's 260 wide, 20 radius, 52 tall rows, the label at the reading edge and the
 * icon at the far one. Two of the doc's seven rows are not drawn, and that is a build fact rather
 * than a design choice: the server has no star and no report endpoint, and a row that cannot do
 * anything is a control that lies.
 */
@Composable
fun MessageActionSheet(
    bubble: ChatBubble,
    canPin: Boolean,
    pinned: Boolean,
    onReact: (String, String) -> Unit,
    onReply: (ChatBubble) -> Unit,
    onForward: (ChatBubble) -> Unit,
    onCopy: (ChatBubble) -> Unit,
    onPin: (ChatBubble) -> Unit,
    onUnpin: (ChatBubble) -> Unit,
    onDelete: (ChatBubble) -> Unit,
    onStar: (ChatBubble) -> Unit = {},
    onReport: (ChatBubble, String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
) {
    var reportOpen by remember { mutableStateOf(false) }
    val chat = chatColors()
    val night = androidx.compose.foundation.isSystemInDarkTheme()
    val glass = if (night) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.78f)
    val deleteColor = if (night) Color(0xFFFF6B62) else Color(0xFFD93025)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (night) 0.62f else 0.42f))
                .clickable(onClick = onDismiss)
                .testTag("chat_action_scrim"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Space.screen),
                horizontalAlignment = if (bubble.mine) Alignment.End else Alignment.Start,
            ) {
                Spacer(Modifier.weight(1f))
                // The pressed message, drawn again above the dimming so it stays readable: the real
                // bubble is under the scrim at this point, and a person needs to see what they are
                // about to act on.
                PressedBubble(bubble = bubble)
                Spacer(Modifier.height(Space.s))
                ReactionStrip(
                    glass = glass,
                    text = chat.primaryText,
                    onReact = { emoji -> onReact(bubble.key, emoji) },
                )
                Spacer(Modifier.height(Space.s))
                MenuCard(glass = glass, text = chat.primaryText) {
                    MenuRow(
                        label = "رد",
                        icon = Icons.Outlined.Reply,
                        tag = "chat_action_reply",
                        tint = chat.primaryText,
                    ) { onReply(bubble) }
                    Divider(glass)
                    // §13 M15: a view-once message offers no forward and no copy at all, and the rule
                    // lives in MediaActionRules rather than here. The sheet asks it instead of
                    // deciding for itself, which is why it is asked once, above the rows.
                    val allowed = mediaActions(bubble)
                    if (bubble.body.isNotBlank() && MediaAction.Forward in allowed) {
                        MenuRow(
                            label = "تحويل",
                            icon = Icons.Outlined.Forward,
                            tag = "chat_action_forward",
                            tint = chat.primaryText,
                        ) { onForward(bubble) }
                        Divider(glass)
                    }
                    if (bubble.body.isNotBlank() && MediaAction.Copy in allowed) {
                        MenuRow(
                            label = "نسخ",
                            icon = Icons.Outlined.ContentCopy,
                            tag = "chat_action_copy",
                            tint = chat.primaryText,
                        ) { onCopy(bubble) }
                        Divider(glass)
                    }
                    // §22: the star. Private to this account, so it is drawn from the message's
                    // own `starred` and never from anything shared.
                    if (!bubble.deleted) {
                        MenuRow(
                            label = if (bubble.starred) "إزالة النجمة" else "التمييز بنجمة",
                            icon = if (bubble.starred) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            tag = "chat_action_star",
                            tint = chat.primaryText,
                        ) { onStar(bubble) }
                        Divider(glass)
                    }
                    if (canPin && !bubble.deleted) {
                        MenuRow(
                            label = if (pinned) "إلغاء التثبيت" else "تثبيت",
                            icon = Icons.Outlined.PushPin,
                            tag = "chat_action_pin",
                            tint = chat.primaryText,
                        ) { if (pinned) onUnpin(bubble) else onPin(bubble) }
                        Divider(glass)
                    }
                    // §17 P5: reporting is for someone else's message only. Reporting your own is
                    // not a thing a person does, and the row is absent rather than disabled.
                    if (!bubble.mine && !bubble.deleted) {
                        MenuRow(
                            label = "إبلاغ",
                            icon = Icons.Outlined.Report,
                            tag = "chat_action_report",
                            tint = chat.primaryText,
                        ) { reportOpen = true }
                        Divider(glass)
                    }
                    if (bubble.mine && bubble.clientId == null && !bubble.deleted) {
                        MenuRow(
                            label = "حذف",
                            icon = Icons.Outlined.Delete,
                            tag = "chat_action_delete",
                            tint = deleteColor,
                        ) { onDelete(bubble) }
                    }
                }
                Spacer(Modifier.height(Space.s))
                Text(
                    text = "إغلاق",
                    style = TextStyle(fontSize = ChatSurface.listPreviewSize),
                    color = chat.primaryText,
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(vertical = Space.s, horizontal = Space.xs)
                        .testTag("chat_action_cancel"),
                )
                Spacer(Modifier.weight(1f))
            }
        }
        if (reportOpen) {
            // The server takes a reason code. Three of its own codes, named in Arabic, so the
            // report says something rather than filing an empty one.
            AlertDialog(
                onDismissRequest = { reportOpen = false },
                title = { Text("إبلاغ عن الرسالة") },
                text = {
                    Column {
                        for ((code, label) in REPORT_REASONS) {
                            Text(
                                text = label,
                                style = TextStyle(fontSize = 17.sp),
                                color = chat.primaryText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        reportOpen = false
                                        onReport(bubble, code)
                                    }
                                    .padding(vertical = Space.s)
                                    .testTag("chat_report_$code"),
                            )
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    Text("إلغاء", modifier = Modifier.clickable { reportOpen = false }.testTag("chat_report_cancel"))
                },
            )
        }
    }
}

/**
 * What this message may do, asked of the media package rather than decided here.
 *
 * A message that carries no media is not a media message, so every action is allowed and the sheet
 * behaves as it always has; a view-once message gets the package's own list, which has no forward,
 * no save and no copy in it.
 */
private fun mediaActions(bubble: ChatBubble): Set<MediaAction> {
    val spec = ChatMediaSpec.of(
        bubble = bubble,
        ledger = null,
        nowMillis = System.currentTimeMillis(),
        server = bubble.viewOnce,
    ) ?: return MediaAction.entries.toSet()
    return MediaActionRules.forMessage(spec).toSet()
}

/** The reason codes the report endpoint takes, in the words a person reads. */
val REPORT_REASONS = listOf(
    "spam" to "إزعاج أو دعاية",
    "abuse" to "إساءة أو تهديد",
    "other" to "سبب تاني",
)

/** §17: the pressed message, at its own size and colour, above the dimming. */
@Composable
private fun PressedBubble(bubble: ChatBubble) {
    val chat = chatColors()
    Surface(
        color = if (bubble.mine) chat.outgoing else chat.incoming,
        shape = bubbleShape(mine = bubble.mine),
    ) {
        Column(modifier = Modifier.padding(horizontal = ChatSurface.bubblePadH, vertical = ChatSurface.bubblePadV)) {
            Text(
                text = when {
                    bubble.deleted -> ChatFormat.DELETED_MESSAGE
                    bubble.body.isNotBlank() -> bubble.body
                    bubble.isVoice -> ChatFormat.VOICE_MESSAGE
                    bubble.hasPicture -> ChatFormat.IMAGE_MESSAGE
                    else -> ChatFormat.DELETED_MESSAGE
                },
                style = TextStyle(
                    fontSize = ChatSurface.bubbleTextSize,
                    lineHeight = ChatSurface.bubbleLineHeight,
                ),
                color = chat.primaryText,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** §17 P1: 46 tall, 23 radius, a 30 "+" circle at the leading edge then the seven emoji at 21. */
@Composable
private fun ReactionStrip(glass: Color, text: Color, onReact: (String) -> Unit) {
    val emoji = listOf("\uD83D\uDC4F", "\uD83D\uDE4F", "\uD83D\uDE22", "\uD83D\uDE2E", "\uD83D\uDE02", "\u2764\uFE0F", "\uD83D\uDC4D")
    Surface(
        color = glass,
        shape = RoundedCornerShape(23.dp),
        modifier = Modifier.height(46.dp).testTag("chat_reaction_row"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = Space.xs),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .background(text.copy(alpha = 0.10f), CircleShape),
            ) {
                Text("+", style = TextStyle(fontSize = 18.sp), color = text)
            }
            for (one in emoji) {
                Text(
                    text = one,
                    style = TextStyle(fontSize = 21.sp),
                    modifier = Modifier
                        .clickable { onReact(one) }
                        .testTag("chat_react_$one"),
                )
            }
        }
    }
}

/** §17 P2: 260 wide, 20 radius, rows of 52 with a hairline between them. */
@Composable
private fun MenuCard(glass: Color, text: Color, content: @Composable () -> Unit) {
    Surface(color = glass, shape = RoundedCornerShape(20.dp), modifier = Modifier.width(260.dp)) {
        Column { content() }
    }
}

/** §17 P3: the label at the reading edge, 16 in; the icon at the far edge, 21. */
@Composable
private fun MenuRow(
    label: String,
    icon: ImageVector,
    tag: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Normal),
            color = tint,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
    }
}

/** §17 P2: a 1px line between two rows, and none after the last one. */
@Composable
private fun Divider(glass: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(Space.hairline)
            .background(glass.copy(alpha = 0.5f)),
    )
}
