package com.ramadanplus.ui.quran

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** mm:ss for a position in the current ayah. */
internal fun formatPosition(millis: Int): String {
    val safe = millis.coerceAtLeast(0)
    val seconds = safe / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

/** Fraction of the current ayah played, kept here so the bar and the reader agree. */
internal fun progressFraction(positionMs: Int, durationMs: Int): Float =
    if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

/**
 * Position and total, each number isolated left-to-right (LRI ... PDI).
 *
 * Two layers of isolation, both load bearing. The inner ones keep each number's own digits in
 * order. The outer one holds the pair left to right: without it the Arabic paragraph direction
 * lays the two numbers out right to left, and "0:04 / 0:05" reaches the reader as "0:05 / 0:04",
 * which looks like the total is smaller than the position. A player's readout is position then
 * total whichever language the rest of the screen is in.
 */
internal fun formatTimes(positionMs: Int, durationMs: Int): String =
    "\u2066\u2066${formatPosition(positionMs)}\u2069 / \u2066${formatPosition(durationMs)}\u2069\u2069"

internal fun fractionToMillis(fraction: Float, durationMs: Int): Int =
    (fraction.coerceIn(0f, 1f) * durationMs).roundToInt()

/**
 * The playback bar: where he is, how far through the ayah, and the controls.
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
    onSeek: (fraction: Float) -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when {
        loading -> "$surahName · جارٍ التحميل"
        ayahNumber != null -> "$surahName · آية $ayahNumber"
        else -> "$surahName · لم تبدأ التلاوة"
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = modifier.fillMaxWidth().testTag("playback_bar"),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("playback_ayah_label"),
                )
                Text(
                    // Isolated left-to-right: without the isolate the bidi algorithm swaps the two
                    // number groups inside an RTL line, so a reader sees "0:05 / 0:04" when the
                    // position is four seconds of a five second ayah.
                    text = formatTimes(positionMs, durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("playback_times"),
                )
            }
            Slider(
                value = progressFraction(positionMs, durationMs),
                onValueChange = onSeek,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
                modifier = Modifier.fillMaxWidth().testTag("playback_slider"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onPrevious, modifier = Modifier.testTag("playback_previous")) {
                    Text("السابقة")
                }
                TextButton(onClick = onPlayPause, modifier = Modifier.testTag("playback_play_pause")) {
                    Text(if (isPlaying) "إيقاف مؤقت" else if (isPaused) "متابعة" else "تشغيل")
                }
                TextButton(onClick = onStop, modifier = Modifier.testTag("playback_stop")) {
                    Text("إنهاء")
                }
                TextButton(onClick = onNext, modifier = Modifier.testTag("playback_next")) {
                    Text("التالية")
                }
            }
        }
    }
}
