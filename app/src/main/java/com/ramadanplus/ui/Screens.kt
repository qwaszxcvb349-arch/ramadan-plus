package com.ramadanplus.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ramadanplus.ui.about.AboutPage
import com.ramadanplus.ui.about.AboutScreen
import com.ramadanplus.ui.about.AccountScreenContent
import com.ramadanplus.ui.deeds.DeedsScreen
import com.ramadanplus.ui.home.HomeScreen
import com.ramadanplus.ui.worship.PrayerTimesScreen

/**
 * The screens the navigation shell opens. Each top-level destination has its own composable here,
 * and each one is the real screen: the home glance, the prayer times, the worship loop. A tab that
 * has nothing real behind it yet is not drawn as an empty control.
 */

/**
 * The worship tab opens on the prayer times, which are real and computed on the device. The adhkar
 * and the tasbih are still to come and are not drawn as empty controls.
 */
@Composable
fun WorshipScreen() = PrayerTimesScreen()

/**
 * The challenges tab opens on the worship loop: the day's deed, the Fajr record with its run and
 * badges, and the points those earn. Group challenges are still to come and are not drawn.
 */
@Composable
fun ChallengesScreen() = DeedsScreen()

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
