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
import com.ramadanplus.core.recitation.Reciter
import com.ramadanplus.core.recitation.ReciterCatalogue
import com.ramadanplus.core.recitation.ReciterSearch

/** The order countries are listed in; anything not named here follows, and no-country is last. */
private val CountryOrder = listOf("السعودية", "مصر", "اليمن", "الكويت", "سوريا", "إيران")

/**
 * The reciter picker: 44 reciters, Arabic names, searchable in Arabic, grouped by country.
 *
 * Country is shown only where a source grounds it. Where it is not grounded the row simply shows
 * the name - a missing label is honest, a guessed one is not.
 */
@Composable
fun ReciterPickerScreen(
    selectedId: String,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val results = remember(query) { ReciterSearch.filter(ReciterCatalogue.usable, query) }
    val groups = remember(results) { results.groupBy { it.countryArabic } }
    val orderedCountries: List<String> = CountryOrder.filter { groups.containsKey(it) } +
        groups.keys.filterNotNull().filter { it !in CountryOrder }.sorted()

    Column(modifier = Modifier.fillMaxSize().testTag("screen_reciter_picker")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("picker_back")) { Text("رجوع") }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("اختيار القارئ", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${results.size} من ${ReciterCatalogue.usable.size} قارئ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("", modifier = Modifier.padding(horizontal = 24.dp))
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("ابحث بالاسم العربي") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("reciter_search"),
        )

        // The reciter already chosen, at the top, so entering a mode is not a scroll through 44
        // rows to confirm what was already selected.
        val current = ReciterCatalogue.byId(selectedId)
        if (current != null && query.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(current.id) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("reciter_keep"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المختار حاليًا",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = current.nameArabic,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "متابعة",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            orderedCountries.forEach { country ->
                val inCountry = groups[country].orEmpty()
                if (inCountry.isEmpty()) return@forEach
                item(key = "header_$country") {
                    Text(
                        text = country,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
                items(inCountry, key = { it.id }) { reciter ->
                    ReciterRow(reciter, selected = reciter.id == selectedId, onClick = { onSelect(reciter.id) })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
            val ungrounded = groups[null].orEmpty()
            if (ungrounded.isNotEmpty()) {
                item(key = "header_none") {
                    Text(
                        text = "دول أخرى — لم يُتحقق منها بعد",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
                items(ungrounded, key = { it.id }) { reciter ->
                    ReciterRow(reciter, selected = reciter.id == selectedId, onClick = { onSelect(reciter.id) })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
private fun ReciterRow(reciter: Reciter, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("reciter_${reciter.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = reciter.nameArabic,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            )
            val details = buildList {
                reciter.countryArabic?.let { add(it) }
                if (reciter.hasWordTimings) add("تظليل الكلمات")
            }
            if (details.isNotEmpty()) {
                Text(
                    text = details.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (selected) {
            Text("✓", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}
