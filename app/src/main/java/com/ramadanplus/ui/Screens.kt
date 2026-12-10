package com.ramadanplus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ramadanplus.ui.about.AboutPage
import com.ramadanplus.ui.worship.PrayerTimesScreen
import com.ramadanplus.ui.about.AboutScreen
import com.ramadanplus.ui.about.AccountScreenContent

/**
 * Scaffold screens. Each top-level destination has its own composable so later phases
 * replace one screen at a time. Nothing here invents data: each screen states the phase
 * that fills it, which is the honest state of a shell build.
 */
@Composable
private fun ShellScreen(
    title: String,
    phaseLine: String,
    testTag: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        ) {
            Text(
                text = phaseLine,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Composable
fun HomeScreen() = ShellScreen(
    title = "الرئيسية",
    phaseLine = "هذه الشاشة قيد البناء. ستضم في المرحلة 2: الملف الشخصي، تهنئة رمضان، الصلاة القادمة والعد التنازلي، المستوى والنقاط، الأصدقاء، تقدم الختمة، ودعاء متغير.",
    testTag = "screen_home",
)

/**
 * The worship tab. It opens on the prayer times, which are real and computed on the device. The
 * adhkar and the tasbih are still to come and are not drawn as empty controls.
 */
@Composable
fun WorshipScreen() = PrayerTimesScreen()

@Composable
fun ChallengesScreen() = ShellScreen(
    title = "التحديات",
    phaseLine = "قيد البناء. المرحلة 7 و8: عمل اليوم، رجال الفجر، وتحديات المجموعات.",
    testTag = "screen_challenges",
)

/**
 * The account tab. The profile half is still the shell; the credits, privacy and terms pages are
 * real and reachable from here, because the recitation sources require credit now, not later.
 */
@Composable
fun AccountScreen() {
    var page by remember { mutableStateOf<AboutPage?>(null) }
    val open = page
    if (open != null) {
        AboutScreen(page = open, onBack = { page = null })
        return
    }
    AccountScreenContent(onOpenPage = { page = it })
}
