package com.ramadanplus.ui.quran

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/** The palette he sent: charcoal surface, cream icons, gold for what has been played. */
// The bar is a light card on the paper, not a dark slab: the approved design puts the reader on
// cream and the player in a white card above the navigation, with the gold kept for the played part
// of the track. The old greys were a slab of their own, which is the one thing the design rules out.
private val BarSurface = com.ramadanplus.core.design.CreamSurface
private val BarIcon = com.ramadanplus.core.design.InkPrimary
private val BarGold = com.ramadanplus.core.design.GoldAccent
private val BarTrack = com.ramadanplus.core.design.CreamLine
private val BarMuted = com.ramadanplus.core.design.InkSecondary

/** mm:ss for a position in the current ayah. */
internal fun formatPosition(millis: Int): String {
    val safe = millis.coerceAtLeast(0)
    val seconds = safe / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

/**
 * The position and the total as one Arabic sentence: «٠:٠٦ من ٠:٠٨».
 *
 * They used to be two numbers at opposite ends of the row, and in an Arabic layout the reader could
 * take the total for the position: the design review read the bar as 0:08 / 0:06 for a position of
 * six seconds of eight. A sentence cannot be read backwards, and Arabic-Indic digits match the rest
 * of the app.
 */
internal fun formatTimesAr(positionMs: Int, durationMs: Int): String {
    fun ar(millis: Int): String = formatPosition(millis).map { character ->
        if (character in '0'..'9') "٠١٢٣٤٥٦٧٨٩"[character - '0'] else character
    }.joinToString("")
    return "${ar(positionMs)} من ${ar(durationMs)}"
}

/**
 * One number, isolated left-to-right.
 *
 * The isolate is load bearing: inside an Arabic paragraph the bidi algorithm is free to reorder
 * neutral runs, and "0:51" can reach the reader as "51:0". Each number is isolated on its own, and
 * the row places position and total explicitly rather than trusting a paragraph direction.
 */
internal fun isolate(text: String): String = "\u2066$text\u2069"

/** Fraction of the current ayah played, kept here so the bar and the reader agree. */
internal fun progressFraction(positionMs: Int, durationMs: Int): Float =
    if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

internal fun fractionToMillis(fraction: Float, durationMs: Int): Int =
    (fraction.coerceIn(0f, 1f) * durationMs).roundToInt()

/** The speeds the sliders control offers, in order. */
internal val PLAYBACK_SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f)

/** The next speed in the cycle, so the control can never land on a value the player refuses. */
internal fun nextSpeed(current: Float): Float {
    val index = PLAYBACK_SPEEDS.indexOfFirst { abs(it - current) < 0.001f }
    return PLAYBACK_SPEEDS[(index + 1).mod(PLAYBACK_SPEEDS.size)]
}

/** How the speed reads on the bar: 0.75x, 1.0x, 1.25x, 1.5x. */
internal fun speedLabel(speed: Float): String {
    val hundredths = (speed * 100).roundToInt()
    val whole = hundredths / 100
    val fraction = hundredths % 100
    return when {
        fraction == 0 -> "$whole.0×"
        fraction % 10 == 0 -> "$whole.${fraction / 10}×"
        else -> "$whole.${fraction.toString().padStart(2, '0')}×"
    }
}

/**
 * The playback bar, drawn to the shape he sent: a thin seek line, the two times under it, three
 * large transport controls, then repeat and speed underneath.
 *
 * It sits below the text rather than over it, so the last ayah can always scroll clear of it.
 */
@Composable
fun PlaybackBar(
    surahName: String,
    ayahNumber: Int?,
    positionMs: Int,
    durationMs: Int,
    isPlaying: Boolean,
    isPaused: Boolean,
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
) {
    val label = when {
        loading -> "$surahName · جارٍ التحميل"
        ayahNumber != null -> "$surahName · آية $ayahNumber"
        else -> "$surahName · لم تبدأ التلاوة"
    }
    Surface(
        color = BarSurface,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = modifier.fillMaxWidth().testTag("playback_bar"),
    ) {
        // The bar is laid out left to right even though the app is Arabic: the pictures put the
        // position on the left, the total on the right, previous before play before next, repeat on
        // the left and speed on the right. An RTL container mirrors every one of those. The Arabic
        // inside each Text still reads right to left on its own.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = BarMuted,
                modifier = Modifier.testTag("playback_ayah_label"),
            )
            Slider(
                value = progressFraction(positionMs, durationMs),
                onValueChange = onSeek,
                colors = SliderDefaults.colors(
                    thumbColor = BarIcon,
                    activeTrackColor = BarGold,
                    inactiveTrackColor = BarTrack,
                ),
                modifier = Modifier.fillMaxWidth().height(28.dp).testTag("playback_slider"),
            )
            // One sentence, not two numbers at opposite ends: with the two, the total could be read
            // as the position, which is exactly what the design review reported.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatTimesAr(positionMs, durationMs),
                    style = MaterialTheme.typography.labelLarge,
                    color = BarIcon,
                    modifier = Modifier.testTag("playback_times"),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarButton(
                    tag = "playback_previous",
                    description = "الآية السابقة",
                    onClick = onPrevious,
                ) { drawSkip(forward = false) }
                BarButton(
                    tag = "playback_play_pause",
                    description = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                    size = 64.dp,
                    onClick = onPlayPause,
                ) {
                    if (isPlaying) drawPause() else drawPlay()
                }
                BarButton(
                    tag = "playback_next",
                    description = "الآية التالية",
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
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        BarButton(
                            tag = "playback_repeat",
                            description = if (repeatCount > 1) {
                                "تكرار الآية ${repeatCount} مرات، اضغط للتغيير"
                            } else {
                                "تكرار الآية مرة واحدة، اضغط للتغيير"
                            },
                            size = 40.dp,
                            onClick = onCycleRepeat,
                        ) { drawRepeat(active = repeatCount > 1) }
                        if (repeatCount > 1) {
                            Text(
                                text = "$repeatCount",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = BarGold,
                                modifier = Modifier.padding(top = 2.dp, end = 2.dp).testTag("playback_repeat_badge"),
                            )
                        }
                    }
                    BarButton(
                        tag = "playback_stop",
                        description = "إنهاء التلاوة",
                        size = 40.dp,
                        onClick = onStop,
                    ) { drawStop() }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = speedLabel(speed),
                        style = MaterialTheme.typography.labelSmall,
                        color = BarMuted,
                        modifier = Modifier.padding(end = 4.dp).testTag("playback_speed_label"),
                    )
                    BarButton(
                        tag = "playback_speed",
                        description = "سرعة التلاوة ${speedLabel(speed)}، اضغط للتغيير",
                        size = 40.dp,
                        onClick = onCycleSpeed,
                    ) { drawSliders() }
                }
            }
        }
        }
    }
}

@Composable
private fun BarButton(
    tag: String,
    description: String,
    onClick: () -> Unit,
    size: Dp = 48.dp,
    content: DrawScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.62f), onDraw = content)
    }
}

/** Two triangles pointing the way the control moves through the surah. */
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
        drawPath(path, color = BarIcon)
    }
}

private fun DrawScope.drawPlay() {
    val path = Path().apply {
        moveTo(size.width * 0.16f, 0f)
        lineTo(size.width * 0.92f, size.height / 2f)
        lineTo(size.width * 0.16f, size.height)
        close()
    }
    drawPath(path, color = BarIcon)
}

private fun DrawScope.drawPause() {
    val barWidth = size.width * 0.26f
    val gap = size.width * 0.18f
    val left = size.width / 2f - gap / 2f - barWidth
    val radius = barWidth / 2f
    drawRoundRect(
        color = BarIcon,
        topLeft = androidx.compose.ui.geometry.Offset(left, 0f),
        size = androidx.compose.ui.geometry.Size(barWidth, size.height),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
    )
    drawRoundRect(
        color = BarIcon,
        topLeft = androidx.compose.ui.geometry.Offset(left + barWidth + gap, 0f),
        size = androidx.compose.ui.geometry.Size(barWidth, size.height),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
    )
}

private fun DrawScope.drawStop() {
    val side = size.width * 0.62f
    val offset = (size.width - side) / 2f
    drawRoundRect(
        color = BarIcon,
        topLeft = androidx.compose.ui.geometry.Offset(offset, (size.height - side) / 2f),
        size = androidx.compose.ui.geometry.Size(side, side),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * 0.2f, side * 0.2f),
    )
}

/** A rounded loop with an arrow head: the repeat control. Gold when it is doing something. */
private fun DrawScope.drawRepeat(active: Boolean) {
    val colour = if (active) BarGold else BarIcon
    val stroke = size.height * 0.11f
    val inset = stroke / 2f
    drawRoundRect(
        color = colour,
        topLeft = androidx.compose.ui.geometry.Offset(inset, size.height * 0.12f),
        size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height * 0.76f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height * 0.2f, size.height * 0.2f),
        style = Stroke(width = stroke),
    )
    // A solid head at the top right, with the loop's edge masked under it so the shape reads as an
    // arrow going round. The first version's head was a hairline triangle that vanished at this
    // size, which made the control look like a plain rounded box.
    val headW = size.width * 0.36f
    val headH = size.height * 0.34f
    val headLeft = size.width * 0.5f
    drawRect(
        color = BarSurface,
        topLeft = androidx.compose.ui.geometry.Offset(headLeft - stroke, inset - stroke * 1.5f),
        size = androidx.compose.ui.geometry.Size(headW + stroke * 2f, stroke * 3f),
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
            color = BarIcon,
            start = androidx.compose.ui.geometry.Offset(0f, y),
            end = androidx.compose.ui.geometry.Offset(size.width, y),
            strokeWidth = stroke,
        )
        val knobX = when (row) {
            0 -> size.width * 0.3f
            1 -> size.width * 0.68f
            else -> size.width * 0.45f
        }
        drawCircle(color = BarIcon, radius = stroke * 1.7f, center = androidx.compose.ui.geometry.Offset(knobX, y))
    }
}
