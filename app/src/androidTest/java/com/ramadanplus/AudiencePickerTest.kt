package com.ramadanplus

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ramadanplus.core.design.RamadanPlusTheme
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.model.FriendAcceptance
import com.ramadanplus.data.model.FriendRequest
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.ui.statuses.AudiencePickerDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The people list behind the two audience modes the server keeps.
 *
 * What matters here is that the picker never invents an audience: it opens on the ids the server
 * last confirmed, and it saves the whole list in one call rather than on every tick. A half-chosen
 * list written to the server would be an audience the person never chose.
 */
@RunWith(AndroidJUnit4::class)
class AudiencePickerTest {

    @get:Rule
    val rule = createComposeRule()

    private fun person(id: String, name: String) = PublicUser(
        id = id,
        displayName = name,
        username = null,
        avatarUrl = null,
        bio = null,
        level = 1,
        badgesCount = 0,
        isFriend = true,
        friendRequestState = null,
    )

    private class FakeFriends(
        val items: List<PublicUser> = emptyList(),
        val failure: DataError? = null,
    ) : FriendsApi {
        override suspend fun request(
            username: String?,
            friendCode: String?,
            userId: String?,
            message: String?,
        ): DataResult<FriendRequest> = DataResult.Failure(DataError.NotFound("unused"))

        override suspend fun requests(
            incoming: Boolean,
            cursor: String?,
        ): DataResult<Page<FriendRequest>> = DataResult.Success(Page(emptyList(), null))

        override suspend fun accept(requestId: String): DataResult<FriendAcceptance> =
            DataResult.Failure(DataError.NotFound("unused"))

        override suspend fun decline(requestId: String): DataResult<Unit> =
            DataResult.Success(Unit)

        override suspend fun friends(cursor: String?): DataResult<Page<PublicUser>> {
            failure?.let { return DataResult.Failure(it) }
            return DataResult.Success(Page(items, null))
        }

        override suspend fun remove(userId: String): DataResult<Unit> = DataResult.Success(Unit)

    }

    private fun draw(
        friends: FriendsApi,
        chosen: List<String> = emptyList(),
        onSave: (List<String>) -> Unit = {},
    ) {
        rule.setContent {
            RamadanPlusTheme {
                AudiencePickerDialog(
                    mode = "only",
                    chosen = chosen,
                    friends = friends,
                    busy = false,
                    onSave = onSave,
                    onDismiss = {},
                )
            }
        }
    }

    @Test
    fun theFriendsAreListedAndTheConfirmedOnesStartTicked() {
        draw(FakeFriends(listOf(person("usr_a", "منى"), person("usr_b", "خالد"))), chosen = listOf("usr_a"))

        rule.onNodeWithTag("audience_picker_row_usr_a").assertExists()
        rule.onNodeWithTag("audience_picker_row_usr_b").assertExists()
        rule.onNodeWithTag("audience_picker_tick_usr_a").assertExists()
    }

    @Test
    fun savingSendsTheWholeListOnceWithTheTicksThePersonMade() {
        val saved = mutableListOf<List<String>>()
        draw(
            FakeFriends(listOf(person("usr_a", "منى"), person("usr_b", "خالد"))),
            chosen = listOf("usr_a"),
            onSave = { saved += it },
        )

        // Tick the second person and save: one call, both ids, nothing written on the tick itself.
        rule.onNodeWithTag("audience_picker_row_usr_b").performClick()
        assertEquals(emptyList<List<String>>(), saved)
        rule.onNodeWithTag("audience_picker_save").performClick()

        assertEquals(1, saved.size)
        assertEquals(setOf("usr_a", "usr_b"), saved.single().toSet())
    }

    /**
     * No friends is said in words, and saving still works - because saving nothing is a choice.
     *
     * This case used to assert that «احفظ» was disabled with no friends, and the device run of
     * 22:07 failed on exactly that. The app was right: an empty "only these people" list is what the
     * server stores as «nobody but you», so it is a state a person can deliberately pick, and a
     * disabled button would make it unreachable. What is disabled is the case below - a refused
     * read, where the app does not know the list and must not write one.
     */
    @Test
    fun noFriendsIsSaidInWordsAndSavingNothingIsStillAChoice() {
        val saved = mutableListOf<List<String>>()
        draw(FakeFriends(emptyList()), onSave = { saved += it })

        rule.onNodeWithTag("audience_picker_empty").assertExists()
        rule.onNodeWithTag("audience_picker_save").assertIsEnabled()
        rule.onNodeWithTag("audience_picker_save").performClick()

        assertEquals(1, saved.size)
        assertEquals(emptyList<String>(), saved.single())
    }

    @Test
    fun aRefusedReadSaysWhyInsteadOfAnEmptyList() {
        draw(FakeFriends(failure = DataError.Transport("offline")))

        rule.onNodeWithTag("audience_picker_failed").assertExists()
        rule.onNodeWithTag("audience_picker_save").assertIsNotEnabled()
    }
}
