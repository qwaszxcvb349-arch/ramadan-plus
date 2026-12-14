package com.ramadanplus.adhan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.prayer.AdhanScheduler
import com.ramadanplus.prayer.PrayerNames
import com.ramadanplus.ui.text.naskhFamily

/**
 * The adhan settings: one master switch, then a choice per prayer.
 *
 * Every tap is saved immediately and the alarm chain is rebuilt, so what the screen shows is what the
 * phone will do. The three choices mean exactly what the legend under the title says, and the note at
 * the bottom states the one thing the app cannot do: it has no recording of a muezzin to play, and
 * says so instead of playing something else and calling it an adhan.
 */
@Composable
fun AdhanSettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { AdhanSettingsStore(context) }
    var settings by remember { mutableStateOf(store.load()) }

    fun apply(next: AdhanSettings) {
        settings = next
        store.save(next)
        // The engine keeps one alarm in the system at a time; rebuilding it now means a prayer
        // switched off here stops ringing without waiting for the next one.
        AdhanScheduler.scheduleNext(context)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .testTag("screen_adhan_settings"),
    ) {
        Text(
            text = "الأذان",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
        )
        Text(
            text = "اختر لكل صلاة: رنين، أو إشعار صامت، أو إيقاف تام.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("adhan_master_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تنبيه الأذان",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (settings.masterEnabled) {
                            "مفعّل. تُطبَّق اختيارات الصلوات أدناه."
                        } else {
                            "متوقف. لا إشعار لأي صلاة حتى تعيد تشغيله."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.masterEnabled,
                    onCheckedChange = { on -> apply(settings.withMaster(on)) },
                    modifier = Modifier.testTag("adhan_master_switch"),
                )
            }
        }

        Text(
            text = "لكل صلاة",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
        )

        AdhanPrayers.all.forEach { prayer ->
            PrayerChoiceRow(
                prayer = prayer,
                stored = settings.storedChoice(prayer),
                enabled = settings.masterEnabled,
                onChoose = { choice -> apply(settings.withChoice(prayer, choice)) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "صوت الأذان",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "الصوت اللي تختاره هو اللي بيرن وقت الأذان، في التطبيق وفي التنبيه. ولو الموبايل ما قدرش يشغّل التسجيل، بيرن صوت المنبه بدلًا منه، عشان الأذان ما يعدّيش في صمت.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp).testTag("adhan_audio_note"),
                )
                AdhanSoundSection(modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun PrayerChoiceRow(
    prayer: PrayerName,
    stored: AdhanChoice,
    enabled: Boolean,
    onChoose: (AdhanChoice) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(
            text = PrayerNames.arabic(prayer),
            // The prayer's name, in Naskh, the same as on the home line and the timetable.
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = naskhFamily()),
            color = if (enabled) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.testTag("adhan_prayer_${prayer.name}"),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoiceChip(
                label = "رنين",
                selected = stored == AdhanChoice.RING,
                enabled = enabled,
                testTag = "adhan_choice_${prayer.name}_RING",
            ) { onChoose(AdhanChoice.RING) }
            ChoiceChip(
                label = "إشعار",
                selected = stored == AdhanChoice.NOTIFY,
                enabled = enabled,
                testTag = "adhan_choice_${prayer.name}_NOTIFY",
            ) { onChoose(AdhanChoice.NOTIFY) }
            ChoiceChip(
                label = "إيقاف",
                selected = stored == AdhanChoice.OFF,
                enabled = enabled,
                testTag = "adhan_choice_${prayer.name}_OFF",
            ) { onChoose(AdhanChoice.OFF) }
        }
    }
}

@Composable
private fun RowScope.ChoiceChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val selectedBackground = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (selected) selectedBackground else MaterialTheme.colorScheme.surface)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            color = when {
                selected -> MaterialTheme.colorScheme.primary
                enabled -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
