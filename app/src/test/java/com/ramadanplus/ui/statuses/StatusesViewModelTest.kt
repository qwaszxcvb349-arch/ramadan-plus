package com.ramadanplus.ui.statuses

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.api.MediaUpload
import com.ramadanplus.data.api.ServerStatus
import com.ramadanplus.data.api.StatusApi
import com.ramadanplus.data.api.StatusAuthor
import com.ramadanplus.data.model.PublicUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * What the statuses screen does, without a screen.
 *
 * The screen is the server's, so what is worth testing here is the wiring: that a status is posted
 * with the right kind, that a picture is uploaded with purpose=status before it is posted, that a
 * refused post does not leave an uploaded picture behind, and that opening a status tells the server
 * it was seen and re-reads the ring from the server rather than guessing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StatusesViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun status(id: String, body: String? = "نص", seen: Boolean = false) = ServerStatus(
        id = id,
        userId = "u2",
        kind = if (body == null) "image" else "text",
        body = body,
        mediaId = null,
        mediaUrl = null,
        createdAt = "2026-12-12T08:00:00Z",
        expiresAt = "2026-12-13T08:00:00Z",
        seen = seen,
        seenCount = if (seen) 1 else 0,
    )

    private fun author(id: String = "u2", statuses: List<ServerStatus> = listOf(status("s1")), unseen: Int = 1) =
        StatusAuthor(
            user = PublicUser(
                id = id,
                displayName = "صاحب $id",
                username = null,
                avatarUrl = null,
                bio = null,
                level = 1,
                badgesCount = 0,
                isFriend = true,
                friendRequestState = null,
            ),
            statuses = statuses,
            unseenCount = unseen,
            latestAt = "2026-12-12T08:00:00Z",
        )

    @Test
    fun `the seen-by sheet asks the server for that status and keeps the people it named`() =
        runTest(dispatcher) {
            val api = FakeStatuses()
            api.viewers = listOf(
                com.ramadanplus.data.api.StatusViewer(
                    user = PublicUser(
                        id = "u3",
                        displayName = "منى",
                        username = "mona",
                        avatarUrl = null,
                        bio = null,
                        level = 1,
                        badgesCount = 0,
                        isFriend = true,
                        friendRequestState = null,
                    ),
                    seenAt = "2026-12-12T08:05:00Z",
                ),
            )
            val model = StatusesViewModel(api, FakeMedia(), { "u1" })

            model.openViewers("s9")
            advanceUntilIdle()

            assertEquals(listOf("s9"), api.viewersAsked)
            assertEquals("s9", model.state.value.viewersStatusId)
            assertEquals(listOf("منى"), model.state.value.viewers.map { it.user.displayName })
            assertNull(model.state.value.viewersFailed)

            model.closeViewers()
            assertEquals(emptyList<com.ramadanplus.data.api.StatusViewer>(), model.state.value.viewers)
            assertNull(model.state.value.viewersStatusId)
        }

    @Test
    fun `a refused viewers call says so instead of drawing an empty list`() = runTest(dispatcher) {
        val api = FakeStatuses()
        api.viewersFailure = DataError.NotFound("no such status")
        val model = StatusesViewModel(api, FakeMedia(), { "u1" })

        model.openViewers("s9")
        advanceUntilIdle()

        // An empty list would read as "nobody looked", which is a different fact from "the server
        // refused to say", so the failure has to be its own state.
        assertTrue(model.state.value.viewers.isEmpty())
        assertTrue(model.state.value.viewersFailed != null)
    }

    @Test
    fun `choosing only sends the list with the mode, whole`() = runTest(dispatcher) {
        val sent = mutableListOf<Pair<String, List<String>>>()
        val model = StatusesViewModel(
            FakeStatuses(),
            FakeMedia(),
            { "u1" },
            visibilityProvider = { "friends" },
            visibilityListProvider = { emptyList() },
            visibilityWriter = { value, list ->
                sent += value to list
                DataResult.Success(Unit)
            },
        )

        model.setVisibility("only", listOf("usr_a", "usr_b"))
        advanceUntilIdle()

        // One call, with the mode and the list together: the server replaces the list whole, so a
        // mode saved on its own would leave the previous mode's entries in force.
        assertEquals(listOf("only" to listOf("usr_a", "usr_b")), sent)
        assertEquals("only", model.state.value.visibility)
        assertEquals(listOf("usr_a", "usr_b"), model.state.value.visibilityList)
    }

    @Test
    fun `going back to friends clears the list in the same call`() = runTest(dispatcher) {
        val sent = mutableListOf<Pair<String, List<String>>>()
        val model = StatusesViewModel(
            FakeStatuses(),
            FakeMedia(),
            { "u1" },
            visibilityProvider = { "only" },
            visibilityListProvider = { listOf("usr_a") },
            visibilityWriter = { value, list ->
                sent += value to list
                DataResult.Success(Unit)
            },
        )

        model.setVisibility("friends", emptyList())
        advanceUntilIdle()

        assertEquals(listOf("friends" to emptyList<String>()), sent)
        assertEquals(emptyList<String>(), model.state.value.visibilityList)
    }

    private class FakeStatuses(
        var feed: List<StatusAuthor> = emptyList(),
        var mine: List<ServerStatus> = listOf(),
        var postFailure: DataError? = null,
    ) : StatusApi {
        val postedTexts = mutableListOf<String>()
        val postedImages = mutableListOf<String>()
        val seen = mutableListOf<String>()
        val deleted = mutableListOf<String>()
        var feedCalls = 0
        val viewersAsked = mutableListOf<String>()
        var viewers: List<com.ramadanplus.data.api.StatusViewer> = emptyList()
        var viewersFailure: DataError? = null

        override suspend fun postText(body: String): DataResult<ServerStatus> {
            postFailure?.let { return DataResult.Failure(it) }
            postedTexts += body
            return DataResult.Success(ServerStatus("new", "u1", "text", body, null, null, null, null, false, 0))
        }

        override suspend fun postImage(mediaId: String): DataResult<ServerStatus> {
            postFailure?.let { return DataResult.Failure(it) }
            postedImages += mediaId
            return DataResult.Success(ServerStatus("new", "u1", "image", null, mediaId, null, null, null, false, 0))
        }

        override suspend fun feed(): DataResult<List<StatusAuthor>> {
            feedCalls += 1
            return DataResult.Success(feed)
        }

        override suspend fun author(userId: String): DataResult<List<ServerStatus>> =
            DataResult.Success(feed.firstOrNull { it.user.id == userId }?.statuses ?: mine)

        override suspend fun viewers(
            statusId: String,
            cursor: String?,
            limit: Int,
        ): DataResult<com.ramadanplus.data.model.Page<com.ramadanplus.data.api.StatusViewer>> {
            viewersAsked += statusId
            viewersFailure?.let { return DataResult.Failure(it) }
            return DataResult.Success(com.ramadanplus.data.model.Page(viewers, nextCursor = null))
        }

        override suspend fun markSeen(statusId: String): DataResult<Unit> {
            seen += statusId
            return DataResult.Success(Unit)
        }

        override suspend fun delete(statusId: String): DataResult<Unit> {
            deleted += statusId
            return DataResult.Success(Unit)
        }
    }

    private class FakeMedia : MediaApi {
        val uploads = mutableListOf<String?>()
        val deletions = mutableListOf<String>()
        var failure: DataError? = null

        override suspend fun upload(
            kind: String,
            mimeType: String,
            fileName: String,
            bytes: ByteArray,
            purpose: String?,
        ): DataResult<MediaUpload> {
            uploads += purpose
            failure?.let { return DataResult.Failure(it) }
            return DataResult.Success(
                MediaUpload(id = "med_1", kind = kind, mimeType = mimeType, byteSize = bytes.size, url = "https://h/media/med_1"),
            )
        }

        override suspend fun download(url: String): DataResult<ByteArray> = DataResult.Success(ByteArray(0))

        override suspend fun delete(mediaId: String): DataResult<Unit> {
            deletions += mediaId
            return DataResult.Success(Unit)
        }
    }

    @Test
    fun `loading fills the tray and marks my own`() = runTest(dispatcher) {
        val api = FakeStatuses(feed = listOf(author("u2"), author("u1")))
        val model = StatusesViewModel(api, FakeMedia(), { "u1" })

        model.load()
        advanceUntilIdle()

        assertEquals(2, model.state.value.trays.size)
        assertEquals("u1", model.state.value.myUserId)
        assertEquals("u1", model.state.value.myTray?.user?.id)
        assertEquals(1, model.state.value.others.size)
    }

    @Test
    fun `posting text sends the text and re-reads the tray`() = runTest(dispatcher) {
        val api = FakeStatuses()
        val model = StatusesViewModel(api, FakeMedia(), { "u1" })

        model.postText("  الحمد لله  ")
        advanceUntilIdle()

        assertEquals(listOf("الحمد لله"), api.postedTexts)
        // One re-read after the post: the tray is the server's, so it is fetched again rather than
        // patched on the phone.
        assertEquals(1, api.feedCalls)
        assertTrue(model.state.value.message!!.contains("اتنشرت"))
    }

    @Test
    fun `a picture is uploaded with purpose status before it is posted`() = runTest(dispatcher) {
        val api = FakeStatuses()
        val media = FakeMedia()
        val model = StatusesViewModel(api, media, { "u1" })
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + ByteArray(8)

        model.postImage(png, "image/png")
        advanceUntilIdle()

        assertEquals(listOf(StatusesViewModel.PURPOSE_STATUS), media.uploads)
        assertEquals(listOf("med_1"), api.postedImages)
    }

    @Test
    fun `a refused post deletes the picture it uploaded`() = runTest(dispatcher) {
        val api = FakeStatuses(postFailure = DataError.Validation("kind refused"))
        val media = FakeMedia()
        val model = StatusesViewModel(api, media, { "u1" })
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + ByteArray(8)

        model.postImage(png, "image/png")
        advanceUntilIdle()

        assertEquals(listOf("med_1"), media.deletions)
        assertTrue(model.state.value.messageIsError)
    }

    @Test
    fun `opening a status marks it seen and re-reads the ring`() = runTest(dispatcher) {
        val api = FakeStatuses(feed = listOf(author("u2", listOf(status("s1"), status("s2")))))
        val model = StatusesViewModel(api, FakeMedia(), { "u1" })

        model.open(author("u2", listOf(status("s1"), status("s2"))))
        advanceUntilIdle()

        assertEquals(listOf("s1"), api.seen)
        assertEquals(0, model.state.value.index)
        assertEquals("s1", model.state.value.watchingNow?.id)

        model.next()
        advanceUntilIdle()
        assertEquals(1, model.state.value.index)
        assertEquals(listOf("s1", "s2"), api.seen)
    }

    @Test
    fun `deleting the watched status closes the viewer and re-reads the tray`() = runTest(dispatcher) {
        val api = FakeStatuses(feed = listOf(author("u1", listOf(status("s1")))))
        val model = StatusesViewModel(api, FakeMedia(), { "u1" })
        model.load()
        advanceUntilIdle()

        model.open(author("u1", listOf(status("s1"))))
        advanceUntilIdle()
        model.deleteWatched()
        advanceUntilIdle()

        assertEquals(listOf("s1"), api.deleted)
        assertNull(model.state.value.watching)
        assertTrue(model.state.value.watchingStatuses.isEmpty())
    }
}
