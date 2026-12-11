package com.ramadanplus.ui.duas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space

/**
 * The Ramadan duas the app carries: the wording exactly as the book prints it, the occasion, and
 * the hadith reference under every one of them.
 *
 * The screen is the readable half of the corpus the assistant draws on. It is bundled, so it works
 * at iftar on a phone with no connection, and it holds only duas whose text was taken from a page
 * the app ships in `assets/duas/takhrij_source_pages.txt` - nothing here is composed by the app.
 *
 * [onBack] is optional, as on the assistant screen: when the shell wants a visible back control it
 * passes `navController::popBackStack`.
 */
@Composable
fun DuaScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val repository = remember(context) { DuaRepository(context) }
    val loaded = remember(repository) { runCatching { repository.items() } }
    var occasion by remember { mutableStateOf<DuaOccasion?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        if (onBack != null) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("duas_back")) {
                Text("رجوع")
            }
        }
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            ScreenHeading(
                title = "أدعية رمضان",
                subtitle = "من حصن المسلم، ومع كل دعاء تخريجه من كتب السنة.",
            )
        }
        HairlineRule(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

        when {
            loaded.isFailure -> Text(
                text = "تعذّر تحميل الأدعية من التطبيق.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp).testTag("duas_failed"),
            )

            else -> {
                val items = loaded.getOrDefault(emptyList())
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("screen_duas"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionHeading("المناسبات")
                            DuaOccasion.entries.chunked(3).forEach { row ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    androidx.compose.foundation.layout.Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        row.forEach { option ->
                                            FilterChip(
                                                selected = occasion == option,
                                                onClick = { occasion = if (occasion == option) null else option },
                                                label = { Text(option.titleAr) },
                                                modifier = Modifier.testTag("duas_chip_${option.key}"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val shown = occasion?.let { DuaCatalog.itemsFor(items, it) } ?: items
                    items(shown, key = { it.id }) { duaa -> DuaCard(duaa) }
                }
            }
        }
    }
}

@Composable
private fun DuaCard(duaa: Dua) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("dua_${duaa.id}")) {
        SectionHeading(duaa.title)
        Text(
            text = duaa.text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth().testTag("dua_text_${duaa.id}"),
        )
        if (duaa.note.isNotBlank()) {
            Text(
                text = duaa.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // The reference is not decoration: a duaa without one is a claim nobody can check.
        Text(
            text = "المصدر: ${duaa.reference}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().testTag("dua_reference_${duaa.id}"),
        )
    }
}
