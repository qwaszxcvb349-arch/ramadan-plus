package com.ramadanplus.chat

import com.ramadanplus.ui.chat.ChatRowSwipe
import com.ramadanplus.ui.chat.ChatSwipeAction
import com.ramadanplus.ui.chat.ChatSwipeGeometry
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The two detents, at their boundaries.
 *
 * A threshold bug here is the kind that loses data quietly: a drag meant for mute that lands one
 * pixel short of the second detent archives the conversation instead. So the boundaries are pinned
 * exactly, both ways, and the unfinished drag is checked to do nothing at all.
 */
class ChatSwipeGeometryTest {

    private val towardStart = ChatRowSwipe.first
    private val towardEnd = ChatRowSwipe.second

    private fun decide(offset: Float) =
        ChatSwipeGeometry.actionFor(offset, towardStart, towardEnd)

    @Test
    fun aDragThatNeverReachesTheFirstDetentDecidesNothing() {
        assertEquals(ChatSwipeAction.None, decide(0f))
        assertEquals(ChatSwipeAction.None, decide(40f))
        assertEquals(ChatSwipeAction.None, decide(-75.9f))
    }

    @Test
    fun theFirstDetentIsTheFirstActionOnEachSide() {
        assertEquals(ChatSwipeAction.Unread, decide(76f))
        assertEquals(ChatSwipeAction.Unread, decide(120f))
        assertEquals(ChatSwipeAction.Archive, decide(-76f))
        assertEquals(ChatSwipeAction.Archive, decide(-120f))
    }

    @Test
    fun theSecondDetentIsTheSecondActionOnEachSide() {
        assertEquals(ChatSwipeAction.Pin, decide(148f))
        assertEquals(ChatSwipeAction.Pin, decide(176f))
        assertEquals(ChatSwipeAction.Mute, decide(-148f))
        assertEquals(ChatSwipeAction.Mute, decide(-176f))
    }

    @Test
    fun pullingPastTheEndStaysOnTheSecondActionRatherThanFallingBack() {
        // Beyond the maximum travel the row cannot move further, and the action must not flip to
        // "nothing" because the number grew past a limit the finger could not reach.
        assertEquals(ChatSwipeAction.Mute, decide(-400f))
        assertEquals(ChatSwipeAction.Pin, decide(400f))
    }

    @Test
    fun aDirectionWithOnlyOneActionNeverInventsASecond() {
        val single = listOf(ChatSwipeAction.Archive)
        assertEquals(
            ChatSwipeAction.None,
            ChatSwipeGeometry.actionFor(-160f, emptyList(), single),
        )
        assertEquals(
            ChatSwipeAction.Archive,
            ChatSwipeGeometry.actionFor(-80f, emptyList(), single),
        )
    }

    @Test
    fun theSettledDistanceMatchesTheAction() {
        assertEquals(0f, ChatSwipeGeometry.settledAt(ChatSwipeAction.None, towardStart), 0.01f)
        assertEquals(
            ChatSwipeGeometry.DETENT_ONE,
            ChatSwipeGeometry.settledAt(ChatSwipeAction.Unread, towardStart),
            0.01f,
        )
        assertEquals(
            ChatSwipeGeometry.DETENT_TWO,
            ChatSwipeGeometry.settledAt(ChatSwipeAction.Pin, towardStart),
            0.01f,
        )
    }
}
