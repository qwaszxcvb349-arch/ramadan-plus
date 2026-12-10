package com.ramadanplus.ui.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.quran.PrintedPage

/**
 * The printed mushaf page: 15 lines, each word of a line spread across the width so every line
 * ends flush, the way the book does. A line number with no words (a surah header slot) is left as
 * empty space, because the printed page leaves it for the header.
 *
 * The recited ayah is marked yellow, as on the running-text view.
 */
@Composable
fun PrintedPageBody(
    page: PrintedPage,
    playingSurah: Int,
    playingAyah: Int?,
    currentWord: Int?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.testTag("mushaf_printed")) {
        val density = LocalDensity.current
        val lineHeight = maxHeight / PrintedPage.LINES
        // About 23 characters of width per sp of font on a line of ~50 letters; the picture decides
        // whether this is right, not the arithmetic.
        val fontSp = (maxWidth.value / 21.5f).coerceIn(12f, 26f)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                for (number in 1..PrintedPage.LINES) {
                    val words = page.lines[number].orEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth().height(lineHeight),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        words.forEach { word ->
                            val active = playingAyah == word.ayah && playingSurah == word.surah
                            Text(
                                text = if (word.isAyahEnd) "\u06DD" + word.text else word.text,
                                fontSize = fontSp.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                fontWeight = if (word.isAyahEnd) FontWeight.Bold else FontWeight.Normal,
                                color = if (word.isAyahEnd) Color(0xFF8A6D1F) else MaterialTheme.colorScheme.onBackground,
                                modifier = if (active) Modifier.background(AyahHighlight) else Modifier,
                            )
                        }
                    }
                }
            }
        }
    }
}
