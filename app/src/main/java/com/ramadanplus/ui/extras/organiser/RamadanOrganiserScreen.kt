package com.ramadanplus.ui.extras.organiser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.prayer.PrayerCityStore
import com.ramadanplus.prayer.PrayerDay
import java.util.Calendar

/**
 * منظم رمضان: the day as a checklist, with the two times the app can actually know.
 *
 * السحور and الإفطار come from the same schedule the prayer screen and the adhan alarm use
 * (`PrayerDay.scheduleFor` over the city the person picked), so the organiser cannot print a
 * Maghrib that disagrees with the alarm. Everything else is a tick the person makes; nothing is
 * awarded here and no line claims a reward.
 */
@Composable
fun RamadanOrganiserScreen() {
    val context = LocalContext.current
    val store = remember(context) { OrganiserStore(context) }
    var day by remember(store) { mutableStateOf(store.loadDay()) }
    var streak by remember(store) { mutableStateOf(store.streak()) }
    val times = remember {
        runCatching {
            val schedule = PrayerDay.scheduleFor(
                PrayerCityStore(context).city(),
                System.currentTimeMillis(),
                place = PrayerCityStore(context).place(),
            )
            RamadanOrganiser.suhoorMillis(schedule) to RamadanOrganiser.iftarMillis(schedule)
        }.getOrNull()
    }

    Column(modifier = Modifier.fillMaxSize().testTag("organiser_screen")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Space.screen, end = Space.screen, top = Space.stack),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            ScreenHeading(
                title = "منظم رمضان",
                subtitle = "سبعة أعمال لليوم، تُحفظ على جهازك",
            )
            val streakPart = if (streak > 0) " · " + ArabicText.digits(streak) + " يوم متصل" else ""
            Text(
                text = "أنجزت " + ArabicText.digits(RamadanOrganiser.doneCount(day)) + " من " +
                    ArabicText.digits(RamadanOrganiser.total()) + " اليوم" + streakPart,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("organiser_progress_label"),
            )
            LinearProgressIndicator(
                progress = {
                    RamadanOrganiser.doneCount(day).toFloat() / RamadanOrganiser.total().toFloat()
                },
                modifier = Modifier.fillMaxWidth().testTag("organiser_progress"),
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
            if (times != null) {
                item(key = "times") {
                    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("organiser_times")) {
                        SectionHeading(text = "مواقيت اليوم")
                        Text(
                            text = "السحور قبل " + clock(times.first) + " · الإفطار " + clock(times.second),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = Space.xs),
                        )
                        Text(
                            text = "من مواقيت المدينة المختارة في تبويب الصلاة، على ساعة الجهاز.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Space.xs),
                        )
                    }
                }
            }
            items(RamadanOrganiser.items, key = { it.id }) { item ->
                val done = item.id in day.done
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("organiser_item_${item.id}")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = done,
                            onCheckedChange = {
                                day = RamadanOrganiser.toggle(day, item.id)
                                store.saveDay(day)
                                streak = store.streak()
                            },
                            modifier = Modifier.testTag("organiser_check_${item.id}"),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeading(text = item.titleAr)
                            Text(
                                text = when (item.id) {
                                    RamadanOrganiser.SUHOOR_ITEM -> times?.let { "ينتهي " + clock(it.first) } ?: item.hintAr
                                    RamadanOrganiser.IFTAR_ITEM -> times?.let { clock(it.second) } ?: item.hintAr
                                    else -> item.hintAr
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = Space.xs),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A time on the device's own clock, in the digits the rest of the app prints. */
private fun clock(millis: Long): String {
    val calendar = Calendar.getInstance().apply { timeInMillis = millis }
    val hour = calendar.get(Calendar.HOUR_OF_DAY)
    val minute = calendar.get(Calendar.MINUTE)
    return ArabicText.digits(hour) + ":" + (if (minute < 10) "٠" + ArabicText.digits(minute) else ArabicText.digits(minute))
}
