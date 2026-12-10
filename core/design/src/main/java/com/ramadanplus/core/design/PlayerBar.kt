package com.ramadanplus.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/*
 * The Water Glass player bar.
 *
 * It is the bar he approved on the Quran screens: charcoal, cream icons, gold for the part that has
 * been played, a thin seek line with the two times under it, three large transport controls, then
 * repeat on the left and speed on the right. The stop control is a rounded square inside a circle,
 * exactly as it is on the device today.
 *
 * Nothing here reads a player, a repository or a saved setting. It takes numbers and callbacks, so
 * the Quran reader, the adhan preview and anything else that plays can put the same bar on screen.
 * The arithmetic behind it lives in PlayerBarMath.kt, where it is asserted without a device.
 */

/*
 * The bar's two own numbers. They are kept exactly as the approved screen has them and neither is a
 * step of the spacing scale, so they are named here instead of being rounded to the nearest one: a
 * 2.dp change in a bar he has already looked at is still a change.
 */
private val BarVerticalInset = 10.dp
private val BarControlGap = 14.dp

/**
 * The player bar, drawn to the shape he sent: a thin seek line, the two times under it, three large
 * transport controls, then repeat and speed underneath.
 *
 * It is meant to sit below the text rather than over it, so the last line of a page can always
 * scroll clear of it.
 *
 * @param title the line above the seek bar: what is playing, and where inside it. The caller
 *   composes it, because only the caller knows the words. The Quran reader passes
 *   `"$surahName · آية $ayahNumber"`, which is what the approved screen shows.
 * @param tagPrefix the prefix of every test tag in the bar. The defaults are the tags the on-device
 *   checks already look for, so moving a screen onto this bar does not break them.
 */
@Composable
fun WaterGlassPlayerBar(
    title: String,
    positionMs: Int,
    durationMs: Int,
    isPlaying: Boolean,
    loading: Boolean,
    repeatCount: Int,
    speed: Float,
    onSeek: (fraction: Float) -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onCycleSpeed: () -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "playback",
) {
    Surface(color = PlayerBarSurface, modifier = modifier.fillMaxWidth().testTag("${tagPrefix}_bar")) {
        // The bar is laid out left to right even though the app is Arabic: the pictures put the
        // position on the left, the total on the right, previous before play before next, repeat on
        // the left and speed on the right. An RTL container mirrors every one of those. The Arabic
        // inside each Text still reads right to left on its own.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.l, vertical = BarVerticalInset),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = PlayerBarMuted,
                    modifier = Modifier.testTag("${tagPrefix}_ayah_label"),
                )
                Slider(
                    value = progressFraction(positionMs, durationMs),
                    onValueChange = onSeek,
                    colors = SliderDefaults.colors(
                        thumbColor = PlayerBarIcon,
                        activeTrackColor = PlayerBarGold,
                        inactiveTrackColor = PlayerBarTrack,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Sizes.playerSliderHeight)
                        .testTag("${tagPrefix}_slider"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().testTag("${tagPrefix}_times"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = isolate(formatPosition(positionMs)),
                        style = MaterialTheme.typography.labelLarge,
                        color = PlayerBarIcon,
                        modifier = Modifier.testTag("${tagPrefix}_position"),
                    )
                    Text(
                        text = isolate(formatPosition(durationMs)),
                        style = MaterialTheme.typography.labelLarge,
                        color = PlayerBarIcon,
                        modifier = Modifier.testTag("${tagPrefix}_total"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = Space.s),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BarButton(
                        tag = "${tagPrefix}_previous",
                        description = "السابق",
                        onClick = onPrevious,
                    ) { drawSkip(forward = false) }
                    BarButton(
                        tag = "${tagPrefix}_play_pause",
                        description = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                        size = Sizes.playerPlay,
                        onClick = onPlayPause,
                    ) {
                        if (isPlaying) drawPause() else drawPlay()
                    }
                    BarButton(
                        tag = "${tagPrefix}_next",
                        description = "التالي",
                        onClick = onNext,
                    ) { drawSkip(forward = true) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(BarControlGap),
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            BarButton(
                                tag = "${tagPrefix}_repeat",
                                description = if (repeatCount > 1) {
                                    "تكرار $repeatCount مرات، اضغط للتغيير"
                                } else {
                                    "تكرار مرة واحدة، اضغط للتغيير"
                                },
                                size = Sizes.playerSmallControl,
                                onClick = onCycleRepeat,
                            ) { drawRepeat(active = repeatCount > 1) }
                            if (repeatCount > 1) {
                                Text(
                                    text = "$repeatCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PlayerBarGold,
                                    modifier = Modifier
                                        .padding(top = Space.xxs, end = Space.xxs)
                                        .testTag("${tagPrefix}_repeat_badge"),
                                )
                            }
                        }
                        BarButton(
                            tag = "${tagPrefix}_stop",
                            description = "إنهاء",
                            size = Sizes.playerSmallControl,
                            onClick = onStop,
                        ) { drawStop() }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = speedLabel(speed),
                            style = MaterialTheme.typography.labelSmall,
                            color = PlayerBarMuted,
                            modifier = Modifier
                                .padding(end = Space.xs)
                                .testTag("${tagPrefix}_speed_label"),
                        )
                        BarButton(
                            tag = "${tagPrefix}_speed",
                            description = "السرعة ${speedLabel(speed)}، اضغط للتغيير",
                            size = Sizes.playerSmallControl,
                            onClick = onCycleSpeed,
                        ) { drawSliders() }
                    }
                }
            }
        }
    }
}

/**
 * One round control. The glyph is drawn, not an icon font, so it keeps the bar's cream and gold at
 * any size and needs no icon dependency.
 */
@Composable
private fun BarButton(
    tag: String,
    description: String,
    onClick: () -> Unit,
    size: Dp = Sizes.playerControl,
    content: DrawScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.62f), onDraw = content)
    }
}

/** Two triangles pointing the way the control moves through the text. */
private fun DrawScope.drawSkip(forward: Boolean) {
    val w = size.width
    val h = size.height
    val triangle = w * 0.42f
    val gap = w * 0.08f
    repeat(2) { index ->
        val left = index * (triangle + gap)
        val path = Path().apply {
            if (forward) {
                moveTo(left, 0f)
                lineTo(left + triangle, h / 2f)
                lineTo(left, h)
            } else {
                moveTo(w - left, 0f)
                lineTo(w - left - triangle, h / 2f)
                lineTo(w - left, h)
            }
            close()
        }
        drawPath(path, color = PlayerBarIcon)
    }
}

private fun DrawScope.drawPlay() {
    val path = Path().apply {
        moveTo(size.width * 0.16f, 0f)
        lineTo(size.width * 0.92f, size.height / 2f)
        lineTo(size.width * 0.16f, size.height)
        close()
    }
    drawPath(path, color = PlayerBarIcon)
}

private fun DrawScope.drawPause() {
    val barWidth = size.width * 0.26f
    val gap = size.width * 0.18f
    val left = size.width / 2f - gap / 2f - barWidth
    val radius = barWidth / 2f
    drawRoundRect(
        color = PlayerBarIcon,
        topLeft = Offset(left, 0f),
        size = Size(barWidth, size.height),
        cornerRadius = CornerRadius(radius, radius),
    )
    drawRoundRect(
        color = PlayerBarIcon,
        topLeft = Offset(left + barWidth + gap, 0f),
        size = Size(barWidth, size.height),
        cornerRadius = CornerRadius(radius, radius),
    )
}

/** The stop control: a rounded square, which is the shape he approved for it. */
private fun DrawScope.drawStop() {
    val side = size.width * 0.62f
    val offset = (size.width - side) / 2f
    drawRoundRect(
        color = PlayerBarIcon,
        topLeft = Offset(offset, (size.height - side) / 2f),
        size = Size(side, side),
        cornerRadius = CornerRadius(side * 0.2f, side * 0.2f),
    )
}

/** A rounded loop with an arrow head: the repeat control. Gold when it is doing something. */
private fun DrawScope.drawRepeat(active: Boolean) {
    val colour = if (active) PlayerBarGold else PlayerBarIcon
    val stroke = size.height * 0.11f
    val inset = stroke / 2f
    drawRoundRect(
        color = colour,
        topLeft = Offset(inset, size.height * 0.12f),
        size = Size(size.width - stroke, size.height * 0.76f),
        cornerRadius = CornerRadius(size.height * 0.2f, size.height * 0.2f),
        style = Stroke(width = stroke),
    )
    // A solid head at the top right, with the loop's edge masked under it so the shape reads as an
    // arrow going round. The first version's head was a hairline triangle that vanished at this
    // size, which made the control look like a plain rounded box.
    val headW = size.width * 0.36f
    val headH = size.height * 0.34f
    val headLeft = size.width * 0.5f
    drawRect(
        color = PlayerBarSurface,
        topLeft = Offset(headLeft - stroke, inset - stroke * 1.5f),
        size = Size(headW + stroke * 2f, stroke * 3f),
    )
    val head = Path().apply {
        moveTo(headLeft, inset - headH / 2f)
        lineTo(headLeft + headW, inset)
        lineTo(headLeft, inset + headH / 2f)
        close()
    }
    drawPath(head, color = colour)
}

/** Three short lines with knobs: the speed control. */
private fun DrawScope.drawSliders() {
    val stroke = size.height * 0.1f
    val rows = 3
    for (row in 0 until rows) {
        val y = size.height * (0.2f + row * 0.3f)
        drawLine(
            color = PlayerBarIcon,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = stroke,
        )
        val knobX = when (row) {
            0 -> size.width * 0.3f
            1 -> size.width * 0.68f
            else -> size.width * 0.45f
        }
        drawCircle(color = PlayerBarIcon, radius = stroke * 1.7f, center = Offset(knobX, y))
    }
}
