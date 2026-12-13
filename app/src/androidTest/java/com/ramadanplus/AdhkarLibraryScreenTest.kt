package com.ramadanplus

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises actual screens and persistent Android preferences, not a substitute repository. */
@RunWith(AndroidJUnit4::class)
class AdhkarLibraryScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun clearFeaturePreferences() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("tasbih_counter", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("adhkar_favorites", android.content.Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun duasAndHadithScreensShowTheirSourcedRecords() {
        rule.onNodeWithTag("tab_worship").performClick()
        // The chip strip is gone from the timetable, so the library pages are reached through the one
        // link at the end of it - the same path a person takes.
        rule.onNodeWithTag("worship_open_more").performScrollTo().performClick()
        rule.onNodeWithTag("worship_card_worship_duas").performScrollTo().performClick()
        rule.onNodeWithTag("ramadan_duas_screen").assertExists()
        rule.onNodeWithTag("dua_dua_qadr").assertExists()
        rule.onNodeWithText("اللَّهُمَّ إِنَّكَ عَفُوٌّ كَرِيمٌ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي").assertExists()

        // No performScrollTo: the back line sits above the page content, in a plain column with no
        // scroll action of its own, so asking it to scroll fails before it ever clicks.
        rule.onNodeWithTag("worship_back_to_sections").performClick()
        rule.onNodeWithTag("worship_card_worship_hadith").performScrollTo().performClick()
        rule.onNodeWithTag("hadith_screen").assertExists()
        rule.onNodeWithTag("hadith_hadith_ramadan_merit").assertExists()
        // The screen lists several authentic reports, so this is "at least one grading is shown",
        // not "exactly one": the first version asserted a single node and failed on a correct screen.
        rule.onAllNodesWithText("الدرجة: صحيح", substring = true).onFirst().assertExists()
    }

    @Test
    fun tasbihTapsPersistInDevicePreferencesAndCanBeReset() {
        rule.onNodeWithTag("tab_worship").performClick()
        rule.onNodeWithTag("worship_open_more").performScrollTo().performClick()
        rule.onNodeWithTag("worship_card_worship_tasbih").performScrollTo().performClick()
        rule.onNodeWithTag("tasbih_count").assertTextContains("٠")
        rule.onNodeWithTag("tasbih_increment").performClick()
        rule.onNodeWithTag("tasbih_count").assertTextContains("١")
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("tab_worship").performClick()
        rule.onNodeWithTag("worship_open_more").performScrollTo().performClick()
        rule.onNodeWithTag("worship_card_worship_tasbih").performScrollTo().performClick()
        rule.onNodeWithTag("tasbih_count").assertTextContains("١")
        rule.onNodeWithTag("tasbih_reset").performClick()
        rule.onNodeWithTag("tasbih_count").assertTextContains("٠")
    }

    @Test
    fun favoritesPersistAndAppearOnFavoritesScreen() {
        rule.onNodeWithTag("tab_worship").performClick()
        // The chip strip is gone from the timetable, so the library pages are reached through the one
        // link at the end of it - the same path a person takes.
        rule.onNodeWithTag("worship_open_more").performScrollTo().performClick()
        rule.onNodeWithTag("worship_card_worship_duas").performScrollTo().performClick()
        rule.onNodeWithTag("favorite_dua_qadr").performClick()
        // Back to the sections grid first: the pages are cards there now, not chips above every page.
        // No performScrollTo: the back line sits above the page content, in a plain column with no
        // scroll action of its own, so asking it to scroll fails before it ever clicks.
        rule.onNodeWithTag("worship_back_to_sections").performClick()
        rule.onNodeWithTag("worship_card_worship_favorites").performScrollTo().performClick()
        rule.onNodeWithTag("favorites_screen").assertExists()
        // The catalogue's own id is `dua_qadr`, and the saved row is tagged from it.
        rule.onNodeWithTag("saved_dua_qadr").assertExists()
    }
}
