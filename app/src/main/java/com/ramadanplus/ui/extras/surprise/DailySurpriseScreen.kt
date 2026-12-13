package com.ramadanplus.ui.extras.surprise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.core.quran.BundledQuranRepository

/**
 * مفاجأة اليوم: one ayah a day, from the mushaf the app already ships.
 *
 * The card is closed until it is opened, once per day: [DailySurprise] decides which ayah and
 * [DailySurpriseStore] remembers that today was opened. The verse is read from the bundled text,
 * never from a copy here, and the reference is drawn with it so a person can check it.
 */
@Composable
fun DailySurpriseScreen(
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember(context) { DailySurpriseStore(context) }
    val quran = remember(context) { BundledQuranRepository(context) }
    val now = remember { System.currentTimeMillis() }
    val todayKey = remember { DailySurprise.dayKey(now) }
    val reference = remember { DailySurprise.forDay(now) }
    var opened by remember { mutableStateOf(store.openedToday(todayKey)) }
    var streak by remember { mutableStateOf(store.streak(todayKey)) }

    val ayah = remember(reference) { quran.ayah(reference.surah, reference.ayah) }
    val surahName = remember(reference) {
        quran.surahs().firstOrNull { it.number == reference.surah }?.nameAr ?: "سورة " + ArabicText.digits(reference.surah)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(Space.screen).testTag("surprise_screen"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        // A screen reached from a list must not depend on the system back button: a device
        // with the gesture bar hidden leaves it with no way out.
        TextButton(
            onClick = onBack,
            modifier = Modifier.testTag("surprise_back"),
        ) { Text("رجوع") }

        ScreenHeading(
            title = "مفاجأة اليوم",
            subtitle = "آية واحدة كل يوم، من نص المصحف الذي في التطبيق",
        )
        if (ayah == null) {
            Text(
                text = "تعذّر قراءة الآية من النص المحفوظ.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("surprise_error"),
            )
            return@Column
        }
        RamadanCard(modifier = Modifier.fillMaxWidth().testTag("surprise_card")) {
            if (!opened) {
                SectionHeading(text = "لم تُفتح بعد")
                Text(
                    text = "افتح مفاجأة اليوم لترى آيتها.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.xs),
                )
                Button(
                    onClick = {
                        store.markOpened(todayKey)
                        opened = true
                        streak = store.streak(todayKey)
                    },
                    modifier = Modifier.padding(top = Space.sm).testTag("surprise_reveal"),
                ) {
                    Text("اكشف مفاجأة اليوم")
                }
            } else {
                SectionHeading(text = surahName)
                Text(
                    text = ayah.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = Space.xs).testTag("surprise_text"),
                )
                HairlineRule(modifier = Modifier.padding(vertical = Space.sm))
                Text(
                    text = surahName + " · الآية " + ArabicText.digits(reference.ayah),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("surprise_reference"),
                )
                Text(
                    text = "النص من مصحف التنزيل الذي يقرأ منه التطبيق، بلا تغيير.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.xs),
                )
            }
        }
        if (streak > 0) {
            Text(
                text = "فتحت مفاجأتك " + ArabicText.digits(streak) + " يومًا على التوالي.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("surprise_streak"),
            )
        }
        Text(
            text = "مفاجأة الغد آية أخرى.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
