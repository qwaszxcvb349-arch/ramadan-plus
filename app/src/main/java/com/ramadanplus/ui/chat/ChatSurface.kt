package com.ramadanplus.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.Space

/**
 * The numbers the chat surface is drawn with, in one place.
 *
 * The chat is the one part of this app that is not its own card: a conversation has its own
 * geometry - a bubble radius, a squared corner, a composer - and those numbers used to be scattered
 * as literals in three files. They live here so a screen cannot choose its own, and so the values a
 * designer states can be replaced in one edit rather than hunted through the UI.
 *
 * Every value below that is still the app's own is marked [TODAY]; the ones a reference states are
 * marked with their source once they arrive. Nothing here is a guess dressed as a specification:
 * a value that has no source says so.
 */
object ChatSurface {

    /** [TODAY] the radius every bubble corner carries, from the shape the app shipped with. */
    val bubbleRadius: Dp = 18.dp

    /**
     * [TODAY] the squared corner's radius: the corner nearest the sender is drawn nearly square so a
     * run of messages reads as one column. This is the "tail" the reference draws as a triangle; the
     * app has never drawn a triangle and does not claim to.
     */
    val bubbleTailRadius: Dp = 6.dp

    /** [TODAY] the gap between the field and the controls beside it. */
    val composerGap: Dp = Space.xs
}

/**
 * The line under a conversation where a message is written.
 *
 * It is the whole composer: the field, the picture button, the recorder and the send button. It was
 * inline in [ChatThreadScreen] and is pulled out here so the layout a reference describes can be
 * built in one place, against [ChatSurface], without touching the thread that uses it.
 */
@Composable
fun ChatComposerRow(
    state: ChatThreadUiState,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onPickImage: () -> Unit,
    onRecordToggle: () -> Unit,
    recording: Boolean,
) {
    Row(verticalAlignment = Alignment.Bottom) {
        OutlinedTextField(
            value = state.draft,
            onValueChange = onDraftChange,
            placeholder = { Text(ChatFormat.DRAFT_HINT) },
            maxLines = 4,
            enabled = state.canPost,
            modifier = Modifier.weight(1f).testTag("chat_draft"),
        )
        Button(
            onClick = onPickImage,
            enabled = state.canPost,
            modifier = Modifier.padding(start = ChatSurface.composerGap).testTag("chat_attach_image"),
        ) {
            Text("صورة")
        }
        Button(
            onClick = onRecordToggle,
            enabled = state.canPost,
            modifier = Modifier.padding(start = ChatSurface.composerGap).testTag("chat_record"),
        ) {
            Text(if (recording) ChatFormat.RECORD_STOP else ChatFormat.RECORD_START)
        }
        Button(
            onClick = onSend,
            enabled = state.canSend,
            modifier = Modifier.padding(start = ChatSurface.composerGap).testTag("chat_send"),
        ) {
            Text(ChatFormat.SEND)
        }
    }
}
