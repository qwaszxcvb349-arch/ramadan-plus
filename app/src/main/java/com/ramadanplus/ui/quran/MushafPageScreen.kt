package com.ramadanplus.ui.quran

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ramadanplus.core.quran.Ayah
import com.ramadanplus.core.quran.BundledQuranRepository
import com.ramadanplus.core.quran.MushafPages
import com.ramadanplus.core.quran.PrintedPage
import com.ramadanplus.playback.QuranPlaybackHolder
import com.ramadanplus.core.recitation.Reciter
import com.ramadanplus.core.recitation.ReciterCatalogue

/**
 * The written mushaf page: one page of the 604-page division, its ayahs as running text, and the
 * recited ayah marked yellow as the reciter moves through them.
 *
 * The division comes from Tanzil's metadata and needs no account, so this works offline. The
 * printed layout, when it comes, is a second renderer behind this same view - the page, its ayahs
 * and the highlight do not change, only how the lines are drawn.
 */
@Composable
fun MushafPageScreen(
    initialPage: Int,
    reciterId: String,
    // Reading mode shows the page and plays nothing: no autoplay, no marking, no transport.
    audio: Boolean = true,
    // Kids mode opens the page of a surah rather than a page number, and adds the repeat controls.
    initialSurah: Int? = null,
    kids: Boolean = false,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val pages = remember {
        val lines = context.assets.open("quran/pages.txt").bufferedReader(Charsets.UTF_8).use { it.readLines() }
        MushafPages.parse(lines)
    }
    val repository = remember { BundledQuranRepository(context) }
    var page by remember {
        mutableStateOf(
            if (initialSurah != null) pages.pageOf(initialSurah, 1) else initialPage.coerceIn(1, pages.pageCount),
        )
    }
    val reciter: Reciter = remember(reciterId) {
        ReciterCatalogue.byId(reciterId) ?: ReciterCatalogue.usable.first()
    }
    val playback = remember { QuranPlaybackHolder.playback }
    val progress = remember { ReadingProgressStore(context) }
    var marked by remember(page) { mutableStateOf(progress.bookmarks().contains(page)) }
    LaunchedEffect(page) {
        val (start, _) = pages.rangeOf(page)
        progress.savePosition(start.first, start.second, page)
        progress.markVisited(page)
        marked = progress.bookmarks().contains(page)
    }
    val state by playback.state.collectAsStateWithLifecycle()

    // Kids mode: the repeat counter and the repeat-after-me gap are the two things that make the
    // page usable by a child, so they are on the screen rather than behind a menu. Leaving the mode
    // puts the player back the way the other modes expect to find it.
    var repeatCount by remember { mutableStateOf(playback.repeatCount) }
    var repeatAfterMe by remember { mutableStateOf(false) }
    LaunchedEffect(repeatCount) { playback.repeatCount = repeatCount }
    LaunchedEffect(repeatAfterMe) { playback.repeatAfterMe = repeatAfterMe }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { playback.repeatAfterMe = false }
    }

    val pageAyahs: List<Ayah> = remember(page, pages) {
        val (from, to) = pages.rangeOf(page)
        buildList {
            for (surah in from.first..to.first) {
                val first = if (surah == from.first) from.second else 1
                val last = if (surah == to.first) to.second else Int.MAX_VALUE
                repository.ayahs(surah).filter { it.number in first..last }.forEach { add(it) }
            }
        }
    }
    // The printed layout is fetched for the page being opened; null while loading or when it
    // cannot be had, and then the Tanzil running text below is what shows, without an error.
    val store = remember { PrintedPageStore(context) }
    val printed by produceState<PrintedPage?>(initialValue = null, page) {
        value = null
        value = store.load(page)
    }
    val flow = remember(pageAyahs, state.ayah?.number, state.currentWord) {
        buildAyahFlow(pageAyahs, state.ayah?.number, state.currentWord)
    }

    // Opening a page starts its first ayah, so the page arrives with the recitation already going
    // and the yellow marking moving down it - which is what the mode is for. It does not restart a
    // recitation that is already running on this very page: opening page 5 while page 5 was playing
    // used to throw the run away and start again from its first ayah.
    LaunchedEffect(page, audio) {
        if (!audio) return@LaunchedEffect
        val playing = playback.state.value
        val onThisPage = playing.ayah?.let { ayah ->
            pageAyahs.any { it.surah == ayah.surah && it.number == ayah.number }
        } ?: false
        val running = playing.status == com.ramadanplus.playback.PlaybackState.Status.Loading ||
            playing.status == com.ramadanplus.playback.PlaybackState.Status.Playing ||
            playing.status == com.ramadanplus.playback.PlaybackState.Status.Paused
        if (onThisPage && running) return@LaunchedEffect
        pageAyahs.firstOrNull()?.let { playback.play(reciter, it.surah, it) }
    }

    // Same reason as the reader: the page's recitation has to outlive the screen.
    LaunchedEffect(state.status, audio) {
        if (!audio) return@LaunchedEffect
        when (state.status) {
            com.ramadanplus.playback.PlaybackState.Status.Loading,
            com.ramadanplus.playback.PlaybackState.Status.Playing,
            com.ramadanplus.playback.PlaybackState.Status.Paused ->
                com.ramadanplus.playback.QuranPlaybackService.start(context)
            else -> com.ramadanplus.playback.QuranPlaybackService.stop(context)
        }
    }

    // A page keeps going by itself: when an ayah and its repeats end, the next ayah of the page
    // starts, and after the last one the next page opens and starts its first ayah. Without this the
    // singleton player would still hold the reading screen's callback and play on from there - and
    // a page that has been left behind must not keep advancing a `page` nobody is looking at, so
    // the callbacks go with the screen.
    val handlersOwner = remember { Any() }
    DisposableEffect(handlersOwner) {
        onDispose { playback.clearHandlers(handlersOwner) }
    }
    LaunchedEffect(pageAyahs, reciter, page, audio) {
        if (!audio) return@LaunchedEffect
        playback.setHandlers(
            owner = handlersOwner,
            next = {
                val current = playback.state.value.ayah
                val index = pageAyahs.indexOfFirst { it.surah == current?.surah && it.number == current?.number }
                pageAyahs.getOrNull(index + 1)?.let { playback.play(reciter, it.surah, it) }
            },
            previous = {
                val current = playback.state.value.ayah
                val index = pageAyahs.indexOfFirst { it.surah == current?.surah && it.number == current?.number }
                pageAyahs.getOrNull(index - 1)?.let { playback.play(reciter, it.surah, it) }
            },
            finished = {
                val current = playback.state.value.ayah
                val index = pageAyahs.indexOfFirst { it.surah == current?.surah && it.number == current.number }
                val next = pageAyahs.getOrNull(index + 1)
                when {
                    index >= 0 && next != null -> playback.play(reciter, next.surah, next)
                    page < pages.pageCount -> page += 1
                    else -> playback.stop()
                }
            },
            nextAyah = { current ->
                val index = pageAyahs.indexOfFirst { it.surah == current.surah && it.number == current.number }
                pageAyahs.getOrNull(index + 1)
            },
        )
    }

    val surahNames = pageAyahs.map { it.surah }.distinct().joinToString(" · ") { surah ->
        repository.surahs().firstOrNull { it.number == surah }?.nameAr ?: "سورة $surah"
    }

    Column(modifier = Modifier.fillMaxSize().testTag("screen_mushaf_page")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("mushaf_back")) {
                Text("رجوع")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = surahNames,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "صفحة ${arabicIndic(page)} من ${arabicIndic(pages.pageCount)} · ${reciter.nameArabic}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("mushaf_page_label"),
                )
            }
            // The header used to carry «إنهاء» beside «رجوع» - two ways out of the same screen, which
            // is what the owner saw and called competing. Stopping the recitation is the player
            // bar's own control now, and leaving the screen is «رجوع» alone. The spacer keeps the
            // page label centred.
            Spacer(modifier = Modifier.width(1.dp))
        }

        val printedPage = printed
        if (printedPage != null) {
            PrintedPageBody(
                page = printedPage,
                slots = printedSlots(
                    printedPage,
                    surahName = { n -> repository.surahs().firstOrNull { it.number == n }?.nameAr ?: "$n" },
                    basmala = repository.ayah(1, 1)?.text.orEmpty(),
                ),
                playingAyah = if (audio) state.ayah?.number else null,
                playingSurah = if (audio) state.surahNumber else 0,
                onWordTap = { surah, ayah ->
                    // Reading mode plays nothing, so a tap on a word selects nothing.
                    if (audio) {
                        pageAyahs.firstOrNull { it.surah == surah && it.number == ayah }
                            ?.let { playback.play(reciter, surah, it) }
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else {
            // The scroll window is cut to a whole number of lines, so its bottom edge never slices a
            // line in half and leaves floating diacritics above the control row.
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val density = LocalDensity.current
                val linePx = with(density) { 48.sp.toPx() }
                val availablePx = with(density) { maxHeight.toPx() }
                val whole = (kotlin.math.floor(availablePx / linePx) * linePx).coerceAtLeast(linePx)
                Text(
                    text = flow.text,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 24.sp, lineHeight = 48.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Justify,
                    modifier = Modifier
                        .height(with(density) { whole.toDp() })
                        .clipToBounds()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .testTag("mushaf_page_text"),
                )
            }

        }

        if (kids) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                androidx.compose.material3.FilterChip(
                    selected = repeatCount > 1,
                    onClick = { repeatCount = if (repeatCount >= 5) 1 else repeatCount + 1 },
                    label = { Text("تكرار $repeatCount") },
                    modifier = Modifier.testTag("kids_repeat"),
                )
                androidx.compose.material3.FilterChip(
                    selected = repeatAfterMe,
                    onClick = { repeatAfterMe = !repeatAfterMe },
                    label = { Text("تلقين") },
                    modifier = Modifier.testTag("kids_repeat_after_me"),
                )
            }
            Text(
                text = when {
                    state.listeningForRepeat -> "اسمع، ثم أعد أنت"
                    repeatAfterMe -> "يقرأ الآية، يسكت، ثم يعيدها لتقولها بعده"
                    else -> "اضغط تلقين ليقرأ الآية ثم يسكت لتعيدها"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("kids_repeat_hint"),
            )
        }

        // The player bar, not a row of words. The page screen had its transport as four text
        // buttons - «علامة | الصفحة السابقة | تشغيل | الصفحة التالية» - which is what the owner saw
        // and called "an audio bar written as text". A recitation screen says what is playing, offers
        // play and pause, and draws a line you can drag; the same bar the reader screen already uses
        // is drawn here rather than a second, worse one.
        if (audio) {
            PlaybackBar(
                surahName = surahNames,
                ayahNumber = state.ayah?.number,
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                isPlaying = state.isPlaying,
                isPaused = state.isPaused,
                loading = state.status == com.ramadanplus.playback.PlaybackState.Status.Loading,
                repeatCount = repeatCount,
                speed = 1f,
                onSeek = { fraction ->
                    val total = state.durationMs
                    if (total > 0) playback.seekTo((total * fraction).toInt())
                },
                onPlayPause = {
                    when {
                        state.isPlaying -> playback.pause()
                        state.isPaused -> playback.resume()
                        else -> pageAyahs.firstOrNull()?.let { playback.play(reciter, it.surah, it) }
                    }
                },
                onStop = { playback.stop() },
                onPrevious = { playback.onSkipPrevious?.invoke() },
                onNext = { playback.onSkipNext?.invoke() },
                onCycleRepeat = { repeatCount = if (repeatCount >= 5) 1 else repeatCount + 1 },
                // The page screen has one speed: a page read for memorising is read at the reciter's
                // own pace, and a control that changed nothing would be a lie on the screen.
                onCycleSpeed = {},
                modifier = Modifier.testTag("mushaf_player_bar"),
            )
        }

        // Turning the page and marking it are navigation, not transport, so they sit on their own
        // line under the bar instead of competing with play and pause for the same row.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Pages run right to left like the book: the next page is the one on the left.
            OutlinedButton(
                onClick = { if (page < pages.pageCount) page += 1 },
                modifier = Modifier.testTag("mushaf_next_page"),
            ) {
                Text("الصفحة التالية")
            }
            OutlinedButton(
                onClick = { marked = progress.toggleBookmark(page) },
                modifier = Modifier.testTag("mushaf_bookmark"),
            ) {
                Text(if (marked) "محفوظة" else "علامة")
            }
            OutlinedButton(
                onClick = { if (page > 1) page -= 1 },
                modifier = Modifier.testTag("mushaf_previous_page"),
            ) {
                Text("الصفحة السابقة")
            }
        }
    }
}
