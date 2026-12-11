package com.ramadanplus.ui.quran

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.ArabicText

/**
 * His bookmarks, and the page marks the page view already kept, in one place.
 *
 * A bookmark here is a verse, not a number: it carries the surah and the ayah, so opening it puts
 * him back at the verse he marked, and a label so a list of bookmarks reads as his own list. The
 * page bookmarks from the written mushaf are shown beside them, because they exist and dropping
 * them from the one screen that shows bookmarks would be a lie about what he saved.
 *
 * Nothing on this screen needs a network or an account: a mark is written to the phone the moment
 * it is made, and the sync uploads it when there is somewhere to upload it to.
 */
@Composable
fun QuranMarksScreen(
    marks: QuranMarksStore,
    progress: ReadingProgressStore,
    surahName: (Int) -> String,
    onOpenPage: (Int) -> Unit,
    onOpenAyah: (surah: Int, ayah: Int) -> Unit,
    onShare: (surah: Int, ayah: Int) -> Unit,
    onBack: () -> Unit,
) {
    var verseMarks by remember { mutableStateOf(marks.marks()) }
    var pageMarks by remember { mutableStateOf(progress.bookmarks()) }
    var flash by remember { mutableStateOf<String?>(null) }
    val position = remember { progress.lastPosition() }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("screen_quran_marks")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("marks_back")) { Text("رجوع") }
            Text(
                text = QuranMarksText.TITLE,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = {
                    val at = position
                    if (at == null) {
                        flash = QuranMarksText.NO_POSITION
                    } else {
                        verseMarks = marks.addMark(at.surah, at.ayah, at.page, "")
                        flash = QuranMarksText.MARKED
                    }
                },
                modifier = Modifier.testTag("marks_add_here"),
            ) { Text(QuranMarksText.ADD_MARK) }
        }
        flash?.let { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 4.dp).testTag("marks_flash"),
            )
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            item { SectionLine(QuranMarksText.MARKS_SECTION) }
            if (verseMarks.isEmpty()) {
                item { EmptyLine(QuranMarksText.NO_MARKS) }
            }
            items(verseMarks, key = { "mark-${it.surah}-${it.ayah}" }) { mark ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("mark_row_${mark.surah}_${mark.ayah}"),
                ) {
                    Text(
                        text = mark.label.ifBlank { QuranMarksText.place(surahName(mark.surah), mark.surah, mark.ayah) },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.clickable { onOpenAyah(mark.surah, mark.ayah) },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = { onOpenAyah(mark.surah, mark.ayah) },
                            modifier = Modifier.testTag("mark_open_${mark.surah}_${mark.ayah}"),
                        ) { Text("فتح") }
                        TextButton(
                            onClick = { onShare(mark.surah, mark.ayah) },
                            modifier = Modifier.testTag("mark_share_${mark.surah}_${mark.ayah}"),
                        ) { Text("مشاركة") }
                        TextButton(
                            onClick = {
                                verseMarks = marks.removeMark(mark.surah, mark.ayah)
                                flash = QuranMarksText.REMOVED
                            },
                            modifier = Modifier.testTag("mark_delete_${mark.surah}_${mark.ayah}"),
                        ) { Text("حذف") }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }

            if (pageMarks.isNotEmpty()) {
                item { SectionLine(QuranMarksText.PAGES_SECTION) }
                items(pageMarks.sorted().toList(), key = { "page-$it" }) { page ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("page_mark_$page"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "صفحة ${ArabicText.digits(page)}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.clickable { onOpenPage(page) },
                        )
                        TextButton(
                            onClick = {
                                progress.toggleBookmark(page)
                                pageMarks = progress.bookmarks()
                            },
                            modifier = Modifier.testTag("page_mark_delete_$page"),
                        ) { Text("حذف") }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }

        }
    }

}

@Composable
private fun SectionLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun EmptyLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

/** Every word this screen says, in one place, so a JVM test can read it. */
object QuranMarksText {

    const val TITLE = "العلامات المرجعية"
    const val MARKS_SECTION = "العلامات المرجعية"
    const val PAGES_SECTION = "صفحات محفوظة"

    const val NO_MARKS = "لا علامات بعد. اقرأ آية واضغط «أضف علامة»."
    const val NO_POSITION = "لم تقرأ صفحة بعد، فلا موضع لعلامة."
    const val MARKED = "حُفظت علامة عند موضعك."
    const val REMOVED = "حُذفت العلامة."
    const val ADD_MARK = "أضف علامة"

    fun place(surahName: String?, surah: Int, ayah: Int): String {
        val name = surahName?.takeIf { it.isNotBlank() } ?: "سورة ${ArabicText.digits(surah)}"
        return "$name · آية ${ArabicText.digits(ayah)}"
    }

}
