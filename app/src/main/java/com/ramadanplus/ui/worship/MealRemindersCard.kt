package com.ramadanplus.ui.worship

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.Space
import com.ramadanplus.core.prayer.PrayerSchedule
import com.ramadanplus.notifications.AndroidMealReminderPrefs
import com.ramadanplus.notifications.AndroidNotificationPrefs
import com.ramadanplus.notifications.MealReminderPlan
import com.ramadanplus.notifications.MealReminderSettingsStore
import com.ramadanplus.notifications.MealTimes
import com.ramadanplus.notifications.NotificationKind
import com.ramadanplus.notifications.NotificationSettingsStore
import java.util.TimeZone

/**
 * The suhoor, imsak and iftar alerts: one switch each, and the time of each one editable.
 *
 * A switch alone is not the prompt's "تنبيه السحور" - a person eats suhoor at a time of their own
 * choosing, an hour before Fajr or half of it, and the app cannot guess which. So each row carries
 * its own minutes and the clock time that produces for today, and the alarm is re-set the moment
 * either the switch or the minutes change.
 *
 * The time shown is the next one to ring, not today's: opened at noon, the card says tomorrow's
 * suhoor rather than a time that has already gone by.
 */
@Composable
fun MealRemindersCard(
    today: PrayerSchedule,
    tomorrow: PrayerSchedule,
    nowMillis: Long,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val switches = remember { NotificationSettingsStore(AndroidNotificationPrefs(context)) }
    val timesStore = remember { MealReminderSettingsStore(AndroidMealReminderPrefs(context)) }
    var times by remember { mutableStateOf(timesStore.load()) }
    var on by remember { mutableStateOf(switches.snapshot()) }
    var editing by remember { mutableStateOf<NotificationKind?>(null) }
    val zoneOffset = remember(nowMillis) { TimeZone.getDefault().getOffset(nowMillis) }

    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.s).testTag("meal_reminders")) {
        Text(
            text = "تنبيهات السحور والإمساك والإفطار",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "كل واحد لوحده، ووقته يتعدل. التنبيه صامت ولا يشغل صوت الأذان.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        MealReminderPlan.KINDS.forEach { kind ->
            val minutes = times.minutesFor(kind) ?: 0
            val at = MealReminderPlan.nextFire(kind, times, today, tomorrow, nowMillis, zoneOffset)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.s).testTag("meal_row_" + kind.key),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = kind.labelAr,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = mealTimingLine(kind, minutes, at),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("meal_time_" + kind.key),
                    )
                }
                TextButton(
                    onClick = { editing = kind },
                    modifier = Modifier.testTag("meal_edit_" + kind.key),
                ) {
                    Text("تعديل")
                }
                Switch(
                    checked = on[kind] ?: kind.defaultOn,
                    onCheckedChange = { wanted ->
                        switches.set(kind, wanted)
                        on = switches.snapshot()
                        onChanged()
                    },
                    modifier = Modifier.testTag("meal_switch_" + kind.key),
                )
            }
        }
    }

    val open = editing
    if (open != null) {
        MealTimeDialog(
            kind = open,
            minutes = times.minutesFor(open) ?: 0,
            onDismiss = { editing = null },
            onChange = { changed ->
                times = times.with(open, changed)
                timesStore.set(open, changed)
                onChanged()
            },
        )
    }
}

/**
 * "قبل الفجر بـ ٦٠ د · ٤:٠٥" - what the number means, and the clock time it lands on.
 *
 * The clock time is left out when the times for the day are not known, rather than printed as a
 * wrong one.
 */
internal fun mealTimingLine(kind: NotificationKind, minutes: Int, atMillis: Long?): String {
    val relative = when (kind) {
        NotificationKind.Iftar -> "بعد المغرب بـ ${arabicDigits(minutes)} د"
        else -> "قبل الفجر بـ ${arabicDigits(minutes)} د"
    }
    return if (atMillis == null) relative else "$relative · ${clockTime(atMillis)}"
}

/**
 * The minutes of one meal reminder, in five-minute steps inside the range that kind allows.
 *
 * Five minutes because nobody sets suhoor to 4:03, and a stepper that cannot produce a value the
 * store would then have to clamp is a stepper whose ends are honest.
 */
@Composable
private fun MealTimeDialog(
    kind: NotificationKind,
    minutes: Int,
    onDismiss: () -> Unit,
    onChange: (Int) -> Unit,
) {
    val range = MealTimes.rangeFor(kind) ?: 0..0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(kind.labelAr) },
        text = {
            Column(modifier = Modifier.testTag("meal_dialog_" + kind.key)) {
                Text(
                    text = when (kind) {
                        NotificationKind.Iftar -> "كم دقيقة بعد المغرب ينبهك التطبيق."
                        else -> "كم دقيقة قبل الفجر ينبهك التطبيق."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Space.s),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = { onChange((minutes - MealTimes.STEP_MINUTES).coerceAtLeast(range.first)) },
                        modifier = Modifier.testTag("meal_minus_" + kind.key),
                    ) { Text("−") }
                    Text(
                        text = "${arabicDigits(minutes)} د",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(96.dp).testTag("meal_value_" + kind.key),
                    )
                    TextButton(
                        onClick = { onChange((minutes + MealTimes.STEP_MINUTES).coerceAtMost(range.last)) },
                        modifier = Modifier.testTag("meal_plus_" + kind.key),
                    ) { Text("+") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("تم") } },
    )
}
