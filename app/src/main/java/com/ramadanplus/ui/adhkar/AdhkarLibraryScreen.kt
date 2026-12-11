package com.ramadanplus.ui.adhkar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space

/** The browsable Ramadan duas, authenticated hadith, tasbih counter and saved records. */
@Composable
fun AdhkarLibraryScreen(section: AdhkarLibrarySection) {
    when (section) {
        AdhkarLibrarySection.Duas -> DuasScreen()
        AdhkarLibrarySection.Hadith -> HadithScreen()
        AdhkarLibrarySection.Tasbih -> TasbihScreen()
        AdhkarLibrarySection.Favorites -> FavoritesScreen()
    }
}

enum class AdhkarLibrarySection(val label: String) {
    Duas("أدعية رمضان"),
    Hadith("أحاديث موثقة"),
    Tasbih("السبحة"),
    Favorites("المفضلة"),
}

@Composable
fun AdhkarFavoriteButton(id: String, favorites: Set<String>, onToggle: (String) -> Unit) {
    val selected = id in favorites
    IconButton(
        onClick = { onToggle(id) },
        modifier = Modifier.testTag("favorite_$id"),
    ) {
        Icon(
            imageVector = if (selected) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = if (selected) "إزالة من المفضلة" else "حفظ في المفضلة",
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DuasScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember(context) { AdhkarFavoritesStore(context) }
    var favorites by remember(store) { mutableStateOf(store.load()) }
    Column(Modifier.fillMaxSize().testTag("ramadan_duas_screen")) {
        ScreenHeading(
            title = "أدعية رمضان",
            subtitle = "نصوص موثقة من القرآن والسنة، مع مصادرها",
            modifier = Modifier.padding(horizontal = Space.screen, vertical = Space.stack),
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Space.screen, vertical = Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            items(RamadanWorshipCatalog.duas, key = { it.id }) { dua ->
                RamadanCard(Modifier.fillMaxWidth().testTag("dua_${dua.id}")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionHeading(dua.title, Modifier.weight(1f))
                        AdhkarFavoriteButton(dua.id, favorites) { favorites = store.toggle(it) }
                    }
                    Text(dua.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start, modifier = Modifier.padding(top = Space.sm))
                    Text(dua.source, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.sm))
                    Text(dua.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Space.xs))
                }
            }
        }
    }
}

@Composable
private fun HadithScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember(context) { AdhkarFavoritesStore(context) }
    var favorites by remember(store) { mutableStateOf(store.load()) }
    Column(Modifier.fillMaxSize().testTag("hadith_screen")) {
        ScreenHeading(
            title = "أحاديث موثقة",
            subtitle = "المصدر ودرجة الحديث ظاهران مع كل نص",
            modifier = Modifier.padding(horizontal = Space.screen, vertical = Space.stack),
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Space.screen, vertical = Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            items(RamadanWorshipCatalog.hadiths, key = { it.id }) { hadith ->
                RamadanCard(Modifier.fillMaxWidth().testTag("hadith_${hadith.id}")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionHeading(hadith.title, Modifier.weight(1f))
                        AdhkarFavoriteButton(hadith.id, favorites) { favorites = store.toggle(it) }
                    }
                    Text(hadith.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start, modifier = Modifier.padding(top = Space.sm))
                    Text("الدرجة: ${hadith.grading}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Space.sm))
                    Text(hadith.source, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.xs))
                    Text(hadith.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Space.xs))
                }
            }
        }
    }
}

@Composable
private fun TasbihScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember(context) { TasbihStore(context) }
    var count by remember(store) { mutableStateOf(store.load()) }
    Column(
        modifier = Modifier.fillMaxSize().padding(Space.screen).testTag("tasbih_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.stack, Alignment.CenterVertically),
    ) {
        ScreenHeading(title = "السبحة الإلكترونية", subtitle = "عداد محفوظ على هذا الجهاز")
        Text(count.count.toArabicDigits(), style = MaterialTheme.typography.displayLarge, modifier = Modifier.testTag("tasbih_count"))
        Button(onClick = { count = count.increment().also(store::save) }, modifier = Modifier.fillMaxWidth().testTag("tasbih_increment")) {
            Text("سبّح")
        }
        Button(onClick = { count = count.reset().also(store::save) }, modifier = Modifier.fillMaxWidth().testTag("tasbih_reset")) {
            Text("إعادة العدّ")
        }
    }
}

@Composable
private fun FavoritesScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember(context) { AdhkarFavoritesStore(context) }
    var favorites by remember(store) { mutableStateOf(store.load()) }
    val worship = remember(context) { AdhkarRepository(context).items() }
    val entries = remember(favorites, worship) {
        buildList {
            worship.filter { "dhikr:${it.id}" in favorites }.forEach {
                add(FavoriteEntry("dhikr:${it.id}", it.title, it.text, "المصدر: ${it.reference}"))
            }
            RamadanWorshipCatalog.duas.filter { it.id in favorites }.forEach {
                add(FavoriteEntry(it.id, it.title, it.text, it.source))
            }
            RamadanWorshipCatalog.hadiths.filter { it.id in favorites }.forEach {
                add(FavoriteEntry(it.id, it.title, it.text, "${it.source}، ${it.grading}"))
            }
        }
    }
    Column(Modifier.fillMaxSize().testTag("favorites_screen")) {
        ScreenHeading(
            title = "المفضلة",
            subtitle = "العناصر المحفوظة على هذا الجهاز",
            modifier = Modifier.padding(horizontal = Space.screen, vertical = Space.stack),
        )
        if (entries.isEmpty()) {
            Text("لم تحفظ أي عنصر بعد.", modifier = Modifier.padding(horizontal = Space.screen, vertical = Space.stack))
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Space.screen, vertical = Space.sm),
                verticalArrangement = Arrangement.spacedBy(Space.stack),
            ) {
                items(entries, key = { it.id }) { entry ->
                    RamadanCard(Modifier.fillMaxWidth().testTag("saved_${entry.id.replace(':', '_')}")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SectionHeading(entry.title, Modifier.weight(1f))
                            AdhkarFavoriteButton(entry.id, favorites) { favorites = store.toggle(it) }
                        }
                        Text(entry.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = Space.sm))
                        Text(entry.source, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.sm))
                    }
                }
            }
        }
    }
}

private data class FavoriteEntry(val id: String, val title: String, val text: String, val source: String)

private fun Long.toArabicDigits(): String = toString().map { char ->
    if (char in '0'..'9') ('٠'.code + (char - '0')).toChar() else char
}.joinToString("")
