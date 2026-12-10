package com.ramadanplus.ui.quran

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.quran.Ayah
import com.ramadanplus.core.quran.AyahNavigation
import com.ramadanplus.core.quran.BundledQuranRepository
import com.ramadanplus.core.quran.Surah
import com.ramadanplus.core.quran.SurahLayout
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

/** Shown when the ayah file cannot be fetched or played, so a tap never fails silently. */
private const val PlaybackFailed = "تعذر تشغيل التلاوة. تحقق من الاتصال بالإنترنت ثم أعد المحاولة."

/**
 * Playback is logged because a screenshot cannot tell a silent emulator from a broken player, and
 * because the CI run reads these lines next to the system's own player log.
 */
internal const val PlaybackLogTag = "RamadanPlayback"

/**
 * Learning mode: real, selectable Tanzil text laid out as one continuous page, with the Basmala on
 * its own line above it, and a playback bar underneath.
 *
 * Reading never needs the network: the text is bundled. Only playback does, and it degrades to
 * ayah-level marking when a reciter publishes no word timings.
 */
@Composable
fun QuranReaderScreen(
    surahNumber: Int,
    reciterId: String = "alafasy",
    startAyah: Int? = null,
    onPickReciter: () -> Unit = {},
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { BundledQuranRepository(context) }
    val source = remember { NetworkRecitationSource() }
    val player = remember { AyahPlayer() }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val surah: Surah? = remember(surahNumber) { repository.surahs().firstOrNull { it.number == surahNumber } }
    val ayahs: List<Ayah> = remember(surahNumber) { repository.ayahs(surahNumber) }
    // The Basmala is shown once, as its own centred line, and never inside the flowing text.
    val canonicalBasmala: String = remember { repository.ayah(1, 1)?.text.orEmpty() }
    val basmala: String? = remember(surahNumber, ayahs) {
        SurahLayout.headerBasmala(surahNumber, ayahs, canonicalBasmala)
    }
    val flowAyahs: List<Ayah> = remember(surahNumber, ayahs) {
        SurahLayout.flowAyahs(surahNumber, ayahs, canonicalBasmala)
    }
    val reciter: Reciter = remember(reciterId) { ReciterCatalogue.byId(reciterId) ?: ReciterCatalogue.usable.first() }

    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var playingAyah by remember { mutableStateOf<Ayah?>(null) }
    var timings by remember { mutableStateOf<List<WordTiming>>(emptyList()) }
    var currentWord by remember { mutableStateOf<Int?>(null) }
    var repeatCount by remember { mutableStateOf(1) }
    var notice by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableStateOf(0) }
    var durationMs by remember { mutableStateOf(0) }
    // These are Compose state, not reads of the player: the bar has to redraw when they change.
    var playing by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { player.release() } }

    // Follows the recording while an ayah is selected: position, the word being recited, and
    // whether it is actually sounding. Runs even before playback starts, so a tap shows the
    // selected ayah and a failed load is reported instead of silently doing nothing.
    LaunchedEffect(playingAyah) {
        while (playingAyah != null) {
            playing = player.isPlaying
            paused = player.isPaused
            positionMs = player.positionMs()
            if (player.durationMs > 0) durationMs = player.durationMs
            currentWord = timings.firstOrNull { positionMs in it.startMs..it.endMs }?.wordIndex
            delay(80)
        }
        playing = false
        paused = false
        currentWord = null
    }

    fun playAyah(ayah: Ayah) {
        if (playingAyah?.number == ayah.number && (loading || playing || paused)) {
            // Tapping the ayah already sounding must not restart it: every restart tears down the
            // player and resets the position, which is how a bar ends up stuck at a stale time.
            Log.i(PlaybackLogTag, "ignored duplicate start of ayah ${ayah.number}")
            return
        }
        Log.i(PlaybackLogTag, "start requested: surah $surahNumber ayah ${ayah.number} reciter ${reciter.id}")
        scope.launch {
            error = null
            notice = null
            paused = false
            playing = false
            loading = true
            positionMs = 0
            durationMs = 0
            timings = emptyList()
            currentWord = null
            playingAyah = ayah
            try {
                val audio: AyahAudio = withContext(Dispatchers.IO) { source.load(reciter, surahNumber, ayah.number) }
                timings = audio.wordTimings
                player.play(
                    url = audio.url,
                    repeats = repeatCount,
                    onPrepared = {
                        durationMs = player.durationMs
                        playing = true
                        loading = false
                    },
                    onFinished = {
                        Log.i(PlaybackLogTag, "finished ayah ${ayah.number}")
                        playing = false
                        paused = false
                        loading = false
                        playingAyah = null
                    },
                    onFailed = {
                        Log.w(PlaybackLogTag, "player failed for ayah ${ayah.number}")
                        playing = false
                        paused = false
                        loading = false
                        error = PlaybackFailed
                    },
                )
                if (audio.wordTimings.isEmpty() && reciter.hasWordTimings) {
                    notice = "تعذر جلب توقيت الكلمات، التظليل الآن على مستوى الآية."
                }
            } catch (failure: Exception) {
                Log.w(PlaybackLogTag, "could not load ayah ${ayah.number}: ${failure.message}")
                loading = false
                error = PlaybackFailed
            }
        }
    }

    // Opening a specific ayah (deep link) starts it once the screen is up, and only once: if this
    // composable is re-created the ayah must not restart underneath the reader.
    var startedFromLink by remember { mutableStateOf(false) }
    LaunchedEffect(surahNumber, startAyah) {
        val wanted = startAyah ?: return@LaunchedEffect
        if (startedFromLink) {
            Log.i(PlaybackLogTag, "deep link start ignored, already started")
            return@LaunchedEffect
        }
        startedFromLink = true
        flowAyahs.firstOrNull { it.number == wanted }?.let { playAyah(it) }
    }

    fun seekTo(fraction: Float) {
        val current = playingAyah ?: return
        if (durationMs <= 0) return
        val target = fractionToMillis(fraction, durationMs)
        when (val decision = AyahNavigation.resolveSeek(flowAyahs, current, target, durationMs)) {
            is AyahNavigation.Seek.Within -> {
                player.seekTo(decision.positionMs)
                positionMs = decision.positionMs
            }
            is AyahNavigation.Seek.MoveTo -> playAyah(decision.ayah)
            AyahNavigation.Seek.End -> {
                player.stop()
                playingAyah = null
                playing = false
                paused = false
                positionMs = 0
                durationMs = 0
            }
        }
    }

    fun stopPlayback() {
        player.stop()
        playingAyah = null
        playing = false
        paused = false
        loading = false
        positionMs = 0
        durationMs = 0
        currentWord = null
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
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable(onClick = onPickReciter).testTag("reader_reciter"),
            ) {
                Text(
                    text = surah?.nameAr ?: "سورة $surahNumber",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = listOfNotNull("وضع التعلم", reciter.nameArabic, reciter.countryArabic).joinToString(" · "),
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("playback_error"),
            )
        }

        basmala?.let { text ->
            Text(
                text = "\uFD3F $text \uFD3E",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).testTag("basmala_header"),
            )
        }

        // Learning mode: the ayahs flow as one continuous block of running text, each ending in
        // its own number, and each still tappable to play it. The bar below takes its own space,
        // so the last ayah can always scroll clear of it.
        val flow = remember(flowAyahs, playingAyah?.number, currentWord) {
            buildAyahFlow(flowAyahs, playingAyah?.number, currentWord)
        }
        Text(
            text = flow.text,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 24.sp, lineHeight = 48.sp),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Justify,
            onTextLayout = { layout = it },
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)
                .pointerInput(flow, flowAyahs) {
                    detectTapGestures { position ->
                        val offset = layout?.getOffsetForPosition(position) ?: return@detectTapGestures
                        flow.ayahAt(offset)?.let { playAyah(it) }
                    }
                }
                .testTag("ayah_flow"),
        )

        PlaybackBar(
            surahName = surah?.nameAr ?: "سورة $surahNumber",
            ayahNumber = playingAyah?.number,
            positionMs = positionMs,
            durationMs = durationMs,
            isPlaying = playing,
            isPaused = paused,
            loading = loading,
            onSeek = { fraction -> seekTo(fraction) },
            onPlayPause = {
                when {
                    playing -> {
                        player.pause()
                        playing = false
                        paused = true
                    }
                    paused -> {
                        player.resume()
                        playing = true
                        paused = false
                    }
                    // Nothing selected yet: start from the first ayah of the surah.
                    else -> flowAyahs.firstOrNull()?.let { playAyah(it) }
                }
            },
            onStop = { stopPlayback() },
            onPrevious = {
                val current = playingAyah
                if (current == null) {
                    flowAyahs.firstOrNull()?.let { playAyah(it) }
                } else {
                    AyahNavigation.previous(flowAyahs, current)?.let { playAyah(it) }
                }
            },
            onNext = {
                val current = playingAyah
                if (current == null) {
                    flowAyahs.firstOrNull()?.let { playAyah(it) }
                } else {
                    AyahNavigation.next(flowAyahs, current)?.let { playAyah(it) }
                }
            },
        )
    }
}

/** One continuous run of ayahs, with the offset range each ayah occupies. */
internal data class AyahFlow(
    val text: AnnotatedString,
    val ranges: List<Triple<Int, Int, Ayah>>,
) {
    /**
     * The ayah a tap at [offset] belongs to. The offset can land past the end of the text (a tap
     * in the empty space under the last line), and it can land on the separator after an ayah, so
     * this takes the last ayah that starts at or before the tap rather than a strict range test:
     * a tap under the text used to resolve to nothing and the tap was silently dropped.
     */
    fun ayahAt(offset: Int): Ayah? = ranges.lastOrNull { offset >= it.first }?.third
}

/** Arabic-Indic digits, so an ayah number reads as a number in the mushaf rather than a Latin one. */
internal fun arabicIndic(number: Int): String = number.toString().map { digit ->
    "٠١٢٣٤٥٦٧٨٩"[digit - '0']
}.joinToString("")

/**
 * Lays the ayahs out as one continuous text, each followed by its number in ornate brackets.
 * The number is styled differently so it cannot be mistaken for part of the verse.
 */
internal fun buildAyahFlow(
    ayahs: List<Ayah>,
    playingAyah: Int?,
    currentWord: Int?,
): AyahFlow {
    val builder = AnnotatedString.Builder()
    val ranges = mutableListOf<Triple<Int, Int, Ayah>>()
    ayahs.forEachIndexed { index, ayah ->
        val start = builder.length
        builder.append(ayah.text)
        builder.append(" ")
        builder.pushStyle(SpanStyle(color = Color(0xFF8A6D1F), fontWeight = FontWeight.Bold))
        builder.append("\u06DD" + arabicIndic(ayah.number))
        builder.pop()
        builder.append(if (index == ayahs.lastIndex) "" else " ")
        val end = builder.length
        ranges += Triple(start, end, ayah)
        if (playingAyah == ayah.number) {
            builder.addStyle(SpanStyle(background = AyahHighlight), start, end)
            val word = currentWord
            if (word != null) {
                val words = ayah.text.split(" ")
                if (word in words.indices) {
                    var wordStart = start
                    for (i in 0 until word) wordStart += words[i].length + 1
                    val wordEnd = (wordStart + words[word].length).coerceAtMost(start + ayah.text.length)
                    builder.addStyle(SpanStyle(background = WordHighlight, fontWeight = FontWeight.SemiBold), wordStart, wordEnd)
                }
            }
        }
    }
    return AyahFlow(builder.toAnnotatedString(), ranges)
}

/**
 * Plays one ayah file, optionally repeating it, and can seek, pause and resume inside it.
 * Repetition re-plays the same file rather than fetching the surah again.
 */
private class AyahPlayer {
    private var player: MediaPlayer? = null
    var isPlaying: Boolean = false
        private set
    var isPaused: Boolean = false
        private set
    var durationMs: Int = 0
        private set

    fun play(
        url: String,
        repeats: Int,
        onPrepared: () -> Unit,
        onFinished: () -> Unit,
        onFailed: () -> Unit,
    ) {
        Log.i(PlaybackLogTag, "play($url) repeats=$repeats")
        release()
        start(url, (repeats - 1).coerceAtLeast(0), onPrepared, onFinished, onFailed)
    }

    private fun start(
        url: String,
        repeatsLeft: Int,
        onPrepared: () -> Unit,
        onFinished: () -> Unit,
        onFailed: () -> Unit,
    ) {
        val media = MediaPlayer()
        player = media
        media.setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build(),
        )
        media.setOnPreparedListener {
            durationMs = it.duration
            Log.i(PlaybackLogTag, "prepared: duration=${it.duration}ms")
            it.start()
            isPlaying = true
            isPaused = false
            onPrepared()
        }
        media.setOnCompletionListener {
            Log.i(PlaybackLogTag, "completion, repeatsLeft=$repeatsLeft")
            if (repeatsLeft > 0) start(url, repeatsLeft - 1, onPrepared, onFinished, onFailed) else {
                isPlaying = false
                isPaused = false
                onFinished()
            }
        }
        media.setOnErrorListener { _, what, extra ->
            Log.w(PlaybackLogTag, "MediaPlayer error what=$what extra=$extra url=$url")
            isPlaying = false
            isPaused = false
            onFailed()
            true
        }
        try {
            media.setDataSource(url)
            media.prepareAsync()
        } catch (failure: Exception) {
            isPlaying = false
            isPaused = false
            onFailed()
        }
    }

    fun pause() {
        val media = player ?: return
        if (isPlaying) {
            media.pause()
            isPlaying = false
            isPaused = true
        }
    }

    fun resume() {
        val media = player ?: return
        if (isPaused) {
            media.start()
            isPlaying = true
            isPaused = false
        }
    }

    fun seekTo(positionMs: Int) {
        val media = player ?: return
        try {
            media.seekTo(positionMs.coerceAtLeast(0))
        } catch (failure: IllegalStateException) {
            // not prepared yet; the drag is dropped rather than crashing the reader
        }
    }

    fun positionMs(): Int = try {
        if (isPlaying || isPaused) player?.currentPosition ?: 0 else 0
    } catch (failure: IllegalStateException) {
        0
    }

    fun stop() {
        release()
    }

    fun release() {
        Log.i(PlaybackLogTag, "release", Throwable("release requested from here"))
        try {
            player?.release()
        } catch (failure: Exception) {
            // already released
        }
        player = null
        isPlaying = false
        isPaused = false
        durationMs = 0
    }
}
