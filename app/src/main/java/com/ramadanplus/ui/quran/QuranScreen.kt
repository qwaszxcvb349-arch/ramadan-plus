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
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.quran.BundledQuranRepository
import com.ramadanplus.core.quran.MushafAssets
import com.ramadanplus.core.quran.Surah

/**
 * The three modes the owner described, and nothing else.
 *
 * Reading has no audio at all. The audio mode asks for the reciter first and then what to read.
 * Kids mode is not built yet, so it says so on its own screen rather than opening something that
 * only looks finished.
 */
enum class QuranMode(val labelAr: String, val descriptionAr: String) {
    READING("وضع القراءة", "قراءة فقط، بلا صوت"),
    KIDS("وضع الأطفال", "صوت وصورة، للصغار"),
    AUDIO_ONLY("وضع الصوت فقط", "استماع في البيت والعمل"),
    ;

    /** Reading mode is silent; the other two play. */
    val hasAudio: Boolean get() = this != READING
}

/**
 * The Quran tab: the mode chooser is the first screen.
 *
 * A deep link that names a surah or a page is the capture hook the emulator checks use, so it
 * opens straight into the audio reader or the written page. Everything a person does starts here.
 */
@Composable
fun QuranScreen(initialSurah: Int? = null, initialAyah: Int? = null, initialPage: Int? = null) {
    // A deep link is the capture hook: it opens the audio reader with the text, as the emulator
    // pictures have always shown. Only the in-app audio-only mode starts with the text hidden.
    val fromLink = initialSurah != null || initialPage != null
    var mode by remember {
        mutableStateOf<QuranMode?>(if (fromLink) QuranMode.AUDIO_ONLY else null)
    }
    var reciterId by remember { mutableStateOf("alafasy") }
    var pickingReciter by remember { mutableStateOf(false) }
    var openSurah by remember(initialSurah) { mutableStateOf(initialSurah) }
    var pageOpen by remember(initialPage) { mutableStateOf(initialPage) }
    var askingPage by remember { mutableStateOf(false) }

    val chosen = mode
    if (chosen == null) {
        QuranModeChooser(
            onPick = { picked ->
                mode = picked
                // Only the audio mode asks for a reciter before anything else; reading has no reciter.
                pickingReciter = picked == QuranMode.AUDIO_ONLY
            },
        )
        return
    }
    if (chosen == QuranMode.KIDS) {
        KidsModeNotice(onBack = { mode = null })
        return
    }
    if (pickingReciter) {
        ReciterPickerScreen(
            selectedId = reciterId,
            onSelect = { picked -> reciterId = picked; pickingReciter = false },
            onBack = {
                // Backing out before anything is open returns to the chooser, so a mode is never
                // entered half way.
                if (openSurah == null && pageOpen == null) mode = null else pickingReciter = false
            },
        )
        return
    }
    val page = pageOpen
    if (page != null) {
        MushafPageScreen(
            initialPage = page,
            reciterId = reciterId,
            audio = chosen.hasAudio,
            onBack = { pageOpen = null },
        )
        return
    }
    val reading = openSurah
    if (reading != null) {
        QuranReaderScreen(
            surahNumber = reading,
            reciterId = reciterId,
            startAyah = initialAyah,
            audio = chosen.hasAudio,
            // Audio-only opens with the text out of the way; reading and the capture deep link show it.
            textVisible = fromLink || chosen != QuranMode.AUDIO_ONLY,
            onPickReciter = { pickingReciter = true },
            onBack = { openSurah = null },
        )
        return
    }
    QuranSurahIndex(
        onOpenSurah = { openSurah = it },
        onOpenPage = { pageOpen = it },
        onAskPage = { askingPage = true },
        onBackToModes = { mode = null },
    )
    if (askingPage) {
        PagePickerDialog(
            onDismiss = { askingPage = false },
            onOpen = { number -> askingPage = false; pageOpen = number },
        )
    }
}

@Composable
private fun QuranModeChooser(onPick: (QuranMode) -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("screen_quran")) {
        Text(
            text = "القرآن الكريم",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
        )
        Text(
            text = "اختر الوضع أولًا",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        QuranMode.entries.forEach { entry ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clickable { onPick(entry) }
                    .testTag(
                        when (entry) {
                            QuranMode.READING -> "mode_reading"
                            QuranMode.KIDS -> "mode_kids"
                            QuranMode.AUDIO_ONLY -> "mode_audio_only"
                        },
                    ),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        text = entry.labelAr,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = entry.descriptionAr,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (entry == QuranMode.KIDS) {
                        Text(
                            text = "قيد البناء",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("mode_kids_pending"),
                        )
                    }
                }
            }
        }
    }
}

/** Kids mode is not built. This screen says what it will be and carries no controls that pretend. */
@Composable
private fun KidsModeNotice(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("screen_kids_notice")) {
        TextButton(onClick = onBack, modifier = Modifier.testTag("kids_notice_back")) { Text("رجوع") }
        Text(
            text = "وضع الأطفال",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        Text(
            text = "هذا الوضع لم يُبنَ بعد. سيكون صوتًا وصورة معًا للصغار: تكرار الآية، والتلقين بعد القارئ، " +
                "وصورة المصحف مع تظليل ما يُقرأ.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "لا شيء يعمل هنا الآن، ولذلك لا أزرار.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

/**
 * The khatma screen: what he has read, where he stopped, and three ways to pick what to read - the
 * surah list, the 30 juz, or a page number.
 *
 * The surah text comes from the Tanzil text that ships in the APK. Progress is the pages he has
 * actually opened, kept on the device, so it is a count and not an estimate.
 */
@Composable
private fun QuranSurahIndex(
    onOpenSurah: (Int) -> Unit,
    onOpenPage: (Int) -> Unit,
    onAskPage: () -> Unit,
    onBackToModes: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: QuranViewModel = viewModel(
        factory = QuranViewModel.Factory(BundledQuranRepository(context)),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val progress = remember { ReadingProgressStore(context) }
    val pages = remember { MushafAssets.pages(context) }
    val juzs = remember { MushafAssets.juzs(context) }
    var showJuz by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf(progress.lastPosition()) }
    var visited by remember { mutableStateOf(progress.visitedPages()) }
    var marks by remember { mutableStateOf(progress.bookmarks()) }
    // Coming back from a surah or a page has to show the new position, so the stored values are
    // re-read whenever this screen is composed again.
    LaunchedEffect(Unit) {
        last = progress.lastPosition()
        visited = progress.visitedPages()
        marks = progress.bookmarks()
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("screen_quran_index")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBackToModes, modifier = Modifier.testTag("index_back_to_modes")) {
                Text("الأوضاع")
            }
            TextButton(onClick = onAskPage, modifier = Modifier.testTag("open_mushaf_page")) {
                Text("المصحف بالصفحات")
            }
        }

        val ready = state as? QuranUiState.Ready
        last?.let { position ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clickable { onOpenSurah(position.surah) }
                    .testTag("continue_reading"),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        text = "متابعة القراءة",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    val name = ready?.surahs?.firstOrNull { it.number == position.surah }?.nameAr
                        ?: "سورة ${position.surah}"
                    Text(
                        text = "$name · آية ${arabicIndic(position.ayah)} · صفحة ${arabicIndic(position.page)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(
            text = "تقدمك: ${arabicIndic(visited.size)} من ${arabicIndic(pages.pageCount)} صفحة",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(vertical = 8.dp).testTag("reading_progress"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !showJuz,
                onClick = { showJuz = false },
                label = { Text("سور") },
                modifier = Modifier.testTag("index_suras"),
            )
            FilterChip(
                selected = showJuz,
                onClick = { showJuz = true },
                label = { Text("أجزاء") },
                modifier = Modifier.testTag("index_juzs"),
            )
        }

        if (showJuz) {
            LazyColumn(modifier = Modifier.testTag("juz_list")) {
                items((1..juzs.count).toList(), key = { it }) { juz ->
                    val (surah, ayah) = juzs.startOf(juz)
                    val page = pages.pageOf(surah, ayah)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPage(page) }
                            .padding(vertical = 12.dp)
                            .testTag("juz_$juz"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "الجزء ${arabicIndic(juz)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "صفحة ${arabicIndic(page)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        } else {
            when (val current = state) {
                is QuranUiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.padding(24.dp))
                }

                is QuranUiState.Failed -> {
                    Text(
                        text = current.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(24.dp),
                    )
                }

                is QuranUiState.Ready -> {
                    Text(
                        text = "المصحف — ${current.surahs.size} سورة",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                    LazyColumn(modifier = Modifier.testTag("surah_list")) {
                        items(current.surahs, key = { it.number }) { surah ->
                            SurahRow(surah, onClick = { onOpenSurah(surah.number) })
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }

        if (marks.isNotEmpty()) {
            Text(
                text = "العلامات: " + marks.sorted().joinToString(" · ") { "صفحة ${arabicIndic(it)}" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp).testTag("bookmarks_line"),
            )
        }
    }
}

/** Page number entry for the written mushaf. Arabic-Indic digits are accepted and understood. */
@Composable
private fun PagePickerDialog(onDismiss: () -> Unit, onOpen: (Int) -> Unit) {
    var text by remember { mutableStateOf("") }
    val number = pageNumber(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("افتح صفحة") },
        text = {
            Column {
                Text(
                    text = "من ١ إلى ٦٠٤",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { entered -> text = pageDigits(entered) },
                    singleLine = true,
                    modifier = Modifier.testTag("page_picker_field"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { number?.let(onOpen) },
                enabled = number != null,
                modifier = Modifier.testTag("page_picker_open"),
            ) {
                Text("افتح")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("page_picker_cancel")) {
                Text("إلغاء")
            }
        },
    )
}

/** Digits only, and Arabic-Indic digits become Latin ones so the number can be read as an Int. */
internal fun pageDigits(text: String): String = text.map { ch ->
    when (ch) {
        in '٠'..'٩' -> '0' + (ch - '٠')
        in '۰'..'۹' -> '0' + (ch - '۰')
        else -> ch
    }
}.filter { it in '0'..'9' }.take(3).joinToString("")

/** The page a typed number names, or null when it names none of the 604 pages. */
internal fun pageNumber(text: String): Int? = pageDigits(text).toIntOrNull()?.takeIf { it in 1..604 }

@Composable
private fun SurahRow(surah: Surah, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag("surah_${surah.number}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = surah.nameAr,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "${surah.ayahCount} آية · ${if (surah.revelationType == "Meccan") "مكية" else "مدنية"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = surah.number.toString(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
        )
    }
}
