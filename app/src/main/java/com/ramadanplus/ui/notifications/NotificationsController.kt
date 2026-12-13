package com.ramadanplus.ui.notifications

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi

/**
 * Reads the conversations the notification screen draws, and turns them into one state.
 *
 * It holds no Android and no coroutine scope, the way `ChatListController` does not: the work is a
 * suspend function the screen calls from its own effect, and a plain JVM test can hand it a fake
 * [ChatApi] and read the state back.
 *
 * One page is read. The list is ordered by the last message time on the server, so the first page
 * is the newest activity - which is what a notification screen shows - and the rest is one quiet
 * line telling the person where the older ones are, rather than a control the doc does not draw.
 */
class NotificationsController(private val api: ChatApi) {

    suspend fun load(): NoticesUiState = when (val answer = api.conversations()) {
        is DataResult.Success -> {
            val cards = Notices.cards(answer.value.items)
            if (cards.isEmpty()) {
                NoticesUiState.Empty
            } else {
                NoticesUiState.Ready(cards = cards, hasOlder = answer.value.nextCursor != null)
            }
        }
        is DataResult.Failure -> NoticesUiState.Failed(answer.error)
    }
}
