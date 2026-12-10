package com.ramadanplus.ui.quran

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.quran.Ayah
import com.ramadanplus.core.quran.BundledQuranRepository
import com.ramadanplus.core.quran.Surah
import com.ramadanplus.core.recitation.AyahAudio
import com.ramadanplus.core.recitation.NetworkRecitationSource
import com.ramadanplus.core.recitation.Reciter
import com.ramadanplus.core.recitation.ReciterCatalogue
import com.ramadanplus.core.recitation.WordTiming
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The colour the ayah being recited is marked with, and the word inside it when timings exist. */
private val AyahHighlight = Color(0x33C9A227)
private val WordHighlight = Color(0xFFFFE082)

/**
 * The Quran reader: real, selectable Tanzil text, one row per ayah.
 *
 * Tapping an ayah plays that ayah's file and marks the ayah. When the reciter publishes word
 * timings, the word being recited is marked inside the ayah; when it does not, the screen says so
 * and stays ayah-level. Nothing here depends on the network to read: text comes from the bundled
 * text, and only playback needs the audio source.
 */
@Composable
fun QuranReaderScreen(
    surahNumber: Int,
    reciterId: String = "alafasy",
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { BundledQuranRepository(context) }
    val source = remember { NetworkRecitationSource() }
    val player = remember { AyahPlayer() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val surah: Surah? = remember(surahNumber) { repository.surahs().firstOrNull { it.number == surahNumber } }
    val ayahs: List<Ayah> = remember(surahNumber) { repository.ayahs(surahNumber) }
    val reciter: Reciter = remember(reciterId) { ReciterCatalogue.byId(reciterId) ?: ReciterCatalogue.usable.first() }

    var playingAyah by remember { mutableStateOf<Int?>(null) }
    var timings by remember { mutableStateOf<List<WordTiming>>(emptyList()) }
    var currentWord by remember { mutableStateOf<Int?>(null) }
    var repeatCount by remember { mutableStateOf(1) }
    var notice by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    // Follows the recording while it plays; does nothing when the ayah has no word timings.
    LaunchedEffect(playingAyah, timings) {
        while (player.isPlaying) {
            val position = player.positionMs()
            currentWord = timings.firstOrNull { position in it.startMs..it.endMs }?.wordIndex
            delay(80)
        }
        currentWord = null
    }

    fun playAyah(ayah: Ayah) {
        scope.launch {
            notice = null
            val audio: AyahAudio = withContext(Dispatchers.IO) { source.load(reciter, surahNumber, ayah.number) }
            timings = audio.wordTimings
            playingAyah = ayah.number
            player.play(audio.url, repeats = repeatCount) { playingAyah = null }
            if (audio.wordTimings.isEmpty() && reciter.hasWordTimings) {
                notice = "تعذر جلب توقيت الكلمات، التظليل الآن على مستوى الآية."
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().testTag("screen_quran_reader")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = { player.release(); onBack() }, modifier = Modifier.testTag("reader_back")) {
                Text("رجوع")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = surah?.nameAr ?: "سورة $surahNumber",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "${reciter.nameArabic} · ${reciter.countryArabic}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AssistChip(
                modifier = Modifier.testTag("repeat_chip"),
                onClick = { repeatCount = if (repeatCount >= 5) 1 else repeatCount + 1 },
                label = { Text("تكرار $repeatCount") },
                colors = AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.primary),
            )
        }

        if (!reciter.hasWordTimings) {
            Text(
                text = "هذا القارئ لا ينشر توقيت الكلمات، لذا يُظلَّل الآية كاملة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("word_sync_note"),
            )
        }
        notice?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            items(ayahs, key = { it.number }) { ayah ->
                val isPlaying = playingAyah == ayah.number
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { playAyah(ayah) }
                        .background(if (isPlaying) AyahHighlight else Color.Transparent)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("ayah_${ayah.number}"),
                ) {
                    Text(
                        text = highlight(ayah.text, if (isPlaying) currentWord else null),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 26.sp, lineHeight = 44.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (isPlaying) "يُتلى الآن" else "اضغط للتلاوة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${surahNumber}:${ayah.number}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Marks one word of the ayah, or returns the plain text when there is no word to mark.
 * Word index 0 is the first space-separated word of the ayah as stored in the Tanzil text.
 */
internal fun highlight(text: String, wordIndex: Int?): AnnotatedString {
    if (wordIndex == null) return AnnotatedString(text)
    val words = text.split(" ")
    if (wordIndex < 0 || wordIndex >= words.size) return AnnotatedString(text)
    var start = 0
    for (i in 0 until wordIndex) start += words[i].length + 1
    val end = (start + words[wordIndex].length).coerceAtMost(text.length)
    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(background = WordHighlight, fontWeight = FontWeight.SemiBold), start, end)
    }
}

/**
 * Plays one ayah file, optionally repeating it. Repetition re-plays the same file rather than
 * fetching the surah again, which is what the repeat feature is for.
 */
private class AyahPlayer {
    private var player: MediaPlayer? = null
    var isPlaying: Boolean = false
        private set

    fun play(url: String, repeats: Int, onFinished: () -> Unit) {
        release()
        start(url, (repeats - 1).coerceAtLeast(0), onFinished)
    }

    private fun start(url: String, repeatsLeft: Int, onFinished: () -> Unit) {
        val media = MediaPlayer()
        player = media
        media.setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build(),
        )
        media.setOnPreparedListener { it.start(); isPlaying = true }
        media.setOnCompletionListener {
            if (repeatsLeft > 0) start(url, repeatsLeft - 1, onFinished) else {
                isPlaying = false
                onFinished()
            }
        }
        media.setOnErrorListener { _, _, _ ->
            isPlaying = false
            onFinished()
            true
        }
        try {
            media.setDataSource(url)
            media.prepareAsync()
        } catch (error: Exception) {
            isPlaying = false
            onFinished()
        }
    }

    fun positionMs(): Int = try {
        if (isPlaying) player?.currentPosition ?: 0 else 0
    } catch (error: IllegalStateException) {
        0
    }

    fun release() {
        try {
            player?.release()
        } catch (error: Exception) {
            // already released
        }
        player = null
        isPlaying = false
    }
}
