package com.ramadanplus.ui.worship

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.Space
import com.ramadanplus.core.prayer.AsrMadhab
import com.ramadanplus.core.prayer.CalculationConvention
import com.ramadanplus.core.prayer.HighLatitudePolicy
import com.ramadanplus.core.prayer.PrayerSettings

/**
 * The three choices behind the timetable, on the screen where the timetable is.
 *
 * The prompt asks for approved calculation methods and a choice between them, for the madhhab where
 * one is needed, and the third is the rule every method needs to answer at all in a place where the
 * sun does not go far enough below the horizon. Each one is a row that says what is chosen now and
 * opens the list; nothing is hidden behind a settings tab the person has to find.
 *
 * Changing any of them recomputes the day's times and re-sets the alarms, because a timetable that
 * says one Asr while the alarm rings at another is worse than no choice at all.
 */
@Composable
fun PrayerCalculationCard(settings: PrayerSettings, onChange: (PrayerSettings) -> Unit) {
    var choosing by remember { mutableStateOf(Choice.None) }

    RamadanCard(modifier = Modifier.fillMaxWidth().padding(top = Space.s).testTag("prayer_calculation")) {
        Text(
            text = "طريقة الحساب",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "المواقيت تُحسب على الجهاز. الطريقة والمذهب يغيّران التوقيت، فاختر ما يعمل به مسجدك.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChoiceRow(
            title = "الطريقة",
            value = PrayerSettingsLabels.convention(settings.convention),
            tag = "calculation_method",
        ) { choosing = Choice.Convention }
        ChoiceRow(
            title = "المذهب في العصر",
            value = PrayerSettingsLabels.madhab(settings.madhab),
            tag = "calculation_madhab",
        ) { choosing = Choice.Madhab }
        ChoiceRow(
            title = "قاعدة خطوط العرض العالية",
            value = PrayerSettingsLabels.highLatitude(settings.highLatitude),
            tag = "calculation_high_latitude",
        ) { choosing = Choice.HighLatitude }
        Text(
            text = PrayerSettingsLabels.highLatitudeNote,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs).testTag("calculation_note"),
        )
    }

    when (choosing) {
        Choice.None -> Unit

        Choice.Convention -> ChoiceDialog(
            title = "الطريقة",
            tag = "calculation_dialog_method",
            options = CalculationConvention.entries.map { it.name to PrayerSettingsLabels.convention(it) },
            selected = settings.convention.name,
            onPick = { name ->
                val picked = CalculationConvention.entries.first { it.name == name }
                onChange(settings.copy(convention = picked))
                choosing = Choice.None
            },
            onDismiss = { choosing = Choice.None },
        )

        Choice.Madhab -> ChoiceDialog(
            title = "المذهب في العصر",
            tag = "calculation_dialog_madhab",
            options = AsrMadhab.entries.map { it.name to PrayerSettingsLabels.madhab(it) },
            selected = settings.madhab.name,
            onPick = { name ->
                val picked = AsrMadhab.entries.first { it.name == name }
                onChange(settings.copy(madhab = picked))
                choosing = Choice.None
            },
            onDismiss = { choosing = Choice.None },
        )

        Choice.HighLatitude -> ChoiceDialog(
            title = "قاعدة خطوط العرض العالية",
            tag = "calculation_dialog_high_latitude",
            options = HighLatitudePolicy.entries.map { it.name to PrayerSettingsLabels.highLatitude(it) },
            selected = settings.highLatitude.name,
            onPick = { name ->
                val picked = HighLatitudePolicy.entries.first { it.name == name }
                onChange(settings.copy(highLatitude = picked))
                choosing = Choice.None
            },
            onDismiss = { choosing = Choice.None },
        )
    }
}

private enum class Choice { None, Convention, Madhab, HighLatitude }

@Composable
private fun ChoiceRow(title: String, value: String, tag: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = Space.s)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * One list of choices, with the current one marked.
 *
 * A dialog rather than a spinner: the names are long in Arabic, and the person should be able to
 * read every option at once before choosing, which a closed dropdown does not let them do.
 */
@Composable
private fun ChoiceDialog(
    title: String,
    tag: String,
    options: List<Pair<String, String>>,
    selected: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 400.dp).testTag(tag)) {
                items(options, key = { it.first }) { (name, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(name) }
                            .padding(vertical = Space.stack)
                            .testTag("calculation_option_$name"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (name == selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                        )
                        if (name == selected) {
                            Text(
                                text = "المختارة",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

/**
 * What each choice is called, in the words a person in Egypt would recognise.
 *
 * The names are the ones the conventions are published under; the angles are spelled out beside
 * them because that is the only thing that actually distinguishes one from another.
 */
object PrayerSettingsLabels {

    fun convention(value: CalculationConvention): String = when (value) {
        CalculationConvention.EGYPTIAN -> "الهيئة المصرية العامة للمساحة (١٩٫٥ / ١٧٫٥)"
        CalculationConvention.UMM_AL_QURA -> "أم القرى (١٨٫٥)"
        CalculationConvention.MUSLIM_WORLD_LEAGUE -> "رابطة العالم الإسلامي (١٨ / ١٧)"
        CalculationConvention.KARACHI -> "جامعة العلوم الإسلامية بكراتشي (١٨ / ١٨)"
        CalculationConvention.NORTH_AMERICA -> "الجمعية الإسلامية لأمريكا الشمالية (١٥ / ١٥)"
    }

    fun madhab(value: AsrMadhab): String = when (value) {
        AsrMadhab.SHAFI -> "الجمهور: ظل المثل"
        AsrMadhab.HANAFI -> "الحنفي: ظل المثلين"
    }

    fun highLatitude(value: HighLatitudePolicy): String = when (value) {
        HighLatitudePolicy.MIDDLE_OF_NIGHT -> "منتصف الليل"
        HighLatitudePolicy.SEVENTH_OF_NIGHT -> "سُبع الليل"
        HighLatitudePolicy.TWILIGHT_ANGLE -> "زاوية الشفق"
    }

    /**
     * Why the third choice exists at all.
     *
     * Said plainly rather than left as an unexplained option: in Egypt the sun is far enough down on
     * every night of the year for the rule never to apply, so the person should know that changing it
     * will not move today's times, and that it is there for a city further north.
     */
    const val highLatitudeNote: String =
        "في مصر لا تؤثر القاعدة في المواقيت، لأن الشمس تنزل بما يكفي كل ليلة. " +
            "تظهر أهميتها في المدن البعيدة عن خط الاستواء، حيث لا تصل الشمس إلى زاوية الشفق في الصيف."
}
