package com.ramadanplus.ui.calendar

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.worship.HijriCalendar
import com.ramadanplus.ui.worship.HijriMonths
import com.ramadanplus.ui.worship.formatHijri
import java.util.TimeZone

/**
 * The Hijri calendar for Ramadan, the last ten nights, and the zakat al-fitr sum.
 *
 * What this screen refuses to do, in the same breath as what it does: it does not say which night
 * Laylat al-Qadr is, and it does not carry a zakat amount of its own. The first is not knowable, and
 * the second is announced locally every year - so the person enters the amount their authority
 * announced and the app multiplies it by the household. A calculator that guessed either one would
 * be worse than no calculator.
 */
@Composable
fun RamadanCalendarScreen(
    now: () -> Long = { System.currentTimeMillis() },
    zone: TimeZone = TimeZone.getDefault(),
) {
    val today = HijriCalendar.of(now(), zone)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen, vertical = Space.s)
            .testTag("calendar_screen"),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Text(
            text = "التقويم والزكاة",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        TodayCard(today = today)
        LastTenNightsCard(today = today)
        ZakatCard()
        SourcesCard()
    }
}

@Composable
private fun TodayCard(today: com.ramadanplus.ui.worship.HijriDate?) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("calendar_today")) {
        Text(
            text = "النهارده",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = if (today == null) "التاريخ الهجري مش متاح بره نطاق التقويم." else formatHijri(today),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (today != null && today.month == HijriMonths.RAMADAN) {
            val state = when {
                RamadanNights.isLastTenNights(today) && RamadanNights.isOddNight(today) ->
                    "إنت في العشر الأواخر، والليلة ليلة وترية."
                RamadanNights.isLastTenNights(today) -> "إنت في العشر الأواخر."
                else -> "إنت في رمضان، والعشر الأواخر تبدأ ليلة ٢١."
            }
            Text(
                text = state,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("calendar_today_state"),
            )
        }
    }
}

@Composable
private fun LastTenNightsCard(today: com.ramadanplus.ui.worship.HijriDate?) {
    val year = today?.year ?: HijriCalendar.FIRST_YEAR
    val ramadanLength = HijriCalendar.monthLength(year, HijriMonths.RAMADAN) ?: 30
    val oddNights = RamadanNights.oddNights(year, ramadanLength)

    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("calendar_odd_nights")) {
        Text(
            text = "الليالي الوترية في العشر الأواخر",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "ليلة القدر مش معلومة، وبنطلبها في الوتر من العشر. الأيام دي في تقويم أم القرى لسنة " +
                ArabicDigits.of(year.toLong()) + " هـ:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        oddNights.forEach { night ->
            Text(
                text = RamadanNights.nightLabelAr(night.day),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("calendar_night_${night.day}"),
            )
        }
    }
}

@Composable
private fun ZakatCard() {
    var people by remember { mutableStateOf(1) }
    var amountText by remember { mutableStateOf("") }
    val perPerson = ZakatAlFitr.parseAmountMinor(amountText)
    val result = ZakatAlFitr.total(people, perPerson)

    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("calendar_zakat")) {
        Text(
            text = "حاسبة زكاة الفطر",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "المبلغ للفرد تحدده دار الإفتاء في بلدك كل سنة، فاكتبه هنا والتطبيق يضربه في عدد الأفراد.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            OutlinedButton(
                onClick = { if (people > 1) people-- },
                modifier = Modifier.testTag("zakat_people_minus"),
            ) { Text("−") }
            Text(
                text = "عدد الأفراد: " + ArabicDigits.of(people.toLong()),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("zakat_people_count"),
            )
            OutlinedButton(
                onClick = { if (people < ZakatAlFitr.MAX_PEOPLE) people++ },
                modifier = Modifier.testTag("zakat_people_plus"),
            ) { Text("+") }
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("المبلغ للفرد") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Space.xs)
                .testTag("zakat_amount"),
        )

        when (result) {
            is ZakatAlFitr.Result.Total -> Text(
                text = ZakatAlFitr.breakdownAr(people, perPerson ?: 0L, result.minor),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = Space.xs)
                    .testTag("zakat_total"),
            )
            is ZakatAlFitr.Result.Invalid -> Text(
                text = result.reasonAr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = Space.xs).testTag("zakat_invalid"),
            )
            ZakatAlFitr.Result.NoAmount -> Text(
                text = "اكتب المبلغ اللي دار الإفتاء أعلنته، وهنحسب الإجمالي.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs).testTag("zakat_no_amount"),
            )
        }
    }
}

@Composable
private fun SourcesCard() {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("calendar_sources")) {
        Text(
            text = "المصادر",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "التاريخ الهجري: تقويم أم القرى، مقروء من جدول الشهور نفسه مش من حساب تقريبي.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "مقدار زكاة الفطر: تحدده دار الإفتاء في بلدك، والتطبيق مش بيفترض رقم من عنده.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
