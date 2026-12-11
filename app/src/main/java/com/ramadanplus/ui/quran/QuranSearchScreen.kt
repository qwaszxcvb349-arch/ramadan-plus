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
import com.ramadanplus.core.quran.Ayah
import com.ramadanplus.core.quran.QuranRepository

/**
 * Searching inside the mushaf itself: the text he types is matched against the Tanzil ayahs that
 * ship in the APK, so it works with no network and no account.
 *
 * The matching and the Arabic normalisation are the repository's, which is where the basmala rule
 * lives. What this screen owns is the part a person sees: the result count, the surah and ayah of
 * each hit, and one tap to open the reader there.
 */
@Composable
fun QuranSearchScreen(
    repository: QuranRepository,
    onOpen: (surah: Int, ayah: Int) -> Unit,
    onShare: (surah: Int, ayah: Int) -> Unit = { _, _ -> },
    onBack: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Ayah>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    val surahNames = remember { repository.surahs().associate { it.number to it.nameAr } }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("screen_quran_search")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("search_back")) { Text("رجوع") }
            Text(
                text = "البحث في المصحف",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = { typed ->
                query = typed
                val trimmed = typed.trim()
                // A one-letter query matches most of the mushaf and is not a search. Two letters is
                // where the answer becomes useful, and the screen says so rather than listing 6236.
                searched = trimmed.length >= MIN_QUERY
                results = if (searched) repository.search(trimmed, SEARCH_LIMIT) else emptyList()
            },
            singleLine = true,
            label = { Text("كلمة أو جزء من آية") },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("quran_search_field"),
        )
        Text(
            text = QuranSearchText.summary(query, results.size, searched),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp).testTag("quran_search_summary"),
        )
        LazyColumn(modifier = Modifier.weight(1f).testTag("quran_search_results")) {
            items(results, key = { "${it.surah}:${it.number}" }) { ayah ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(ayah.surah, ayah.number) }
                        .padding(vertical = 10.dp)
                        .testTag("quran_search_hit_${ayah.surah}_${ayah.number}"),
                ) {
                    Text(
                        text = QuranSearchText.place(surahNames[ayah.surah], ayah.surah, ayah.number),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = ayah.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    TextButton(
                        onClick = { onShare(ayah.surah, ayah.number) },
                        modifier = Modifier.testTag("quran_search_share_${ayah.surah}_${ayah.number}"),
                    ) {
                        Text("مشاركة الآية")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

/** Every word this screen says about a search, in one place, so a JVM test can read it. */
object QuranSearchText {

    const val HINT_SHORT = "اكتب حرفين على الأقل للبحث في المصحف."
    const val NOTHING_FOUND = "لا آية بهذه الكلمات. جرّب كلمة واحدة من الآية."
    const val PLACE_UNKNOWN = "سورة"

    fun summary(query: String, count: Int, searched: Boolean): String = when {
        query.trim().length < 2 -> HINT_SHORT
        !searched -> HINT_SHORT
        count == 0 -> NOTHING_FOUND
        else -> "النتائج: ${ArabicText.digits(count)}"
    }

    /** "سورة البقرة · آية ٢٥٥" - the surah's own name, and Arabic-Indic digits for the number. */
    fun place(surahName: String?, surah: Int, ayah: Int): String {
        val name = surahName?.takeIf { it.isNotBlank() } ?: "$PLACE_UNKNOWN ${ArabicText.digits(surah)}"
        return "$name · آية ${ArabicText.digits(ayah)}"
    }
}

internal const val MIN_QUERY = 2
internal const val SEARCH_LIMIT = 50
