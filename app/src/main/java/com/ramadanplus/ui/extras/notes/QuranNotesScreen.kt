package com.ramadanplus.ui.extras.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.core.quran.BundledQuranRepository

/**
 * ملاحظات قرآنية شخصية: a note on an ayah, kept with the ayah it belongs to.
 *
 * The ayah's text under each note is read from the bundled mushaf, not stored with the note: a note
 * that carried a copy of the verse would be a second copy of Tanzil's text in the app, and the two
 * could drift. The reference is what is stored; the words are always the shipped ones.
 *
 * Everything here is on the device. No account, no server, nothing uploaded.
 */
@Composable
fun QuranNotesScreen(
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember(context) { QuranNotesStore(context) }
    val quran = remember(context) { BundledQuranRepository(context) }
    var notes by remember(store) { mutableStateOf(store.load()) }
    var surah by remember { mutableStateOf(1) }
    var ayahInput by remember { mutableStateOf("1") }
    var draft by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editingText by remember { mutableStateOf("") }

    val surahs = remember(quran) { quran.surahs() }
    val chosen = surahs.firstOrNull { it.number == surah }

    Column(modifier = Modifier.fillMaxSize().testTag("notes_screen")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Space.screen, end = Space.screen, top = Space.stack),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            // A screen reached from a list must not depend on the system back button: a device
            // with the gesture bar hidden leaves it with no way out.
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag("notes_back"),
            ) { Text("رجوع") }

            ScreenHeading(
                title = "ملاحظات قرآنية",
                subtitle = "محفوظة على جهازك مع الآية التي كتبتها عندها",
            )
            Text(
                text = if (notes.isEmpty()) "لا ملاحظات بعد." else ArabicText.digits(notes.size) + " ملاحظة محفوظة",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("notes_count"),
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = Space.screen,
                end = Space.screen,
                top = Space.stack,
                bottom = Space.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            item(key = "add") {
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("notes_add_card")) {
                    SectionHeading(text = "ملاحظة جديدة")
                    Text(
                        text = "اختر السورة، ثم اكتب رقم الآية والملاحظة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xs),
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(top = Space.sm),
                        horizontalArrangement = Arrangement.spacedBy(Space.chip),
                    ) {
                        items(surahs, key = { it.number }) { item ->
                            FilterChip(
                                selected = item.number == surah,
                                onClick = { surah = item.number },
                                label = { Text(item.nameAr) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = ayahInput,
                        // An Arabic keyboard types ٢٥٥, not 255. Both are accepted and both mean
                        // the same number; refusing the Arabic digits would have made the field
                        // look broken to the person this app is for.
                        onValueChange = { typed ->
                            ayahInput = typed.filter { character ->
                                character in '0'..'9' || character in '٠'..'٩' || character in '۰'..'۹'
                            }
                        },
                        label = { Text("رقم الآية") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().padding(top = Space.sm).testTag("notes_ayah_field"),
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("الملاحظة") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().padding(top = Space.sm).testTag("notes_text_field"),
                    )
                    Row(
                        modifier = Modifier.padding(top = Space.sm),
                        horizontalArrangement = Arrangement.spacedBy(Space.chip),
                    ) {
                        Button(
                            onClick = {
                                val ayahNumber = numberOf(ayahInput)
                                val target = chosen
                                if (target == null || ayahNumber == null || ayahNumber !in 1..target.ayahCount) {
                                    message = "رقم الآية غير موجود في " + (target?.nameAr ?: "السورة") + "."
                                } else {
                                    val before = notes.size
                                    notes = store.add(surah, ayahNumber, draft)
                                    message = if (notes.size > before) "حُفظت الملاحظة." else "اكتب نص الملاحظة أولًا."
                                    if (notes.size > before) draft = ""
                                }
                            },
                            modifier = Modifier.testTag("notes_save"),
                        ) {
                            Text("حفظ")
                        }
                        if (message != null) {
                            Text(
                                text = message.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("notes_message"),
                            )
                        }
                    }
                }
            }

            items(notes, key = { it.id }) { note ->
                val surahName = surahs.firstOrNull { it.number == note.surah }?.nameAr
                    ?: "سورة " + ArabicText.digits(note.surah)
                val ayah = quran.ayah(note.surah, note.ayah)
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("notes_item")) {
                    SectionHeading(
                        text = surahName + " · الآية " + ArabicText.digits(note.ayah),
                    )
                    if (ayah != null) {
                        Text(
                            text = ayah.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = Space.xs),
                        )
                    } else {
                        Text(
                            text = "الآية غير موجودة في النص المحفوظ.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = Space.xs),
                        )
                    }
                    HairlineRule(modifier = Modifier.padding(vertical = Space.sm))
                    if (editingId == note.id) {
                        OutlinedTextField(
                            value = editingText,
                            onValueChange = { editingText = it },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("notes_edit_field"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
                            Button(
                                onClick = {
                                    notes = store.edit(note.id, editingText)
                                    editingId = null
                                },
                                modifier = Modifier.testTag("notes_edit_save"),
                            ) {
                                Text("حفظ التعديل")
                            }
                            TextButton(onClick = { editingId = null }) { Text("إلغاء") }
                        }
                    } else {
                        Text(
                            text = note.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("notes_text"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
                            TextButton(
                                onClick = {
                                    editingId = note.id
                                    editingText = note.text
                                },
                                modifier = Modifier.testTag("notes_edit"),
                            ) {
                                Text("تعديل")
                            }
                            TextButton(
                                onClick = { notes = store.remove(note.id) },
                                modifier = Modifier.testTag("notes_delete"),
                            ) {
                                Text("حذف")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The ayah number a person typed, whichever digits their keyboard produced.
 *
 * Arabic-Indic (٠-٩), Extended Arabic-Indic (۰-۹) and Latin digits all mean the same number here.
 * A field that only understood Latin digits would reject the number a phone set to Arabic types.
 */
private fun numberOf(typed: String): Int? {
    val ascii = buildString(typed.length) {
        for (character in typed) {
            when {
                character in '0'..'9' -> append(character)
                character in '٠'..'٩' -> append('0' + (character - '٠'))
                character in '۰'..'۹' -> append('0' + (character - '۰'))
            }
        }
    }
    return ascii.toIntOrNull()
}
