package com.ramadanplus.ui.extras.voice

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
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
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.core.quran.Ayah
import com.ramadanplus.core.quran.BundledQuranRepository

/**
 * البحث الصوتي: say a surah, a verse, or a word, and read the answer from the mushaf.
 *
 * The recogniser is the phone's own, through `RecognizerIntent`: no API key, no paid service, and
 * nothing recorded or uploaded by this app - the intent hands the audio to whichever recogniser the
 * phone already has. When the phone has none, the screen says so instead of failing silently, and
 * the text field beside the microphone does the same search for anyone who would rather type.
 *
 * What to do with the recognised words - normalise, read a verse reference, or search - is
 * [VoiceSearchLogic], which is tested without a device.
 */
@Composable
fun VoiceSearchScreen(
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val quran = remember(context) { BundledQuranRepository(context) }
    val surahs = remember(quran) { quran.surahs().map { SurahName(it.number, it.nameAr) } }

    var heard by remember { mutableStateOf<String?>(null) }
    var typed by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<Ayah>>(emptyList()) }

    fun run(text: String) {
        when (val query = VoiceSearchLogic.parse(text, surahs)) {
            VoiceQuery.Empty -> {
                notice = VoiceSearchLogic.HINT_AR
                results = emptyList()
            }

            is VoiceQuery.Reference -> {
                notice = null
                results = if (query.ayah != null) {
                    listOfNotNull(quran.ayah(query.surah, query.ayah))
                } else {
                    quran.ayahs(query.surah)
                }
            }

            is VoiceQuery.Words -> {
                val found = quran.search(query.query, limit = 30)
                results = found
                notice = if (found.isEmpty()) VoiceSearchLogic.noResultsAr(query.spokenAr) else null
            }
        }
    }

    val recogniser = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val answers = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val first = answers?.firstOrNull()?.trim().orEmpty()
        if (first.isEmpty()) {
            notice = "لم أسمع شيئًا. أعد المحاولة أو اكتب ما تريد البحث عنه."
        } else {
            heard = first
            run(first)
        }
    }

    Column(modifier = Modifier.fillMaxSize().testTag("voice_screen")) {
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
                modifier = Modifier.testTag("voice_search_back"),
            ) { Text("رجوع") }

            ScreenHeading(
                title = "البحث الصوتي",
                subtitle = "قل اسم سورة أو كلمة من آية، ويُبحث في نص المصحف",
            )
            Text(
                text = VoiceSearchLogic.HINT_AR,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
                        putExtra(RecognizerIntent.EXTRA_PROMPT, VoiceSearchLogic.RECOGNIZER_PROMPT_AR)
                    }
                    try {
                        recogniser.launch(intent)
                    } catch (missing: ActivityNotFoundException) {
                        notice = "لا يوجد محرّك تعرّف على الكلام على هذا الجهاز. اكتب ما تريد بحثه في الحقل."
                    }
                },
                modifier = Modifier.testTag("voice_mic"),
            ) {
                Text("تكلّم")
            }
            androidx.compose.material3.OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text("أو اكتب") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("voice_typed"),
            )
            Button(
                onClick = { run(typed) },
                modifier = Modifier.testTag("voice_search_typed"),
            ) {
                Text("ابحث")
            }
            if (heard != null) {
                Text(
                    text = "سمعت: " + heard.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("voice_heard"),
                )
            }
            if (notice != null) {
                Text(
                    text = notice.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("voice_notice"),
                )
            }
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
            items(results, key = { it.surah * 1000 + it.number }) { ayah ->
                val surahName = surahs.firstOrNull { it.number == ayah.surah }?.nameAr ?: "سورة " + ArabicText.digits(ayah.surah)
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("voice_result")) {
                    SectionHeading(
                        text = surahName + " · الآية " + ArabicText.digits(ayah.number),
                    )
                    Text(
                        text = ayah.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = Space.xs),
                    )
                }
            }
        }
    }
}
