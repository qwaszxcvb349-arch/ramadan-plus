package com.ramadanplus.ui.statuses

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.RamadanPalette
import com.ramadanplus.core.design.Space

/**
 * كتابة حالة, drawn to §٢٣ U6–U8: a full screen on one of the app's own colours, the text in the
 * middle at 27sp/38dp in white, three glass circles at the top (close, font, sticker), five colour
 * dots and a contacts button at the bottom with the send button at the other end.
 *
 * Three honest limits, each stated on the screen rather than hidden:
 *  - the server stores a text status as text only, so the colour picked here is the colour of this
 *    screen and nothing else. The line under the dots says so instead of pretending it travels.
 *  - the font and the sticker controls are in the frame the reference draws, and neither is a
 *    feature yet, so they are drawn dimmed and do nothing. A control that lies is worse than one
 *    that is visibly not ready.
 *  - U9 says only the text status is drawn, so there is no camera and no picture path here; the
 *    picture status keeps its old dialog until §١٣ (media) lands a frame for it.
 */
@Composable
fun StatusComposerScreen(
    busy: Boolean,
    onClose: () -> Unit,
    onPostText: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** The account's `status_visibility`, or null before the server has answered. */
    visibility: String? = null,
    onChooseVisibility: (String) -> Unit = {},
) {
    var text by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(0) }
    val backgrounds = statusBackgrounds()
    val ground = backgrounds[picked]

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_status_composer"),
    ) {
        // §3.2's ground: the gradient and its motif, under the whole composer.
        StatusBackdrop(background = ground, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier.fillMaxSize().padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircle(text = "✕", tag = "status_composer_close", onClick = onClose)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
                    GlassCircle(text = "Aa", tag = "status_composer_font", enabled = false, onClick = {})
                    GlassCircle(text = "▣", tag = "status_composer_sticker", enabled = false, onClick = {})
                }
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { if (it.length <= STATUS_MAX_TEXT) text = it },
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = StatusesSkin.composerText,
                        lineHeight = StatusesSkin.composerLine,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth().testTag("status_composer_text"),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.Center) {
                            if (text.isEmpty()) {
                                Text(
                                    text = "اكتب حالتك…",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = StatusesSkin.composerText,
                                    lineHeight = StatusesSkin.composerLine,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            inner()
                        }
                    },
                )
            }

            Text(
                text = "اللون ده على شاشتك بس؛ السيرفر بيحفظ نص الحالة لوحده.",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = StatusesSkin.myHint,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    // §3.2's swatches: each dot is the background it picks, gradient and all, so the
                    // choice is made by looking at the thing rather than at a name.
                    backgrounds.forEachIndexed { index, background ->
                        Box(
                            modifier = Modifier
                                .size(StatusesSkin.colourDot)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(background.start, background.end),
                                        start = Offset.Zero,
                                        end = Offset(StatusesSkin.colourDot.value, StatusesSkin.colourDot.value),
                                    ),
                                    CircleShape,
                                )
                                .then(
                                    if (index == picked) Modifier.border(2.dp, Color.White, CircleShape) else Modifier,
                                )
                                .clickable { picked = index }
                                .testTag("status_composer_colour_$index"),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    GlassCircle(
                        text = "جهات",
                        tag = "status_composer_contacts",
                        size = StatusesSkin.contactsButton,
                        enabled = false,
                        onClick = {},
                    )
                    Box(
                        modifier = Modifier
                            .size(StatusesSkin.sendButton)
                            .background(Color.White, CircleShape)
                            .clickable(enabled = !busy && text.isNotBlank()) { onPostText(text) }
                            .testTag("status_composer_send"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (busy) "…" else "➤",
                            color = ground.end,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
            // §3.2's privacy copy, in the place where it matters: a person posts from here, so the
            // audience is shown and changed here instead of only on the my-status screen. The server
            // keeps two values, friends and nobody, and this row offers exactly those two: the
            // spec's «جهات اتصالي باستثناء...» and «مشاركة مع... فقط» need a server that stores the
            // lists, and drawing them now would be two controls that cannot save anything.
            Row(
                modifier = Modifier.fillMaxWidth().testTag("status_composer_audience"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                Text(
                    text = "مين يشوف حالتك:",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = StatusesSkin.myHint,
                )
                AudienceChip(
                    label = "أصدقائك",
                    chosen = visibility == "friends",
                    enabled = !busy,
                    tag = "status_composer_audience_friends",
                    onClick = { onChooseVisibility("friends") },
                )
                AudienceChip(
                    label = "محدش",
                    chosen = visibility == "nobody",
                    enabled = !busy,
                    tag = "status_composer_audience_nobody",
                    onClick = { onChooseVisibility("nobody") },
                )
                if (visibility == null) {
                    Text(
                        text = "…",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = StatusesSkin.myHint,
                        modifier = Modifier.testTag("status_composer_audience_unknown"),
                    )
                }
            }
            Text(
                text = "ده إعداد في حسابك على السيرفر. اختيار ناس معيّنين أو استثناء ناس لسه مش مبني، فزرار «جهات» خامل.",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = StatusesSkin.myHint,
            )
        }
    }
}

/**
 * One audience the server really keeps, drawn on the composer's ground.
 *
 * White on the gradient with a translucent fill so it reads on all four backgrounds, and a check on
 * the chosen one: the chosen value is the only one that cannot be tapped, because tapping it would
 * be a write that changes nothing.
 */
@Composable
private fun AudienceChip(
    label: String,
    chosen: Boolean,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Text(
        text = if (chosen) "$label ✓" else label,
        color = Color.White,
        fontSize = StatusesSkin.myHint,
        modifier = Modifier
            .clip(RoundedCornerShape(StatusesSkin.chipRadius))
            .background(Color.White.copy(alpha = if (chosen) 0.22f else 0.10f))
            .then(
                if (chosen) Modifier.border(1.dp, Color.White, RoundedCornerShape(StatusesSkin.chipRadius))
                else Modifier,
            )
            .clickable(enabled = enabled && !chosen) { onClick() }
            .padding(horizontal = Space.s, vertical = Space.xs)
            .testTag(tag),
    )
}

/** A glass circle from the reference: 38dp, translucent white, a glyph or a short word inside. */
@Composable
private fun GlassCircle(
    text: String,
    tag: String,
    onClick: () -> Unit,
    size: Dp = StatusesSkin.glassCircle,
    enabled: Boolean = true,
) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color.White.copy(alpha = if (enabled) 0.18f else 0.08f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = Color.White.copy(alpha = if (enabled) 0.95f else 0.4f),
            fontSize = if (text.length > 2) StatusesSkin.myHint else StatusesSkin.rowTime,
        )
    }
}

/**
 * The five colours the composer offers.
 *
 * The reference draws five dots (U8) and says the backgrounds are the owner's colours; it does not
 * name them. These are the app's own palette taken dark, so white text reads on every one of them
 * and both schemes keep working instead of a hardcoded hue that fails one of them.
 */
@Composable
internal fun statusBackgrounds(): List<StatusBackground> = StatusBackgrounds.ALL

/** The server's cap, so a too-long status is caught on the phone rather than by a 400. */
internal const val STATUS_MAX_TEXT = 700
