package com.ramadanplus

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ramadanplus.core.quran.PrintedPage
import com.ramadanplus.core.quran.PrintedWord
import com.ramadanplus.ui.quran.PrintedPageBody
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tapping a word on the printed page reports the surah and ayah that word belongs to. */
@RunWith(AndroidJUnit4::class)
class PrintedPageTapTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun aTappedWordReportsItsOwnAyah() {
        // Synthetic words: no Quran Foundation text is stored in the repo.
        val page = PrintedPage(
            3,
            mapOf(
                1 to listOf(
                    PrintedWord("aaa", 2, 6, 1, false),
                    PrintedWord("6", 2, 6, 2, true),
                    PrintedWord("bbb", 2, 7, 1, false),
                ),
                2 to listOf(PrintedWord("ccc", 2, 7, 2, false), PrintedWord("7", 2, 7, 3, true)),
            ),
        )
        var tapped: Pair<Int, Int>? = null
        rule.setContent {
            PrintedPageBody(
                page = page,
                slots = emptyMap(),
                playingSurah = 0,
                playingAyah = null,
                onWordTap = { surah, ayah -> tapped = surah to ayah },
            )
        }
        rule.onNodeWithTag("printed_word_2_7_2").performClick()
        assertEquals(2 to 7, tapped)
        rule.onNodeWithTag("printed_word_2_6_1").performClick()
        assertEquals(2 to 6, tapped)
    }
}
