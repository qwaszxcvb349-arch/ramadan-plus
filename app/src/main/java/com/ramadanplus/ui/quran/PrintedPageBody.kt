package com.ramadanplus.ui.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.quran.PrintedPage
import com.ramadanplus.core.quran.PrintedWord

/** A line the printed page keeps for a surah header or its basmala. */
data class PrintedSlot(val text: String, val isHeader: Boolean)

/**
 * Where the surah header and basmala slots sit on a page: the printed page leaves them just above
 * the first ayah of a surah, so the basmala is the line directly above and the header the one above
 * that. Al-Fatiha has only a header (its basmala is ayah 1) and At-Tawbah has only a header too.
 */
internal fun printedSlots(
    page: PrintedPage,
    surahName: (Int) -> String,
    basmala: String,
): Map<Int, PrintedSlot> {
    val slots = mutableMapOf<Int, PrintedSlot>()
    for ((line, words) in page.lines) {
        val first = words.firstOrNull { it.ayah == 1 && it.position == 1 } ?: continue
        val header = if (first.surah == 1 || first.surah == 9) line - 1 else line - 2
        if (first.surah != 1 && first.surah != 9 && line - 1 >= 1 && page.lines[line - 1] == null) {
            slots[line - 1] = PrintedSlot(basmala, isHeader = false)
        }
        if (header >= 1 && page.lines[header] == null) {
            slots[header] = PrintedSlot("سورة " + surahName(first.surah), isHeader = true)
        }
    }
    return slots
}

/**
 * The printed mushaf page: 15 lines. The words of a line are spread so it ends flush at both
 * edges, and the gap between two words of the recited ayah is filled too, so the marking is one
 * band along the line instead of a box per word.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PrintedPageBody(
    page: PrintedPage,
    slots: Map<Int, PrintedSlot>,
    playingSurah: Int,
    playingAyah: Int?,
    onWordTap: (surah: Int, ayah: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val context = androidx.compose.ui.platform.LocalContext.current
    // The King Fahd Complex face the page text is written for, bundled unmodified under its own
    // licence (core/quran/src/main/assets/fonts/UthmanicHafs-LICENSE.txt).
    val hafs = androidx.compose.runtime.remember {
        androidx.compose.ui.text.font.FontFamily(
            androidx.compose.ui.text.font.Font("fonts/UthmanicHafs1Ver18.ttf", context.assets),
        )
    }
    val base = LocalTextStyle.current.merge(TextStyle(fontFamily = hafs))
    BoxWithConstraints(
        modifier = modifier.testTag("mushaf_printed").semantics { testTagsAsResourceId = true },
    ) {
        val lineHeight = maxHeight / PrintedPage.LINES
        val widthPx = with(density) { (maxWidth - 20.dp).toPx() }

        fun styleFor(word: PrintedWord, sp: Float) = base.merge(
            TextStyle(fontSize = sp.sp, fontWeight = if (word.isAyahEnd) FontWeight.Bold else FontWeight.Normal),
        )
        // The King Fahd font draws the ayah-end medallion around the digits itself; adding U+06DD
        // as well drew a second circle (seen on the emulator), so the word text is used as is.
        fun label(word: PrintedWord) = word.text
        fun natural(words: List<PrintedWord>, sp: Float): Float =
            words.sumOf { measurer.measure(label(it), styleFor(it, sp), maxLines = 1, softWrap = false).size.width.toDouble() }.toFloat()

        // The largest size at which the widest line still fits with room for the gaps.
        val trialSp = (maxWidth.value / 20f).coerceIn(12f, 26f)
        val fontSp = (trialSp * (widthPx / (page.lines.values.maxOf { natural(it, trialSp) } * 1.04f)))
            .coerceAtMost(trialSp).coerceAtLeast(10f)

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            // Pages 1 and 2 are short, and the book sets their lines in the middle of the page
            // rather than at the top. Every other page fills its 15 lines, so nothing moves there.
            val used = (page.lines.keys + slots.keys)
            val centre = page.page <= 2 && used.isNotEmpty()
            val rows = if (centre) used.min()..used.max() else 1..PrintedPage.LINES
            Column(
                modifier = Modifier.fillMaxWidth().then(if (centre) Modifier.height(maxHeight) else Modifier).padding(horizontal = 10.dp),
                verticalArrangement = if (centre) Arrangement.Center else Arrangement.Top,
            ) {
                for (number in rows) {
                    val words = page.lines[number].orEmpty()
                    val slot = slots[number]
                    if (words.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(lineHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (slot != null) {
                                Text(
                                    text = slot.text,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = (fontSp * if (slot.isHeader) 1.1f else 1f).sp),
                                    color = if (slot.isHeader) Color(0xFF8A6D1F) else MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.testTag(if (slot.isHeader) "printed_surah_header" else "printed_basmala"),
                                )
                            }
                        }
                        continue
                    }
                    val gapPx = ((widthPx - natural(words, fontSp)) / (words.size - 1).coerceAtLeast(1)).coerceAtLeast(0f)
                    val gap = with(density) { gapPx.toDp() }
                    Row(
                        modifier = Modifier.fillMaxWidth().height(lineHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Words are grouped into runs of the same state, and a run of the recited
                        // ayah gets ONE background behind all its words and the gaps between them,
                        // so the band has no seams where one word's box ends and the next begins.
                        val runs = mutableListOf<MutableList<PrintedWord>>()
                        words.forEach { word ->
                            val isActive = playingAyah == word.ayah && playingSurah == word.surah
                            val last = runs.lastOrNull()
                            val lastActive = last?.first()?.let { playingAyah == it.ayah && playingSurah == it.surah }
                            if (last != null && lastActive == isActive) last += word else runs += mutableListOf(word)
                        }
                        runs.forEachIndexed { runIndex, run ->
                            val active = run.first().let { playingAyah == it.ayah && playingSurah == it.surah }
                            if (runIndex > 0) Spacer(Modifier.width(gap))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = if (active) Modifier.height(lineHeight * 0.8f).background(AyahHighlight) else Modifier,
                            ) {
                                run.forEachIndexed { index, word ->
                                    if (index > 0) Spacer(Modifier.width(gap))
                                    Text(
                                        text = label(word),
                                        style = styleFor(word, fontSp),
                                        maxLines = 1,
                                        softWrap = false,
                                        // Visible, so the small marks above a word are not cut at the row.
                                        overflow = TextOverflow.Visible,
                                        color = if (word.isAyahEnd) Color(0xFF8A6D1F) else MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier
                                            .clickable { onWordTap(word.surah, word.ayah) }
                                            .testTag("printed_word_${word.surah}_${word.ayah}_${word.position}"),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
