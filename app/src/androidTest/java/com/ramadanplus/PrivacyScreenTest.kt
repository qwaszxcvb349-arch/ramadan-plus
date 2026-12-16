package com.ramadanplus

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ramadanplus.core.design.RamadanPlusTheme
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.SyncApi
import com.ramadanplus.data.api.SyncRewards
import com.ramadanplus.data.api.SyncSettings
import com.ramadanplus.data.api.SyncSnapshot
import com.ramadanplus.data.model.Counters
import com.ramadanplus.data.model.User
import com.ramadanplus.ui.account.PrivacyScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * الخصوصية on a real device: the two switches, and what a tap sends.
 *
 * The row for this screen rested on a picture of it. A picture shows the switches; it cannot show
 * that flipping one sends the right field and leaves the other alone, which is the rule the client
 * and the server both care about - `updatePrivacy` is a partial update, and a screen that sent the
 * value it happened to be holding would tell the server a choice the person never made.
 */
@RunWith(AndroidJUnit4::class)
class PrivacyScreenTest {

    @get:Rule
    val rule = createComposeRule()

    /** A settings client that answers with the values it was given and records every write. */
    private class FakeSync(
        private val phoneVisible: Boolean? = false,
        private val receipts: Boolean? = true,
        private val writeFails: Boolean = false,
    ) : SyncApi {
        val writes = mutableListOf<Pair<Boolean?, Boolean?>>()

        override suspend fun sync(): DataResult<SyncSnapshot> = DataResult.Success(snapshot())

        override suspend fun updatePrivacy(
            phoneVisibleToFriends: Boolean?,
            readReceipts: Boolean?,
        ): DataResult<Unit> {
            writes += phoneVisibleToFriends to readReceipts
            return if (writeFails) {
                DataResult.Failure(DataError.Transport("offline"))
            } else {
                DataResult.Success(Unit)
            }
        }

        private fun snapshot() = SyncSnapshot(
            me = User(
                id = "u1", displayName = "عينة", username = null, avatarUrl = null, bio = null,
                level = 1, points = 0, pointsToNextLevel = 60, badgesCount = 0,
                friendCode = "ABC123", accountType = "phone", createdAt = "2026-12-15T08:00:00Z",
            ),
            counters = Counters(friends = 0, fajrDays = 0, bookmarks = 0),
            settings = SyncSettings(phoneVisibleToFriends = phoneVisible, readReceipts = receipts),
            progress = null,
            bookmarks = emptyList(),
            bookmarksTotal = 0,
            khatma = null,
            fajrDays = 0,
            daily = emptyList(),
            rewards = SyncRewards(),
            cursor = null,
            serverTime = null,
        )
    }

    private fun draw(sync: SyncApi) {
        rule.setContent {
            RamadanPlusTheme {
                PrivacyScreen(onBack = {}, syncApiOverride = sync)
            }
        }
    }

    @Test
    fun theSwitchesShowTheServersValuesAndEachTapSendsOnlyItsOwnField() {
        val sync = FakeSync(phoneVisible = false, receipts = true)
        draw(sync)

        rule.onNodeWithTag("privacy_phone_visible").assertExists()
        rule.onNodeWithTag("privacy_read_receipts").assertExists()

        // One tap, one field: the number is now visible, and nothing is said about read receipts.
        rule.onNodeWithTag("privacy_phone_visible_switch").performClick()
        assertEquals(listOf<Pair<Boolean?, Boolean?>>(true to null), sync.writes)

        // And the other way round, on the same screen.
        rule.onNodeWithTag("privacy_read_receipts_switch").performClick()
        assertEquals(2, sync.writes.size)
        assertEquals(null to false, sync.writes[1])
    }

    @Test
    fun aRefusedWriteSaysSoInsteadOfMovingTheSwitch() {
        val sync = FakeSync(phoneVisible = false, receipts = true, writeFails = true)
        draw(sync)

        rule.onNodeWithTag("privacy_phone_visible_switch").performClick()

        // The call was made, the server refused, and the screen says it in words.
        assertEquals(1, sync.writes.size)
        rule.onNodeWithTag("privacy_failed").assertExists()
    }
}
