package com.ramadanplus.ui.extras.radio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space

/**
 * إذاعة القرآن: a list of live recitation stations, one button each.
 *
 * The list is the app's own catalogue (`QuranRadioStations`), not a directory call: the screen opens
 * with the stations already there, and a station that fails says so on the row rather than leaving a
 * button that looks like it worked. Playback is [RadioPlayback], which outlives this screen and is
 * kept alive by its foreground service.
 */
@Composable
fun QuranRadioScreen(
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember(context) { RadioStationStore(context) }
    val state by RadioPlayback.state.collectAsStateWithLifecycle()
    val stations = QuranRadioStations.all
    val playing = QuranRadioStations.byId(state.stationId)

    Column(modifier = Modifier.fillMaxSize().testTag("radio_screen")) {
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
                modifier = Modifier.testTag("radio_back"),
            ) { Text("رجوع") }

            ScreenHeading(
                title = "إذاعة القرآن",
                subtitle = "تلاوات متصلة من مصحف كامل، تُبث على مدار اليوم",
            )
            NowPlayingCard(
                title = playing?.titleAr,
                status = state.status,
                notice = state.noticeAr,
                onStop = { RadioPlayback.stop() },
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
            items(stations, key = { it.id }) { station ->
                StationRow(
                    station = station,
                    isCurrent = state.stationId == station.id &&
                        (state.status == RadioPlayback.Status.Playing || state.status == RadioPlayback.Status.Connecting),
                    onPlay = {
                        store.save(station)
                        RadioPlayback.play(context, station)
                    },
                )
            }
            item(key = "credit") { RadioCreditCard() }
        }
    }
}

@Composable
private fun NowPlayingCard(
    title: String?,
    status: RadioPlayback.Status,
    notice: String?,
    onStop: () -> Unit,
) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("radio_now_playing")) {
        SectionHeading(text = if (title == null) "لا شيء يعمل الآن" else title)
        Text(
            text = when (status) {
                RadioPlayback.Status.Playing -> "تُبَث الآن"
                RadioPlayback.Status.Connecting -> "جارٍ الاتصال بالإذاعة…"
                RadioPlayback.Status.Failed -> notice ?: "تعذّر التشغيل"
                RadioPlayback.Status.Idle -> "اختر إذاعة من القائمة"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (status == RadioPlayback.Status.Failed) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(top = Space.xs).testTag("radio_status"),
        )
        if (status == RadioPlayback.Status.Playing || status == RadioPlayback.Status.Connecting) {
            Button(
                onClick = onStop,
                modifier = Modifier.padding(top = Space.sm).testTag("radio_stop"),
            ) {
                Text("إيقاف")
            }
        }
    }
}

@Composable
private fun StationRow(station: RadioStation, isCurrent: Boolean, onPlay: () -> Unit) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("radio_station_${station.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                SectionHeading(text = station.nameAr)
                Text(
                    text = station.kindAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.xs),
                )
            }
            Button(
                onClick = onPlay,
                modifier = Modifier.testTag("radio_play_${station.id}"),
            ) {
                Text(if (isCurrent) "إعادة" else "تشغيل")
            }
        }
    }
}

/** Whose streams these are. Shown on the screen, not only in the source. */
@Composable
private fun RadioCreditCard() {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("radio_credit")) {
        SectionHeading(text = "المصدر")
        HairlineRule(modifier = Modifier.padding(vertical = Space.sm))
        Text(
            text = "الإذاعات من دليل mp3quran.net، وتُبث من عنوانها المعلن كما هو. " +
                "التطبيق لا يسجّل البث ولا يحتفظ به.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
