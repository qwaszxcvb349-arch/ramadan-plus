package com.ramadanplus.ui.statuses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules a status has to obey without a phone: it lives a day, it comes back from storage exactly
 * as it went in, and the tray puts the person's own status first.
 */
class StatusModelsTest {

    private val noon = 1_800_000_000_000L

    private fun post(
        id: String,
        author: String = "friend-1",
        atMs: Long = noon,
        mine: Boolean = false,
        seenAtMs: Long? = null,
        text: String = "hello",
        imageUri: String? = null,
    ) = StatusPost(
        id = id,
        authorId = author,
        authorName = "صاحب $author",
        text = text,
        imageUri = imageUri,
        createdAtMs = atMs,
        seenAtMs = seenAtMs,
        mine = mine,
    )

    @Test
    fun `a status is live for a day and dead a moment after`() {
        val one = post("a")
        assertTrue(StatusExpiry.isLive(one, noon))
        assertTrue(StatusExpiry.isLive(one, noon + StatusExpiry.LIFETIME_MS - 1))
        assertFalse(StatusExpiry.isLive(one, noon + StatusExpiry.LIFETIME_MS))
    }

    @Test
    fun `a status from the future is not live`() {
        assertFalse(
            "a clock that moved backwards must not make a status immortal",
            StatusExpiry.isLive(post("a"), noon - 1),
        )
    }

    @Test
    fun `expired statuses drop out and the rest keep their order`() {
        val posts = listOf(post("old", atMs = noon - StatusExpiry.LIFETIME_MS), post("new", atMs = noon))
        assertEquals(listOf("new"), StatusExpiry.live(posts, noon).map { it.id })
    }

    @Test
    fun `a round trip through storage keeps every field`() {
        val original = post("a", mine = true, text = "نص عربي", imageUri = "file:///photo.jpg")
            .copy(uploaded = true, seenAtMs = null)
        val restored = StatusCodec.decode(StatusCodec.encode(listOf(original)))
        assertEquals(1, restored.size)
        assertEquals(original, restored.first())
    }

    @Test
    fun `a stored status that lost its author or its time is dropped, not invented`() {
        val broken = """[{"id":"a","text":"x"},{"authorId":"b","createdAtMs":1},{"id":"c","authorId":"d","createdAtMs":2}]"""
        val restored = StatusCodec.decode(broken)
        assertEquals("only the complete one survives", listOf("c"), restored.map { it.id })
    }

    @Test
    fun `nothing stored reads as nothing, not as a failure`() {
        assertEquals(emptyList<StatusPost>(), StatusCodec.decode(null))
        assertEquals(emptyList<StatusPost>(), StatusCodec.decode(""))
        assertEquals(emptyList<StatusPost>(), StatusCodec.decode("not json"))
    }

    @Test
    fun `my own tray comes first, then the most recent friend`() {
        val posts = listOf(
            post("friend-old", author = "f1", atMs = noon - 5_000),
            post("friend-new", author = "f2", atMs = noon - 1_000),
            post("mine", author = "me", atMs = noon - 9_000, mine = true),
        )
        assertEquals(listOf("me", "f2", "f1"), statusTrays(posts).map { it.authorId })
    }

    @Test
    fun `a tray is unseen until every friend post in it has been seen`() {
        val unseen = statusTrays(listOf(post("a", author = "f1"), post("b", author = "f1", atMs = noon + 1)))
        assertTrue(unseen.single().hasUnseen)

        val seen = statusTrays(
            listOf(
                post("a", author = "f1", seenAtMs = noon + 10),
                post("b", author = "f1", atMs = noon + 1, seenAtMs = noon + 10),
            ),
        )
        assertFalse(seen.single().hasUnseen)
    }

    @Test
    fun `my own status never counts as unseen`() {
        assertFalse(statusTrays(listOf(post("mine", author = "me", mine = true))).single().hasUnseen)
    }

    @Test
    fun `the viewer walks a person's statuses oldest first`() {
        val tray = statusTrays(
            listOf(post("second", atMs = noon + 2), post("first", atMs = noon + 1)),
        ).single()
        assertEquals(listOf("first", "second"), tray.posts.map { it.id })
    }
}
