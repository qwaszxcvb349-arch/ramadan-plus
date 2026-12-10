package com.ramadanplus.ui.quran

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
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
import com.ramadanplus.core.quran.Surah

/**
 * The real surah index, read from the Tanzil text that ships in the APK. No placeholder rows:
 * if the text is missing the screen says so.
 */
@Composable
fun QuranScreen(initialSurah: Int? = null, initialAyah: Int? = null, initialPage: Int? = null) {
    // Opening straight into a surah is what the recitation screen needs; the list is the default.
    var openSurah by remember(initialSurah) { mutableStateOf(initialSurah) }
    var reciterId by remember { mutableStateOf("alafasy") }
    var pickingReciter by remember { mutableStateOf(false) }
    val reading = openSurah
    var pageOpen by remember(initialPage) { mutableStateOf(initialPage) }
    val page = pageOpen
    if (page != null && openSurah == null) {
        MushafPageScreen(
            initialPage = page,
            reciterId = reciterId,
            onBack = { pageOpen = null },
        )
        return
    }
    if (pickingReciter) {
        ReciterPickerScreen(
            selectedId = reciterId,
            onSelect = { picked -> reciterId = picked; pickingReciter = false },
            onBack = { pickingReciter = false },
        )
        return
    }
    if (reading != null) {
        QuranReaderScreen(
            surahNumber = reading,
            reciterId = reciterId,
            startAyah = initialAyah,
            onPickReciter = { pickingReciter = true },
            onBack = { openSurah = null },
        )
        return
    }
    val context = LocalContext.current
    val viewModel: QuranViewModel = viewModel(
        factory = QuranViewModel.Factory(BundledQuranRepository(context)),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("screen_quran"),
    ) {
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
                        SurahRow(surah, onClick = { openSurah = surah.number })
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}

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
