package com.ramadanplus

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Loads the Quran screen on a real device/emulator and proves the bundled Tanzil text is
 * readable from the APK's assets: 114 surahs and Al-Fatiha at the top.
 */
@RunWith(AndroidJUnit4::class)
class QuranScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun quranTabShowsTheThreeModesFirst() {
        rule.onNodeWithTag("tab_quran").performClick()
        rule.onNodeWithTag("mode_reading").assertExists()
        rule.onNodeWithTag("mode_kids").assertExists()
        rule.onNodeWithTag("mode_audio_only").assertExists()
    }

    // The written page used to be reachable only through a deep link the tests use; from inside the
    // app there was no way to it at all.
    // The khatma screen: progress, the juz index, and a juz that opens the page it starts on.
    @Test
    fun theJuzIndexOpensThePageItStartsOn() {
        rule.onNodeWithTag("tab_quran").performClick()
        rule.onNodeWithTag("mode_reading").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("reading_progress").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("reading_progress").assertExists()
        rule.onNodeWithTag("index_juzs").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("juz_1").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("juz_1").performClick()
        rule.waitUntil(timeoutMillis = 15_000) {
            rule.onAllNodesWithTag("screen_mushaf_page").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("screen_mushaf_page").assertExists()
    }

    @Test
    fun theWrittenPageOpensFromInsideTheApp() {
        rule.onNodeWithTag("tab_quran").performClick()
        rule.onNodeWithTag("mode_reading").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("open_mushaf_page").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("open_mushaf_page").performClick()
        rule.onNodeWithTag("page_picker_field").performTextInput("3")
        // The button is only enabled once the field names a page, and a click on a disabled button is
        // a no-op: the 19:44 run then waited fifteen seconds for a page that had never been asked
        // for. So the enabled state is asserted first, and the dialog is waited out, which turns a
        // silent timeout into a failure that names the step it died on.
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithTag("page_picker_open")
                .fetchSemanticsNodes()
                .any { node -> node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Disabled) == null }
        }
        rule.onNodeWithTag("page_picker_open").performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithTag("page_picker_field").fetchSemanticsNodes().isEmpty()
        }
        rule.waitUntil(timeoutMillis = 15_000) {
            rule.onAllNodesWithTag("screen_mushaf_page").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("screen_mushaf_page").assertExists()
    }

    // Kids mode used to be a screen that said it was not built. It is the written page now, with
    // the recitation on, and it starts on the teaching recitation.
    @Test
    fun kidsModeAsksForTheReciterThenOpensTheWrittenPage() {
        rule.onNodeWithTag("tab_quran").performClick()
        rule.onNodeWithTag("mode_kids").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("screen_reciter_picker").fetchSemanticsNodes().isNotEmpty()
        }
        // The list is lazy, so the row is filtered into existence before it can be tapped.
        rule.onNodeWithTag("reciter_search").performTextInput("الحصري")
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("reciter_husary_muallim").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("reciter_husary_muallim").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("surah_1").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("surah_1").performClick()
        rule.waitUntil(timeoutMillis = 15_000) {
            rule.onAllNodesWithTag("screen_mushaf_page").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("kids_repeat").assertExists()
        rule.onNodeWithTag("kids_repeat_after_me").assertExists()
        rule.onNodeWithTag("kids_repeat_after_me").performClick()
        rule.onNodeWithTag("kids_repeat_hint").assertExists()
        // The player is a process singleton, so the gap is switched back off before the test ends
        // rather than left on for whatever runs next.
        rule.onNodeWithTag("kids_repeat_after_me").performClick()
    }

    @Test
    fun quranTabShowsTheBundledMushafIndex() {
        rule.onNodeWithTag("tab_quran").performClick()
        // Reading mode has no reciter, so it goes straight to the index.
        rule.onNodeWithTag("mode_reading").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("المصحف — 114 سورة").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("المصحف — 114 سورة").assertExists()
        rule.onNodeWithText("الفاتحة").assertExists()
    }

    /**
     * The mode is remembered across launches, which is what he asked for and is exactly why the suite
     * has to reset it: a test that walks into وضع واتساب leaves the app there for every test that runs
     * after it, and those tests then fail looking for the religious bar. That is what "19 failures,
     * Failed to inject touch input" was - the node it could not find was `tab_whatsapp`, because the
     * bar on screen was the messaging bar.
     */
    companion object {
        @JvmStatic
        @org.junit.BeforeClass
        fun startOnTheReligiousSide() {
            com.ramadanplus.ui.nav.AppModeStore.write(
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext,
                com.ramadanplus.ui.nav.AppMode.Religious,
            )
        }
    }

}
