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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.SuccessGreen
import java.util.Calendar

/**
 * Morning and evening adhkar with a counter on each one.
 *
 * The counters are the point of the screen: a dhikr said a hundred times cannot be tracked in the
 * head, and a number that resets when the phone is locked is not a counter. Each tap is saved, and
 * the session reports itself complete only when every dhikr has reached the count the book prints.
 *
 * [onSessionCompleted] fires once, the first time a session reaches complete, so the points layer
 * can award the morning or evening adhkar once per day rather than on every recomposition. Points
 * are not awarded here: this screen does not own the points engine.
 */
@Composable
fun AdhkarScreen(
    modifier: Modifier = Modifier,
    onSessionCompleted: (AdhkarTime) -> Unit = {},
) {
    val context = LocalContext.current
    val repository = remember(context) { AdhkarRepository(context) }
    val store = remember(context) { AdhkarStore(context) }
    val loaded = remember(repository) { runCatching { repository.items() } }
    var progress by remember(store) { mutableStateOf(store.load()) }
    var time by remember {
        mutableStateOf(AdhkarTime.forHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)))
    }

    val items = loaded.getOrNull()
    if (items == null) {
        // A missing or malformed bundled table is a build problem. It is said plainly rather than
        // covered with an empty list that would look like "no adhkar today".
        AdhkarFailure(loaded.exceptionOrNull()?.message, modifier)
        return
    }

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
        AdhkarHeader(
            time = time,
            done = done,
            total = session.size,
            taps = progress.tapCount(time, items),
            totalTaps = progress.totalTaps(time, items),
            complete = complete,
            onPickTime = { time = it },
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 4.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (complete) {
                item(key = "session_complete") {
                    SessionCompleteCard(
                        time = time,
                        onReset = {
                            progress = progress.resetSession(time, items).also(store::save)
                        },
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
                )
            }
            item(key = "sources") { SourcesCard() }
        }
    }
}

@Composable
private fun AdhkarHeader(
    time: AdhkarTime,
    done: Int,
    total: Int,
    taps: Int,
    totalTaps: Int,
    complete: Boolean,
    onPickTime: (AdhkarTime) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "الأذكار",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AdhkarTime.entries.forEach { option ->
                FilterChip(
                    modifier = Modifier.testTag("adhkar_tab_${option.key}"),
                    selected = option == time,
                    onClick = { onPickTime(option) },
                    label = { Text(option.titleAr) },
                )
            }
        }
        Text(
            text = if (complete) "تمّت ${time.titleAr}" else "$done من $total ذكرًا",
            style = MaterialTheme.typography.titleMedium,
            color = if (complete) SuccessGreen else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("adhkar_done_count"),
        )
        LinearProgressIndicator(
            progress = { if (totalTaps == 0) 0f else (taps.toFloat() / totalTaps).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().testTag("adhkar_progress"),
            color = if (complete) SuccessGreen else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Text(
            text = "$taps من $totalTaps عدّة",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("adhkar_item_${dhikr.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = dhikr.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (done) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.testTag("adhkar_done_${dhikr.id}"),
                    )
                }
            }
            Text(
                text = dhikr.textFor(time),
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 34.sp),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Start,
            )
            if (dhikr.note.isNotBlank()) {
                Text(
                    text = dhikr.note,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "المصدر: ${dhikr.reference}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onTap,
                    enabled = !done,
                    modifier = Modifier.testTag("adhkar_counter_${dhikr.id}"),
                ) {
                    Text(if (done) "تمّ" else "عدّ  $count / ${dhikr.repeat}")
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
}

@Composable
private fun SessionCompleteCard(time: AdhkarTime, onReset: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("adhkar_session_complete"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "تمّت ${time.titleAr}",
                style = MaterialTheme.typography.titleMedium,
                color = SuccessGreen,
            )
            Text(
                text = "بلغت كل ذكر عدده. تُعاد في وقتها من الغد، والعدّ يبدأ من جديد.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onReset, modifier = Modifier.testTag("adhkar_reset_session")) {
                Text("إعادة العدّ")
            }
        }
    }
}

/** Whose text this is. Shown on the screen, not only in the repository. */
@Composable
private fun SourcesCard() {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("adhkar_sources"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "المصدر والحقوق",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider()
            AdhkarCredits.lines.forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun AdhkarFailure(message: String?, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp).testTag("adhkar_error"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "تعذّر تحميل الأذكار",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = message ?: "ملف الأذكار داخل التطبيق غير صالح.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}
