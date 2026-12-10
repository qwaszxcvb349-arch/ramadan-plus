package com.ramadanplus

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ramadanplus.core.prayer.PrayerName
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The worship tab: today's times for a city, the next prayer counting down, and the city choice. */
@RunWith(AndroidJUnit4::class)
class PrayerTimesTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun theWorshipTabShowsTodaysTimesAndTheNextPrayer() {
        rule.onNodeWithTag("tab_worship").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("screen_prayer_times").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("prayer_next").assertExists()
        rule.onNodeWithTag("prayer_countdown").assertExists()
        PrayerName.entries.forEach { prayer ->
            rule.onNodeWithTag("prayer_time_${prayer.name}").assertExists()
        }
    }

    @Test
    fun choosingAnotherCityChangesTheScreen() {
        rule.onNodeWithTag("tab_worship").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("prayer_city").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("prayer_city").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("city_qena").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("city_qena").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("المدينة: قنا").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("المدينة: قنا").assertExists()
        rule.onNodeWithTag("prayer_time_FAJR").assertExists()
    }
}
