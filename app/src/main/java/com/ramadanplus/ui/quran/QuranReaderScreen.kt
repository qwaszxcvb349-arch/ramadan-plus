package com.ramadanplus.ui.quran

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.ramadanplus.core.quran.MushafAssets
import com.ramadanplus.core.quran.Surah
import com.ramadanplus.core.quran.SurahLayout
import com.ramadanplus.core.recitation.Reciter
import com.ramadanplus.core.recitation.ReciterCatalogue
import com.ramadanplus.playback.PlaybackState
import com.ramadanplus.playback.QuranPlayback
import com.ramadanplus.playback.QuranPlaybackHolder
import com.ramadanplus.playback.QuranPlaybackService

/** The colour the ayah being recited is marked with, and the word inside it when timings exist. */
internal val AyahHighlight = Color(0x33C9A227)
private val WordHighlight = Color(0xFFFFE082)

/**
 * Learning mode: real, selectable Tanzil text laid out as one continuous page, with the Basmala on
 * its own line above it, and a playback bar underneath.
 *
 * Reading never needs the network: the text is bundled. Only playback does, and it degrades to
 * ayah-level marking when a reciter publishes no word timings.
 *
 * The player itself is not created here. It belongs to [QuranPlaybackHolder], which owns exactly one
 * for the app, because a player created inside a composable gets built again on recomposition and
 * the bar ends up reading a duration from a player that never finished preparing.
 */
@Composable
fun QuranReaderScreen(
    surahNumber: Int,
    reciterId: String = "alafasy",
    startAyah: Int? = null,
    // Reading mode is silent: no bar, no repeat control, no tap to play, and no reciter line.
    audio: Boolean = true,
    // Audio-only mode starts with the text out of the way. The switch stays on screen, so it is
    // one tap back rather than hidden for good.
    textVisible: Boolean = true,
    onPickReciter: () -> Unit = {},
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { BundledQuranRepository(context) }
    val playback = remember { QuranPlaybackHolder.playback }
    val state by playback.state.collectAsState()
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
    val reciter: Reciter = remember(reciterId) {
        ReciterCatalogue.byId(reciterId) ?: ReciterCatalogue.usable.first()
    }

    val progress = remember { ReadingProgressStore(context) }
    val pages = remember { MushafAssets.pages(context) }

    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var repeatCount by remember { mutableStateOf(1) }
    var speed by remember { mutableStateOf(1f) }
    var showText by remember { mutableStateOf(textVisible) }
    // Shuffle stays inside this surah, and the screen says so: a Quran app that jumps between
    // unrelated ayahs with no explanation reads as broken.
    var shuffle by remember { mutableStateOf(false) }
    val sleepRemaining by playback.sleepRemainingMs.collectAsState()

    // The recitation has to outlive the screen. A foreground service holds the process and puts
    // the controls in the notification while something is playing.
    LaunchedEffect(state.status) {
        when (state.status) {
            PlaybackState.Status.Loading,
            PlaybackState.Status.Playing,
            PlaybackState.Status.Paused -> QuranPlaybackService.start(context)
            else -> QuranPlaybackService.stop(context)
        }
    }
    // The follow switch lives up here so a tap or a play press can turn it back on.
    var followPlayback by remember { mutableStateOf(true) }
    var autoScrolling by remember { mutableStateOf(false) }
    val flow = remember(flowAyahs, state.ayah?.number, state.currentWord) {
        buildAyahFlow(flowAyahs, state.ayah?.number, state.currentWord).also { built ->
            // PROBE (QuranProbe): counts how often the whole surah is re-laid out. The recitation
            // writes state four times a second, so this line should not appear more than once per
            // recited word; if it appears in bursts the reader is paying a full text layout per tick.
            Log.d(
                "QuranProbe",
                "flowRebuild surah=$surahNumber ayah=${state.ayah?.number} word=${state.currentWord} " +
                    "ayahs=${flowAyahs.size} chars=${built.text.length}",
            )
        }
    }
    // The flow is rebuilt every time the recited word moves. Keying the tap detector on it tore the
    // detector down and built it again several times a second, so a tap that landed while it was
    // being replaced was dropped - a tap on an ayah sometimes did nothing. The detector is keyed on
    // the surah instead and reads the newest flow through this.
    val latestFlow by rememberUpdatedState(flow)

    // Where he stopped has to be his real place, not the top of the surah. With audio the recitation
    // says where he is; in reading mode the first ayah on screen does.
    LaunchedEffect(state.ayah?.number) {
        val ayah = state.ayah ?: return@LaunchedEffect
        val page = pages.pageOf(surahNumber, ayah.number)
        progress.savePosition(surahNumber, ayah.number, page)
        progress.markVisited(page)
    }
    LaunchedEffect(scrollState.value, layout, audio) {
        if (audio) return@LaunchedEffect
        val measured = layout ?: return@LaunchedEffect
        val line = measured.getLineForVerticalPosition(scrollState.value.toFloat() + 1f)
        val ayah = flow.ayahAt(measured.getLineStart(line)) ?: return@LaunchedEffect
        val page = pages.pageOf(surahNumber, ayah.number)
        progress.savePosition(surahNumber, ayah.number, page)
        progress.markVisited(page)
    }

    // Follow the recitation: when playback moves to another ayah, bring it into view - centred, and
    // only when it is not already on screen. A hand scroll switches the follow off until he taps an
    // ayah or starts playback, so the text never fights him while he reads.
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.isScrollInProgress }.collect { scrolling ->
            if (scrolling && !autoScrolling) followPlayback = false
        }
    }
    // The follow runs once per recited ayah, not once per rebuilt layout. The word highlight
    // rebuilds the flow several times a second, and each rebuild hands back a new TextLayoutResult;
    // keying the effect on that object restarted the scroll animation before it could arrive, so on
    // a long surah the text stopped following the recitation and the rest of the surah stayed below
    // the fold. The newest layout is read through rememberUpdatedState instead, and the key only
    // says whether a layout exists at all.
    val latestLayout by rememberUpdatedState(layout)
    LaunchedEffect(state.ayah?.number, layout != null) {
        val ayahNumber = state.ayah?.number ?: return@LaunchedEffect
        val measured = latestLayout ?: return@LaunchedEffect
        if (!followPlayback) {
            Log.d("QuranProbe", "followSkipped ayah=$ayahNumber reason=handScroll")
            return@LaunchedEffect
        }
        val start = flow.ranges.firstOrNull { it.third.number == ayahNumber }?.first ?: return@LaunchedEffect
        val line = measured.getLineForOffset(start)
        val top = measured.getLineTop(line)
        val bottom = measured.getLineBottom(line)
        val viewportTop = scrollState.value
        val viewportBottom = viewportTop + scrollState.viewportSize
        if (top >= viewportTop && bottom <= viewportBottom) {
            Log.d(
                "QuranProbe",
                "followSkipped ayah=$ayahNumber reason=onScreen top=$top bottom=$bottom " +
                    "viewport=$viewportTop..$viewportBottom",
            )
            return@LaunchedEffect
        }
        val centred = top - (scrollState.viewportSize - (bottom - top)) / 2f
        Log.d("QuranProbe", "follow ayah=$ayahNumber line=$line target=${centred.toInt()} of max=${scrollState.maxValue}")
        autoScrolling = true
        scrollState.animateScrollTo(centred.toInt().coerceAtLeast(0))
        autoScrolling = false
        Log.d("QuranProbe", "followArrived ayah=$ayahNumber at=${scrollState.value} of max=${scrollState.maxValue}")
    }
    // PROBE (QuranProbe): the decisive number. If scrollMax + viewport is at least the laid-out
    // height, every ayah of the surah is in the paragraph and reachable by scrolling, so a reader
    // that "cuts off" is a follow problem, not a truncated text. If it is short of it, the tail of
    // the surah was never laid out.
    LaunchedEffect(scrollState.maxValue, layout?.size?.height, layout?.lineCount) {
        val measured = layout ?: return@LaunchedEffect
        Log.i(
            "QuranProbe",
            "scrollRange surah=$surahNumber lines=${measured.lineCount} heightPx=${measured.size.height} " +
                "scrollMax=${scrollState.maxValue} viewport=${scrollState.viewportSize} " +
                "reachable=${scrollState.maxValue + scrollState.viewportSize >= measured.size.height} " +
                "overflowH=${measured.didOverflowHeight} overflowW=${measured.didOverflowWidth}",
        )
    }
    LaunchedEffect(repeatCount) { playback.repeatCount = repeatCount }
    LaunchedEffect(speed) { playback.speed = speed }

    fun playAyah(ayah: Ayah) {
        // A tap is him choosing what to listen to, so the text follows again.
        followPlayback = true
        playback.play(reciter, surahNumber, ayah)
    }

    // Keep going through the surah: when an ayah ends and its repeats are done, the next one
    // starts. This does not touch followPlayback - the recitation moving on is not him asking for
    // the text to follow, so a hand scroll still holds until he taps or presses play.
    fun playNext() {
        val current = playback.state.value.ayah
        if (current == null) {
            flowAyahs.firstOrNull()?.let { playAyah(it) }
        } else {
            AyahNavigation.next(flowAyahs, current)?.let { playAyah(it) }
        }
    }

    fun playPrevious() {
        val current = playback.state.value.ayah
        if (current == null) {
            flowAyahs.firstOrNull()?.let { playAyah(it) }
        } else {
            AyahNavigation.previous(flowAyahs, current)?.let { playAyah(it) }
        }
    }

    // The player is one object for the whole app, so a screen that leaves has to take its own
    // callbacks away; otherwise a reader that is gone keeps deciding what the notification's next
    // button and the end of an ayah do.
    val handlersOwner = remember { Any() }
    DisposableEffect(handlersOwner) {
        onDispose { playback.clearHandlers(handlersOwner) }
    }
    LaunchedEffect(flowAyahs, reciter, surahNumber, audio) {
        if (!audio) return@LaunchedEffect
        // The notification and a headset button reach the player directly, so the selection they
        // skip through is the one this screen is showing.
        playback.setHandlers(
            owner = handlersOwner,
            next = { playNext() },
            previous = { playPrevious() },
            finished = {
                val current = playback.state.value.ayah
                val next = if (shuffle && flowAyahs.size > 1) {
                    flowAyahs.filter { it.number != current?.number }.random()
                } else {
                    current?.let { AyahNavigation.next(flowAyahs, it) }
                }
                if (next != null) {
                    playback.play(reciter, surahNumber, next)
                } else {
                    playback.stop()
                }
            },
            // Shuffle picks at random, so there is nothing honest to prefetch.
            nextAyah = { current -> if (shuffle) null else AyahNavigation.next(flowAyahs, current) },
        )
    }

    // Opening a specific ayah (deep link) starts it once the screen is up, and only once.
    var startedFromLink by remember { mutableStateOf(false) }
    LaunchedEffect(surahNumber, startAyah, audio) {
        if (!audio) return@LaunchedEffect
        val wanted = startAyah ?: return@LaunchedEffect
        if (startedFromLink) return@LaunchedEffect
        startedFromLink = true
        flowAyahs.firstOrNull { it.number == wanted }?.let { playAyah(it) }
    }

    fun seekTo(fraction: Float) {
        val current = state.ayah ?: return
        val duration = state.durationMs
        if (duration <= 0) return
        val target = fractionToMillis(fraction, duration)
        when (val decision = AyahNavigation.resolveSeek(flowAyahs, current, target, duration)) {
            is AyahNavigation.Seek.Within -> playback.seekTo(decision.positionMs)
            is AyahNavigation.Seek.MoveTo -> playAyah(decision.ayah)
            AyahNavigation.Seek.End -> playback.stop()
        }
    }

    Column(modifier = Modifier.fillMaxSize().testTag("screen_quran_reader")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("reader_back")) {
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
                    text = if (audio) {
                        listOfNotNull("وضع التعلم", reciter.nameArabic, reciter.countryArabic).joinToString(" · ")
                    } else {
                        "وضع القراءة"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (audio) {
                AssistChip(
                    modifier = Modifier.testTag("repeat_chip"),
                    onClick = { repeatCount = if (repeatCount >= 5) 1 else repeatCount + 1 },
                    label = { Text("تكرار $repeatCount") },
                    colors = AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.primary),
                )
            }
        }

        if (audio) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = shuffle,
                    onClick = { shuffle = !shuffle },
                    label = { Text("خلط") },
                    modifier = Modifier.testTag("shuffle_chip"),
                )
                TextButton(
                    onClick = { showText = !showText },
                    modifier = Modifier.testTag("reader_toggle_text"),
                ) {
                    Text(if (showText) "إخفاء النص" else "إظهار النص")
                }
                if (shuffle) {
                    Text(
                        text = "الخلط داخل ${surah?.nameAr ?: "السورة"} فقط",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("shuffle_note"),
                    )
                }
            }
            SleepTimerRow(playback, sleepRemaining)
        }

        if (audio && !reciter.hasWordTimings) {
            Text(
                text = "هذا القارئ لا ينشر توقيت الكلمات، لذا يُظلَّل الآية كاملة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("word_sync_note"),
            )
        }
        state.notice?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.status == PlaybackState.Status.Failed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("playback_notice"),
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
        if (!showText) {
            // Audio-only: no page and no running text, just the ayah being recited.
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = state.ayah?.text ?: "اضغط تشغيل لتبدأ التلاوة",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("audio_only_ayah"),
                )
            }
        } else {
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
                .pointerInput(flowAyahs, audio) {
                    // In reading mode a tap on the text is not a request to listen.
                    if (audio) {
                        detectTapGestures { position ->
                            val offset = layout?.getOffsetForPosition(position) ?: return@detectTapGestures
                            latestFlow.ayahAt(offset)?.let { playAyah(it) }
                        }
                    }
                }
                .testTag("ayah_flow"),
        )
        }

        if (audio) {
            PlaybackBar(
                surahName = surah?.nameAr ?: "سورة $surahNumber",
                ayahNumber = state.ayah?.number,
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                isPlaying = state.isPlaying,
                isPaused = state.isPaused,
                loading = state.status == PlaybackState.Status.Loading,
                repeatCount = repeatCount,
                speed = speed,
                onCycleRepeat = { repeatCount = if (repeatCount >= 5) 1 else repeatCount + 1 },
                onCycleSpeed = { speed = nextSpeed(speed) },
                onSeek = { fraction -> seekTo(fraction) },
                onPlayPause = {
                    // Same reason as the stack in pause(): two taps on this control in one test run is a
                    // fact worth having in the log, not something to guess at.
                    Log.i(
                        "RamadanPlayback",
                        "bar play/pause tapped status=${state.status} pos=${state.positionMs} ayah=${state.ayah?.number}",
                    )
                    when {
                        state.isPlaying -> playback.pause()
                        state.isPaused -> playback.resume()
                        // Nothing selected yet: start from the first ayah of the surah.
                        else -> flowAyahs.firstOrNull()?.let { playAyah(it) }
                    }
                },
                onStop = { playback.stop() },
                onPrevious = { playPrevious() },
                onNext = { playNext() },
            )
        }
    }
}

/** The sleep timer presets the owner asked for, and the time left while one is running. */
@Composable
private fun SleepTimerRow(playback: QuranPlayback, remainingMs: Long?) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
        Row(
            // Same reason as the worship chips: padding inside the scroll container keeps the first
            // and last preset off the screen edge.
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .testTag("sleep_timer_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "مؤقت النوم",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(5, 10, 15, 25, 30, 35).forEach { minutes ->
                AssistChip(
                    onClick = { playback.setSleepTimer(minutes) },
                    label = { Text("${arabicIndic(minutes)} د") },
                    modifier = Modifier.testTag("sleep_$minutes"),
                )
            }
            AssistChip(
                onClick = { playback.setSleepTimer(null) },
                label = { Text("إيقاف") },
                modifier = Modifier.testTag("sleep_off"),
            )
        }
        if (remainingMs != null) {
            val minutesLeft = (remainingMs / 60_000L).toInt()
            val secondsLeft = ((remainingMs / 1_000L) % 60).toInt()
            Text(
                text = "يتبقى ${arabicIndic(minutesLeft)} د ${arabicIndic(secondsLeft)} ث",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("sleep_remaining"),
            )
        }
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
        // A non-breaking space, not a plain one: the ayah number belongs to the ayah it closes, and
        // a plain space lets the marker wrap alone onto the next line, where it sits directly in
        // front of the next ayah and reads as that ayah's number.
        builder.append("\u00A0")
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
