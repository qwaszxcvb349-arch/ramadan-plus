package com.ramadanplus.ui.contacts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.CreateReport
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.model.ReportReason
import com.ramadanplus.data.model.ReportTargetType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What the contact page has to say about what just happened.
 *
 * The model keeps a value rather than a sentence: the screen prints it through [ContactsCopy], so
 * the same state reads in Arabic and in English and no Arabic sentence is baked into the data layer.
 */
sealed interface ContactNotice {
    data object Muted : ContactNotice
    data object Unmuted : ContactNotice
    data object Blocked : ContactNotice
    data object Unblocked : ContactNotice
    data object Reported : ContactNotice
    data object FriendRemoved : ContactNotice
    data class Failed(val error: DataError) : ContactNotice
}

/**
 * §32 P1 to P6: one person's page, read from their conversation and written back through the two
 * endpoints that exist.
 *
 * Three of the reference's rows are real here - mute (a conversation setting the server stores),
 * block and report (both `FriendsApi` operations the deployed service answers) - and the rest are
 * drawn as status rows because the service has nothing behind them: there is no shared-media list,
 * no starred-message list, no per-chat disappearing timer and no calls. See the screen for which is
 * which.
 *
 * It is a plain state holder, like `GroupDetailModel`: the screen remembers it, calls [load] once,
 * and reads the state it publishes.
 */
class ContactInfoModel(
    private val chat: ChatApi,
    private val friends: FriendsApi,
    private val conversationId: String,
    private val scope: CoroutineScope,
) {

    var loading by mutableStateOf(true)
        private set

    var loadFailed by mutableStateOf<DataError?>(null)
        private set

    var conversation by mutableStateOf<Conversation?>(null)
        private set

    /**
     * Whether this account has the other one blocked: true, false, or null while it is unknown.
     *
     * Null is a real state and not a failure to draw: the block list is read separately, and when
     * that read fails the row still offers "حظر" and the server's own answer decides what happened.
     */
    var blocked by mutableStateOf<Boolean?>(null)
        private set

    /** True while a write is in flight, so a second tap cannot race the first. */
    var busy by mutableStateOf(false)
        private set

    var notice by mutableStateOf<ContactNotice?>(null)
        private set

    val peer: PublicUser? get() = conversation?.peer

    val muted: Boolean get() = conversation?.muted == true

    /** A page about one person is only about one person: a group conversation gets its own page. */
    val isDirect: Boolean get() = conversation?.isGroup == false

    fun load() {
        scope.launch {
            loading = true
            when (val result = chat.conversation(conversationId)) {
                is DataResult.Success -> {
                    conversation = result.value
                    loadFailed = null
                }

                is DataResult.Failure -> loadFailed = result.error
            }
            loading = false
            loadBlockedState()
        }
    }

    /** Reads whether the other person is already blocked, so the row says what is true. */
    private suspend fun loadBlockedState() {
        val peerId = peer?.id ?: return
        when (val result = friends.blocked()) {
            is DataResult.Success -> blocked = result.value.items.any { it.id == peerId }
            is DataResult.Failure -> blocked = null
        }
    }

    /** §32 P5: the conversation's own mute, which is the one notification setting the server has. */
    fun setMuted(on: Boolean) {
        if (busy) return
        scope.launch {
            busy = true
            when (val result = chat.setSettings(conversationId, muted = on)) {
                is DataResult.Success -> {
                    conversation = result.value
                    notice = if (on) ContactNotice.Muted else ContactNotice.Unmuted
                }

                is DataResult.Failure -> notice = ContactNotice.Failed(result.error)
            }
            busy = false
        }
    }

    /** §32 P6: blocking is the service's own operation, and it also ends the friendship. */
    fun setBlocked(block: Boolean) {
        val peerId = peer?.id ?: return
        if (busy) return
        scope.launch {
            busy = true
            when (val result = if (block) friends.block(peerId) else friends.unblock(peerId)) {
                is DataResult.Success -> {
                    blocked = block
                    notice = if (block) ContactNotice.Blocked else ContactNotice.Unblocked
                }

                is DataResult.Failure -> notice = ContactNotice.Failed(result.error)
            }
            busy = false
        }
    }

    /** §32 P6: the report the service takes, with the reason it accepts. */
    fun report(reason: ReportReason) {
        val peerId = peer?.id ?: return
        if (busy) return
        scope.launch {
            busy = true
            val report = CreateReport(
                targetUserId = peerId,
                targetType = ReportTargetType.USER,
                reason = reason,
            )
            when (val result = friends.report(report)) {
                is DataResult.Success -> notice = ContactNotice.Reported
                is DataResult.Failure -> notice = ContactNotice.Failed(result.error)
            }
            busy = false
        }
    }

    /** The more menu's way out of a friendship. The conversation stays; sending waits for a re-add. */
    fun removeFriend() {
        val peerId = peer?.id ?: return
        if (busy) return
        scope.launch {
            busy = true
            when (val result = friends.remove(peerId)) {
                is DataResult.Success -> notice = ContactNotice.FriendRemoved
                is DataResult.Failure -> notice = ContactNotice.Failed(result.error)
            }
            busy = false
        }
    }

    fun clearNotice() {
        notice = null
    }
}
