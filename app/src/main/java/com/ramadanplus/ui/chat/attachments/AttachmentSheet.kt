package com.ramadanplus.ui.chat.attachments

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ramadanplus.ui.chat.media.MediaLanguage
import com.ramadanplus.ui.groups.GroupsSkin
import com.ramadanplus.ui.groups.groupsColors

/**
 * §32 A1 to A3: the sheet the composer's "+" opens (frames 222/223).
 *
 * A1 - a sheet from below with rounded top corners, a grab handle above it, and a dark scrim on the
 * conversation behind it. A2 - a 4 by 3 grid. A3 - every cell a 56 square of glass with its glyph
 * inside and its label under it at 11.
 *
 * **What it can actually do.** Two of the twelve cells have something behind them in this build:
 * Gallery (the picture picker the composer already opens) and Stickers (§13 M14's sheet, which
 * already sends). The other ten are drawn dimmed and are not tappable, and the line under the grid
 * says so in place - see [AttachmentCell] for the missing piece behind each one. That is the same
 * ruling the group screens use for a row that opens nothing: it is a state, not a control.
 *
 * **Direction.** §34 makes the flip a mode: the grid is laid out with weights and an `Alignment` that
 * follow the layout direction, so the same code draws the Arabic sheet and its English mirror.
 *
 * It draws itself in a dialog window rather than in the thread's own layout, so the scrim covers the
 * conversation wherever the thread calls it from - the same way the message action sheet does.
 */
@Composable
fun AttachmentSheet(
    onPickGallery: () -> Unit,
    onOpenStickers: () -> Unit,
    onDismiss: () -> Unit,
    language: MediaLanguage = MediaLanguage.Arabic,
    modifier: Modifier = Modifier,
) {
    val colors = groupsColors()
    val scrim = remember { MutableInteractionSource() }
    val sheet = remember { MutableInteractionSource() }
    val title = AttachmentsCopy.title(language)
    val open: (AttachmentCell) -> Unit = { cell ->
        when (cell) {
            AttachmentCell.Gallery -> onPickGallery()
            AttachmentCell.Stickers -> onOpenStickers()
            else -> Unit
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.scrim)
                .clickable(interactionSource = scrim, indication = null, onClick = onDismiss)
                .testTag("chat_attachments_scrim"),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        colors.canvas,
                        RoundedCornerShape(
                            topStart = AttachmentSheetSpec.sheetRadius,
                            topEnd = AttachmentSheetSpec.sheetRadius,
                        ),
                    )
                    // A tap inside the sheet must not reach the scrim behind it, or the sheet closes
                    // every time somebody misses a cell.
                    .clickable(interactionSource = sheet, indication = null) { }
                    .padding(
                        start = GroupsSkin.screenEdge,
                        end = GroupsSkin.screenEdge,
                        top = GroupsSkin.screenEdge,
                        bottom = 24.dp,
                    )
                    .semantics { contentDescription = title }
                    .testTag("chat_attachments_sheet"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // A1: the grab handle, centred over the grid.
                Box(
                    modifier = Modifier
                        .size(
                            width = AttachmentSheetSpec.handleWidth,
                            height = AttachmentSheetSpec.handleHeight,
                        )
                        .background(colors.tertiaryText.copy(alpha = 0.5f), CircleShape)
                        .testTag("chat_attachments_handle"),
                )
                Spacer(Modifier.height(AttachmentSheetSpec.handleGap))
                for (row in AttachmentCell.entries.chunked(AttachmentSheetSpec.columns)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        for (cell in row) {
                            AttachmentCellView(
                                cell = cell,
                                language = language,
                                onClick = { open(cell) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(AttachmentSheetSpec.rowGap))
                }
                Text(
                    text = AttachmentsCopy.availableNote(language),
                    style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                    color = colors.secondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().testTag("chat_attachments_note"),
                )
            }
        }
    }
}

/**
 * A3: one cell - a 56 square with its glyph, and its label under it.
 *
 * An unavailable cell keeps the square and the label so the grid reads as the reference's grid, but
 * it takes the third text colour, loses the border's contrast and takes no tap: there is nothing
 * behind it to open, and a tappable square that does nothing is the fake control the spec forbids.
 */
@Composable
private fun AttachmentCellView(
    cell: AttachmentCell,
    language: MediaLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = groupsColors()
    val enabled = cell.available
    val shape = RoundedCornerShape(AttachmentSheetSpec.cellRadius)
    val ink: Color = if (enabled) colors.primaryText else colors.tertiaryText
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(AttachmentSheetSpec.cell)
                .clip(shape)
                // A3 calls the square glass. On the sheet's own canvas the bar's white glass would
                // be invisible in the light theme, so the square takes the skin's surface colour -
                // the same value the doc gives a group of rows - and the hairline keeps its edge.
                .background(if (enabled) colors.surface else colors.surface.copy(alpha = 0.55f))
                .border(
                    width = GroupsSkin.hairline,
                    color = if (enabled) colors.separator else colors.separator.copy(alpha = 0.55f),
                    shape = shape,
                )
                .then(
                    if (enabled) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .testTag(cell.tag),
        ) {
            AttachmentGlyph(cell = cell, tint = ink, language = language)
        }
        Spacer(Modifier.height(AttachmentSheetSpec.labelGap))
        Text(
            text = AttachmentsCopy.label(cell, language),
            style = TextStyle(fontSize = AttachmentSheetSpec.labelSize, fontWeight = FontWeight.Normal),
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().testTag(cell.tag + "_label"),
        )
    }
}
