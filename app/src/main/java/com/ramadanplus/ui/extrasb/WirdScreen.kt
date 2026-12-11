package com.ramadanplus.ui.extrasb

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space

/**
 * منبه الورد: today's share of the mushaf, a time to be reminded of it, and how much of it is read.
 *
 * The screen holds the plan on the phone ([WirdStore]) and the alarm in the system's clock
 * ([WirdAlarms]). Every change writes both: a switch that saved itself but left the alarm behind
 * would be a reminder that fires after it was turned off, and a time that moved without the alarm
 * moving would be a lie about when it rings.
 */
@Composable
fun WirdScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val store = remember { WirdStore(context) }
    var state by remember { mutableStateOf(store.state()) }

    fun persist(next: WirdState) {
        store.setEnabled(next.enabled)
        store.setMinuteOfDay(next.minuteOfDay)
        if (next.enabled) {
            WirdAlarms.schedule(context, next.minuteOfDay)
        } else {
            WirdAlarms.cancel(context)
        }
        state = store.state()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .testTag("screen_wird"),
    ) {
        Spacer(Modifier.height(Space.section))
        ScreenHeading(
            title = "منبه الورد",
            subtitle = "ورد يومي من القرآن، وتذكير في الوقت الذي تختاره.",
        )
        Spacer(Modifier.height(Space.section))

        RamadanCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("التذكير اليومي", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        state.alarmTimeAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.enabled,
                    onCheckedChange = { on -> persist(state.copy(enabled = on)) },
                    modifier = Modifier.testTag("wird_switch"),
                )
            }
            Spacer(Modifier.height(Space.stack))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                OutlinedButton(onClick = {
                    persist(state.copy(minuteOfDay = (state.minuteOfDay - 15).coerceAtLeast(0)))
                }) { Text("−١٥ د") }
                Text(state.alarmTimeAr, style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = {
                    persist(state.copy(minuteOfDay = (state.minuteOfDay + 15).coerceAtMost(24 * 60 - 1)))
                }) { Text("+١٥ د") }
            }
        }
        Spacer(Modifier.height(Space.section))

        RamadanCard {
            SectionHeading(state.dayAr)
            Spacer(Modifier.height(Space.xs))
            Text(state.portionAr, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(Space.xs))
            Text(
                state.progressAr,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Space.stack))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
                Button(
                    onClick = {
                        val next = WirdLogic.read(state, 1)
                        val today = IsoDates.isoDay(System.currentTimeMillis(), java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()))
                        store.savePages(next.pagesRead, today)
                        state = next
                    },
                    enabled = state.pagesLeft > 0,
                    modifier = Modifier.testTag("wird_read_one"),
                ) { Text("قرأت صفحة") }
                OutlinedButton(
                    onClick = {
                        val next = WirdLogic.read(state, 5)
                        val today = IsoDates.isoDay(System.currentTimeMillis(), java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()))
                        store.savePages(next.pagesRead, today)
                        state = next
                    },
                    enabled = state.pagesLeft > 0,
                ) { Text("قرأت ٥") }
            }
            if (state.finished) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    "أتممت ورد اليوم.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.height(Space.section))

        Text(
            "الخطة تقسم المصحف كاملًا (٦٠٤ صفحات) على " + ExtrasBNumbers.digits(state.days) +
                " يومًا، والصفحات من مصحف التجويد الذي يعمل دون إنترنت.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.stack))
        TextButton(onClick = {
            val now = System.currentTimeMillis()
            val offset = java.util.TimeZone.getDefault().getOffset(now)
            val today = IsoDates.isoDay(now, offset)
            store.startPlan(IsoDates.dayNumber(today) ?: 0, today)
            state = store.state()
        }) { Text("ابدأ خطة جديدة من اليوم") }

        if (onBack != null) {
            TextButton(onClick = onBack) { Text("رجوع") }
        }
        Spacer(Modifier.height(Space.section))
    }
}
