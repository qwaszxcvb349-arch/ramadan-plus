package com.ramadanplus

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
        rule.onNodeWithTag("worship_duas").performScrollTo().performClick()
        rule.onNodeWithTag("ramadan_duas_screen").assertExists()
        rule.onNodeWithTag("dua_dua_qadr").assertExists()
        rule.onNodeWithText("اللَّهُمَّ إِنَّكَ عَفُوٌّ كَرِيمٌ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي").assertExists()

        rule.onNodeWithTag("worship_hadith").performScrollTo().performClick()
        rule.onNodeWithTag("hadith_screen").assertExists()
        rule.onNodeWithTag("hadith_hadith_ramadan_merit").assertExists()
        rule.onNodeWithText("الدرجة: صحيح").assertExists()
    }

    @Test
    fun tasbihTapsPersistInDevicePreferencesAndCanBeReset() {
        rule.onNodeWithTag("tab_worship").performClick()
        rule.onNodeWithTag("worship_tasbih").performScrollTo().performClick()
        rule.onNodeWithTag("tasbih_count").assertTextContains("٠")
        rule.onNodeWithTag("tasbih_increment").performClick()
        rule.onNodeWithTag("tasbih_count").assertTextContains("١")
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("tab_worship").performClick()
        rule.onNodeWithTag("worship_tasbih").performScrollTo().performClick()
        rule.onNodeWithTag("tasbih_count").assertTextContains("١")
        rule.onNodeWithTag("tasbih_reset").performClick()
        rule.onNodeWithTag("tasbih_count").assertTextContains("٠")
    }

    @Test
    fun favoritesPersistAndAppearOnFavoritesScreen() {
        rule.onNodeWithTag("tab_worship").performClick()
        rule.onNodeWithTag("worship_duas").performScrollTo().performClick()
        rule.onNodeWithTag("favorite_dua_qadr").performClick()
        rule.onNodeWithTag("worship_favorites").performScrollTo().performClick()
        rule.onNodeWithTag("favorites_screen").assertExists()
        rule.onNodeWithTag("saved_dua_dua_qadr").assertExists()
    }
}
