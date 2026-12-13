package com.ramadanplus.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space

/**
 * The three blocks both chat screens need: waiting, nothing there, and something went wrong.
 *
 * They are one card each, on the design system's own card and heading, because a chat that draws
 * its own empty state in its own colours is the first place a screen stops looking like the app.
 */

/** A spinner on the ground, with the tag the device script taps and reads. */
@Composable
fun ChatLoadingBlock(tag: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = Space.xl).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * A card that says what is true: nothing here yet, or why the call failed.
 *
 * [actionLabel] is the retry, and it is drawn only when there is something a retry could do. A
 * button that repeats a call the server has already refused would be decoration.
 */
@Composable
fun ChatMessageBlock(
    title: String,
    body: String?,
    tag: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTag: String? = null,
) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag(tag)) {
        SectionHeading(text = title)
        if (body != null) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs),
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.padding(top = Space.xs).then(
                    if (actionTag != null) Modifier.testTag(actionTag) else Modifier,
                ),
            ) {
                Text(actionLabel)
            }
        }
    }
}

/** The count of unread messages the server reported, in Arabic-Indic digits. */
@Composable
fun UnreadBadge(label: String, conversationId: String) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(percent = 50),
        modifier = Modifier.testTag("chat_unread_$conversationId"),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = Space.xs, vertical = Space.xxs),
        )
    }
}

/**
 * A bubble's shape: a rounded rectangle with the corner nearest its sender squared off.
 *
 * A chat is the one place the app's card is the wrong shape, so the bubble is its own silhouette.
 * The colours still come from the theme, which is what keeps it in the app.
 */
fun bubbleShape(mine: Boolean): RoundedCornerShape = if (mine) {
    RoundedCornerShape(
        topStart = ChatSurface.bubbleRadius,
        topEnd = ChatSurface.bubbleRadius,
        bottomStart = ChatSurface.bubbleRadius,
        bottomEnd = ChatSurface.bubbleTailRadius,
    )
} else {
    RoundedCornerShape(
        topStart = ChatSurface.bubbleRadius,
        topEnd = ChatSurface.bubbleRadius,
        bottomStart = ChatSurface.bubbleTailRadius,
        bottomEnd = ChatSurface.bubbleRadius,
    )
}

/** One row of a bubble's footer: the time, and whatever the state of the message is. */
@Composable
fun BubbleFooter(bubble: ChatBubble, onRetry: (String) -> Unit) {
    Row(
        modifier = Modifier.padding(top = Space.xxs),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = bubble.timeLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        bubble.expiryLabel?.let { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("chat_expiry_${bubble.key}"),
            )
        }
        when (bubble.state) {
            // A sent message says nothing until the other side's phone has actually read it: the
            // only evidence this app has is their `message.read` event, and inventing a second
            // tick for "delivered" would claim something nobody told us.
            ChatBubbleState.Sent -> if (bubble.mine && bubble.receipt == BubbleReceipt.Read) {
                Text(
                    text = ChatFormat.READ,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("chat_read_${bubble.key}"),
                )
            }
            ChatBubbleState.Sending -> Text(
                text = ChatFormat.SENDING,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChatBubbleState.Failed -> {
                Text(
                    text = ChatFormat.NOT_SENT,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(
                    onClick = { bubble.clientId?.let(onRetry) },
                    modifier = Modifier.testTag("chat_retry_${bubble.key}"),
                ) {
                    Text(text = ChatFormat.RETRY, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
