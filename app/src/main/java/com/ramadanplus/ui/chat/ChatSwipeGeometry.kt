package com.ramadanplus.ui.chat

/**
 * Where a chat row's swipe lands, as arithmetic (messaging spec §2.3).
 *
 * The gesture has two detents each way and no button drawer: the person drags, a detent clicks, and
 * the action runs on release. That decision is a pure function of the distance dragged, which is why
 * it lives here and is tested: the drawing can be right and the threshold still wrong, and a wrong
 * threshold archives a conversation the person meant to mute.
 *
 * Distances are in dp along the row's own axis. The sign is the direction the row moved: positive is
 * toward the start of a right-to-left row (its right edge, the leading side in Arabic), negative is
 * toward the end. Which physical side that is belongs to the layout, not here.
 */
object ChatSwipeGeometry {

    /** The first detent: archive one way, mark read or unread the other. */
    const val DETENT_ONE: Float = 76f

    /** The second detent: mute one way, pin the other. */
    const val DETENT_TWO: Float = 148f

    /** The furthest the row travels; past this the finger is pulling against nothing. */
    const val MAX_TRAVEL: Float = 176f

    /** How far the row springs back when the drag ends without passing a detent. */
    const val SNAP_BACK_MS: Int = 220

    /**
     * The action a drag of [offsetDp] selects when it is released.
     *
     * [towardStart] and [towardEnd] are the two actions for this row, in the order detent one, detent
     * two. A drag that has not reached detent one does nothing: the row goes back where it was and
     * the conversation is untouched, which is the only safe outcome for a gesture that was not
     * finished.
     */
    fun actionFor(
        offsetDp: Float,
        towardStart: List<ChatSwipeAction>,
        towardEnd: List<ChatSwipeAction>,
    ): ChatSwipeAction {
        val distance = kotlin.math.abs(offsetDp).coerceAtMost(MAX_TRAVEL)
        if (distance < DETENT_ONE) return ChatSwipeAction.None
        val choices = if (offsetDp > 0f) towardStart else towardEnd
        if (distance >= DETENT_TWO) return choices.getOrNull(1) ?: ChatSwipeAction.None
        return choices.getOrNull(0) ?: ChatSwipeAction.None
    }

    /** The distance the row settles at for [action], so the drawing and the decision cannot disagree. */
    fun settledAt(action: ChatSwipeAction, towardStart: List<ChatSwipeAction>): Float = when {
        action == ChatSwipeAction.None -> 0f
        towardStart.indexOf(action) == 1 -> DETENT_TWO
        towardStart.contains(action) -> DETENT_ONE
        else -> -DETENT_ONE
    }
}

/** What a swipe can do to a conversation. [None] is the release that decided nothing. */
enum class ChatSwipeAction { None, Archive, Mute, Unread, Pin }

/** The two directions' actions for a row, in detent order. */
val ChatRowSwipe: Pair<List<ChatSwipeAction>, List<ChatSwipeAction>> =
    listOf(ChatSwipeAction.Unread, ChatSwipeAction.Pin) to
        listOf(ChatSwipeAction.Archive, ChatSwipeAction.Mute)
