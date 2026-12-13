package com.ramadanplus.ui.adhkar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.core.design.SuccessGreen
import com.ramadanplus.ui.calendar.ArabicDigits
import kotlin.math.cos
import kotlin.math.sin
import java.util.Calendar
import com.ramadanplus.ui.WorshipPage
import com.ramadanplus.ui.WorshipPageCard

/**
 * Morning and evening adhkar with a counter on each.
 *
 * The counters are the point of the screen: a dhikr said a hundred times cannot be tracked in the
 * head, and a number that resets when the phone is locked is not a counter. Each tap is saved, and
 * the session reports itself complete only when every dhikr has reached the count the book prints.
 *
 * Drawn with the app's own design system (cream ground, gold headings, the shared card) so it reads
 * as part of the app rather than a screen beside it, and every figure on it is Arabic-Indic.
 *
 * [onSessionCompleted] fires once, the first time a session reaches complete, so the points layer
 * can award the morning or evening adhkar once a day rather than on every recomposition. Points are
 * not awarded here: this screen does not own the points engine.
 */
@Composable
fun AdhkarScreen(
    modifier: Modifier = Modifier,
    onSessionCompleted: (AdhkarTime) -> Unit = {},
    onOpenPage: (WorshipPage) -> Unit = {},
    onBackToTimes: () -> Unit = {},
) {
    val context = LocalContext.current
    val repository = remember(context) { AdhkarRepository(context) }
    val store = remember(context) { AdhkarStore(context) }
    val favoritesStore = remember(context) { AdhkarFavoritesStore(context) }
    var favorites by remember(favoritesStore) { mutableStateOf(favoritesStore.load()) }
    val loaded = remember(repository) { runCatching { repository.items() } }
    var progress by remember(store) { mutableStateOf(store.load()) }
    var time by remember {
        mutableStateOf(AdhkarTime.forHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)))
    }
    // The screen opens on its sections, the way the approved frame draws it: one card per set with
    // the number of adhkar inside it, and the reader opens when a card is chosen. Only sets that
    // have sourced text get a card - a card with nothing behind it promises what the app cannot
    // keep, and this is the wrong screen to make that promise on.
    var browsing by remember { mutableStateOf(true) }

    val items = loaded.getOrNull()
    if (items == null) {
        // A missing or malformed bundled table is a build problem. It is said plainly rather than
        // covered with an empty list that would look like "no adhkar today".
        AdhkarFailure(loaded.exceptionOrNull()?.message, modifier)
        return
    }

    if (browsing) {
        AdhkarSections(
            all = items,
            onOpen = { chosen ->
                time = chosen
                browsing = false
            },
            onOpenPage = onOpenPage,
            onBackToTimes = onBackToTimes,
            modifier = modifier,
        )
        return
    }

    // A list state of its own, and a reset when the set changes. Without it the scroll position
    // carried over from the morning set, so opening the post-prayer set landed in the middle of it -
    // the first device frame of that set started at «اللهم أنت السلام» and never showed the istighfar
    // that comes first.
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(time) { listState.scrollToItem(0) }

    val session = AdhkarCatalog.itemsFor(items, time)
    val done = progress.doneCount(time, items)
    val complete = progress.isSessionComplete(time, items)
    var announced by remember(time) { mutableStateOf(complete) }
    LaunchedEffect(time, complete) {
        if (complete && !announced) {
            announced = true
            onSessionCompleted(time)
        } else if (!complete) {
            announced = false
        }
    }

    Column(modifier = modifier.fillMaxSize().testTag("adhkar_screen")) {
        Column(
            // Opaque on purpose: the list scrolls underneath this block, and without a background
            // of its own the top row of a card showed through the gap above it.
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(start = Space.screen, end = Space.screen, top = Space.stack),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            // The set is named in the heading now that the chips are gone, and the way back to the
            // sections is one quiet line above it.
            TextButton(
                onClick = { browsing = true },
                modifier = Modifier.testTag("adhkar_back"),
            ) {
                Text("‹ الأقسام")
            }
            ScreenHeading(
                title = time.titleAr,
                subtitle = "أذكار الصباح والمساء من حصن المسلم، وأذكار بعد الصلاة من صحيح مسلم",
            )
            Text(
                text = AdhkarFormat.doneLabel(done, session.size),
                style = MaterialTheme.typography.titleMedium,
                color = if (complete) SuccessGreen else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("adhkar_done_count"),
            )
            LinearProgressIndicator(
                progress = {
                    val total = progress.totalTaps(time, items)
                    if (total == 0) 0f else (progress.tapCount(time, items).toFloat() / total).coerceIn(0f, 1f)
                },
                modifier = Modifier.fillMaxWidth().testTag("adhkar_progress"),
                color = if (complete) SuccessGreen else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                text = AdhkarFormat.tapsLabel(progress.tapCount(time, items), progress.totalTaps(time, items)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyColumn(
            // weight, not fillMaxSize: fillMaxSize inside this Column asked for the whole screen
            // height, so the list ran past the bottom bar and its content was clipped mid-line at
            // its own top edge instead of scrolling cleanly under the progress block.
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
            contentPadding = PaddingValues(
                start = Space.screen,
                end = Space.screen,
                top = Space.stack,
                bottom = Space.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            if (complete) {
                item(key = "session_complete") {
                    SessionCompleteCard(
                        time = time,
                        onReset = { progress = progress.resetSession(time, items).also(store::save) },
                    )
                }
            }
            items(session, key = { it.id }) { dhikr ->
                AdhkarCard(
                    dhikr = dhikr,
                    time = time,
                    count = progress.countOf(time, dhikr),
                    done = progress.isDone(time, dhikr),
                    onTap = { progress = progress.tap(time, dhikr).also(store::save) },
                    onReset = { progress = progress.resetItem(time, dhikr).also(store::save) },
                    favorite = "dhikr:${dhikr.id}" in favorites,
                    onToggleFavorite = { favorites = favoritesStore.toggle("dhikr:${dhikr.id}") },
                )
            }
            item(key = "sources") { SourcesCard() }
        }
    }
}

@Composable
private fun AdhkarCard(
    dhikr: Dhikr,
    time: AdhkarTime,
    count: Int,
    done: Boolean,
    onTap: () -> Unit,
    onReset: () -> Unit,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("adhkar_item_${dhikr.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeading(text = dhikr.title, modifier = Modifier.weight(1f))
            if (done) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = SuccessGreen,
                    modifier = Modifier.testTag("adhkar_done_${dhikr.id}"),
                )
            }
            AdhkarFavoriteButton("dhikr:${dhikr.id}", if (favorite) setOf("dhikr:${dhikr.id}") else emptySet()) { onToggleFavorite() }
        }
        Text(
            text = dhikr.textFor(time),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Start,
            modifier = Modifier.padding(top = Space.xs),
        )
        if (dhikr.note.isNotBlank()) {
            Text(
                text = dhikr.note,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs),
            )
        }
        Text(
            text = AdhkarFormat.referenceLabel(dhikr.reference),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs),
        )
        Row(
            modifier = Modifier.padding(top = Space.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.chip),
        ) {
            val description = AdhkarFormat.counterDescription(dhikr.title)
            Button(
                onClick = onTap,
                enabled = !done,
                modifier = Modifier
                    .testTag("adhkar_counter_${dhikr.id}")
                    .semantics { contentDescription = description },
            ) {
                Text(AdhkarFormat.counterLabel(count, dhikr.repeat, done))
            }
            if (count > 0) {
                TextButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("adhkar_reset_${dhikr.id}"),
                ) {
                    Text("تصفير")
                }
            }
        }
    }
}

@Composable
private fun SessionCompleteCard(time: AdhkarTime, onReset: () -> Unit) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("adhkar_session_complete")) {
        SectionHeading(text = AdhkarFormat.sessionCompleteTitle(time.titleAr))
        Text(
            text = "بلغت كل ذكر عدده. تُعاد في وقتها من الغد، والعدّ يبدأ من جديد.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs),
        )
        TextButton(onClick = onReset, modifier = Modifier.testTag("adhkar_reset_session")) {
            Text("إعادة العدّ")
        }
    }
}

/** Whose text this is. Shown on the screen, not only in the repository. */
@Composable
private fun SourcesCard() {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("adhkar_sources")) {
        SectionHeading(text = "المصدر والحقوق")
        HairlineRule(modifier = Modifier.padding(vertical = Space.sm))
        AdhkarCredits.lines.forEachIndexed { index, line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = if (index == 0) Space.xs else Space.sm),
            )
        }
    }
}

@Composable
private fun AdhkarFailure(message: String?, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(Space.screen).testTag("adhkar_error"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        ScreenHeading(title = "تعذّر تحميل الأذكار")
        Text(
            text = message ?: "ملف الأذكار داخل التطبيق غير صالح.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}


// --- the sections ---------------------------------------------------------------------------
//
// Colours read off the approved frame (23-adhkar-ios): the olive, slate and bronze its three cards
// use, with the cream its text is set in. Nothing here is invented, and the three are the only sets
// that have sourced text behind them.
private val SectionMorning = Color(0xFF5A6B4A)
private val SectionEvening = Color(0xFF46586B)
private val SectionPostPrayer = Color(0xFF6A4F3A)
private val SectionInk = Color(0xFFF7F3EA)

/** The card colour of a set, in one place so the mark and the card cannot drift apart. */
private fun sectionColour(time: AdhkarTime): Color = when (time) {
    AdhkarTime.MORNING -> SectionMorning
    AdhkarTime.EVENING -> SectionEvening
    AdhkarTime.POST_PRAYER -> SectionPostPrayer
}

/**
 * "٢٣ ذكرًا", "٦ أذكار": the count of what is actually inside the card, in the form Arabic uses for
 * that number. Three to ten takes the plural, eleven and up the accusative singular - printing
 * "٢٣ أذكار" would be wrong in a way an Arabic reader notices immediately.
 */
internal fun adhkarCountLabel(count: Int): String {
    val digits = ArabicDigits.of(count.toLong())
    return when (count) {
        1 -> "ذكر واحد"
        2 -> "ذكران"
        in 3..10 -> "$digits أذكار"
        else -> "$digits ذكرًا"
    }
}

@Composable
private fun AdhkarSections(
    all: List<Dhikr>,
    onOpen: (AdhkarTime) -> Unit,
    onOpenPage: (WorshipPage) -> Unit,
    onBackToTimes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().testTag("adhkar_sections")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(start = Space.screen, end = Space.screen, top = Space.stack),
        ) {
            TextButton(
                onClick = onBackToTimes,
                modifier = Modifier.testTag("adhkar_back_to_times"),
            ) {
                Text("‹ مواقيت الصلاة")
            }
            ScreenHeading(
                // No number: three adhkar cards are drawn because three sets have sourced text, and a
                // figure here would promise a set the app does not have.
                title = "العبادات",
                subtitle = "أذكار من حصن المسلم وبعد الصلاة، وأدعية وأحاديث وسبحة وتقويم. اختر قسمًا.",
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = Space.screen,
                end = Space.screen,
                top = Space.stack,
                bottom = Space.xxl,
            ),
            horizontalArrangement = Arrangement.spacedBy(Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            items(AdhkarTime.entries.toList(), key = { it.key }) { section ->
                AdhkarSectionCard(
                    time = section,
                    count = AdhkarCatalog.itemsFor(all, section).size,
                    onOpen = { onOpen(section) },
                )
            }
            // The pages that already exist behind this one. They were a chip strip across the top
            // of every library screen; the approved frame has no strip, so they are entries in the
            // same grid, in the same card language.
            items(WorshipPage.libraryEntries.toList(), key = { it.name }) { page ->
                WorshipPageCard(page = page, onOpen = { onOpenPage(page) })
            }
        }
    }
}

@Composable
private fun AdhkarSectionCard(time: AdhkarTime, count: Int, onOpen: () -> Unit) {
    val ground = sectionColour(time)
    val label = adhkarCountLabel(count)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(ground)
            .clickable(onClick = onOpen)
            .semantics { contentDescription = "${time.titleAr}، $label" }
            .testTag("adhkar_section_${time.key}")
            .padding(Space.card),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SectionMark(time = time, ink = SectionInk, ground = ground)
        }
        Text(
            text = time.titleAr,
            style = MaterialTheme.typography.titleMedium,
            color = SectionInk,
            modifier = Modifier.padding(top = Space.xl),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = SectionInk.copy(alpha = 0.86f),
            modifier = Modifier.testTag("adhkar_section_count_${time.key}"),
        )
    }
}

/**
 * The mark on a card: a sun for the morning, a crescent for the evening, a mihrab arch for after
 * the prayer. Drawn rather than pulled from an icon set, because the bundled set has no sun, moon or
 * arch and a wrong icon would name the wrong thing.
 */
@Composable
private fun SectionMark(time: AdhkarTime, ink: Color, ground: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val r = size.minDimension / 2f
        when (time) {
            AdhkarTime.MORNING -> {
                drawCircle(ink, radius = r * 0.40f, center = center)
                repeat(8) { index ->
                    val angle = Math.toRadians(index * 45.0)
                    val dx = cos(angle).toFloat()
                    val dy = sin(angle).toFloat()
                    drawLine(
                        color = ink,
                        start = Offset(center.x + dx * r * 0.64f, center.y + dy * r * 0.64f),
                        end = Offset(center.x + dx * r * 0.96f, center.y + dy * r * 0.96f),
                        strokeWidth = size.minDimension * 0.085f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            AdhkarTime.EVENING -> {
                // A crescent is a disc with a second disc taken out of it: the second one is the
                // card's own colour, so the mark works on any ground.
                drawCircle(ink, radius = r * 0.80f, center = center)
                drawCircle(
                    ground,
                    radius = r * 0.74f,
                    center = Offset(center.x + r * 0.44f, center.y - r * 0.24f),
                )
            }
            AdhkarTime.POST_PRAYER -> {
                val w = size.width
                val h = size.height
                val arch = Path().apply {
                    moveTo(w * 0.10f, h * 0.96f)
                    lineTo(w * 0.10f, h * 0.46f)
                    cubicTo(w * 0.10f, h * 0.10f, w * 0.90f, h * 0.10f, w * 0.90f, h * 0.46f)
                    lineTo(w * 0.90f, h * 0.96f)
                }
                drawPath(arch, ink, style = Stroke(width = w * 0.11f, cap = StrokeCap.Round))
            }
        }
    }
}
