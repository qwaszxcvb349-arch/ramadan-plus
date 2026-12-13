package com.ramadanplus.ui.friends

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.model.FriendRequest
import com.ramadanplus.data.model.CreateReport
import com.ramadanplus.data.model.ReportReceipt
import com.ramadanplus.data.model.ReportReason
import com.ramadanplus.data.model.ReportTargetType
import com.ramadanplus.data.model.FriendsSharePayload
import com.ramadanplus.data.model.FriendsShareType
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser

/**
 * Everything the friends screen shows, in one value.
 *
 * The three lists are kept apart because they are three different decisions for the person reading
 * them: someone already a friend, someone asking to be one, and someone I have asked. Merging them
 * into one "people" list is how a screen ends up offering "accept" on a friend.
 *
 * [problemAr] is null when the last load or action succeeded. It is separate from an empty list on
 * purpose: "we could not reach the server" and "you have no friends" look identical on screen if the
 * failure is swallowed into an empty list, and only one of them is good news.
 */
data class FriendsView(
    val friends: List<PublicUser> = emptyList(),
    val incoming: List<FriendRequest> = emptyList(),
    val outgoing: List<FriendRequest> = emptyList(),
    /** People this account has blocked. A block that cannot be seen cannot be undone. */
    val blocked: List<PublicUser> = emptyList(),
    val problemAr: String? = null,
) {
    /** True only when the server really answered and there was nobody to show. */
    val isEmpty: Boolean
        get() = problemAr == null && friends.isEmpty() && incoming.isEmpty() && outgoing.isEmpty() &&
            blocked.isEmpty()

    val hasRequests: Boolean get() = incoming.isNotEmpty() || outgoing.isNotEmpty()
}

/**
 * What one action produced: the new view, and the one line to show about it.
 *
 * [messageAr] is a confirmation when [failed] is false and a reason when it is true, so the screen
 * never has to decide which of the two a string is.
 */
data class FriendsUpdate(
    val view: FriendsView,
    val messageAr: String? = null,
    val failed: Boolean = false,
    /** Set by [FriendsController.accept]: accepting is what creates the direct conversation. */
    val conversationId: String? = null,
)

/** Which of the three identifiers the add form is carrying. */
enum class AddKind { USERNAME, FRIEND_CODE, USER_ID }

/**
 * The friends screen's behaviour, with no Android in it.
 *
 * It owns no state: every call goes to [FriendsApi], then reads back the three lists from the
 * server, so what the screen shows is what the server says rather than what this process hopes.
 * That is also what makes it testable against the contract's own in-memory implementation, with no
 * device and no mocking of the thing under test.
 *
 * The endpoints are the contract's, through [FriendsApi] and nothing else: `GET /friends`,
 * `GET /friends/requests?direction=`, `POST /friends/requests`,
 * `POST /friends/requests/{id}/accept`, `POST /friends/requests/{id}/decline`,
 * `DELETE /friends/{user_id}`.
 */
class FriendsController(private val friends: FriendsApi) {

    /** Reads the three lists. One failure is enough to say the screen could not be loaded. */
    suspend fun load(): FriendsUpdate {
        val people = friends.friends()
        val incoming = friends.requests(incoming = true)
        val outgoing = friends.requests(incoming = false)
        val blocked = friends.blocked()

        val failure = firstFailure(people, incoming, outgoing, blocked)
        if (failure != null) {
            return FriendsUpdate(view = FriendsView(problemAr = loadProblemAr(failure)), failed = true)
        }
        return FriendsUpdate(
            view = FriendsView(
                friends = people.items(),
                incoming = incoming.items().filter { it.isPending },
                outgoing = outgoing.items().filter { it.isPending },
                blocked = blocked.items(),
            ),
        )
    }

    /**
     * Sends a request. [identifier] is a username or a friend code, and [AddKind] says which, because
     * the contract accepts exactly one of them per call and a blank one is a validation failure the
     * screen should not spend a round trip on.
     */
    suspend fun add(identifier: String, kind: AddKind, message: String? = null): FriendsUpdate {
        val trimmed = identifier.trim()
        if (trimmed.isEmpty()) {
            val what = when (kind) {
                AddKind.USERNAME -> "اسم المستخدم"
                AddKind.FRIEND_CODE -> "كود الصديق"
                AddKind.USER_ID -> "المستخدم"
            }
            return FriendsUpdate(
                view = FriendsView(),
                messageAr = "اكتب $what أولًا.",
                failed = true,
            )
        }
        val result = friends.request(
            username = if (kind == AddKind.USERNAME) trimmed else null,
            friendCode = if (kind == AddKind.FRIEND_CODE) trimmed else null,
            userId = if (kind == AddKind.USER_ID) trimmed else null,
            message = message?.trim()?.takeIf { it.isNotEmpty() },
        )
        if (result is DataResult.Failure) {
            return FriendsUpdate(
                view = FriendsView(),
                messageAr = addProblemAr(result.error, kind),
                failed = true,
            )
        }
        val reloaded = load()
        return reloaded.copy(
            messageAr = "أُرسل طلب الصداقة.",
            failed = false,
        )
    }

    /** Accepting is what makes the friendship and creates the conversation between the two. */
    suspend fun accept(requestId: String): FriendsUpdate {
        val result = friends.accept(requestId)
        if (result is DataResult.Failure) {
            return FriendsUpdate(
                view = FriendsView(),
                messageAr = actionProblemAr(result.error),
                failed = true,
            )
        }
        val accepted = (result as DataResult.Success).value
        return load().copy(
            messageAr = "قبلت صداقة ${accepted.friend.displayName}.",
            failed = false,
            conversationId = accepted.conversationId.takeIf { it.isNotBlank() },
        )
    }

    suspend fun decline(requestId: String): FriendsUpdate {
        val result = friends.decline(requestId)
        if (result is DataResult.Failure) {
            return FriendsUpdate(
                view = FriendsView(),
                messageAr = actionProblemAr(result.error),
                failed = true,
            )
        }
        return load().copy(messageAr = "رُفض الطلب.", failed = false)
    }

    /**
     * Removes a friend. The contract keeps the conversation but blocks sending in it, so the screen
     * says that plainly instead of implying the thread disappears.
     */
    suspend fun remove(userId: String, displayName: String): FriendsUpdate {
        val result = friends.remove(userId)
        if (result is DataResult.Failure) {
            return FriendsUpdate(
                view = FriendsView(),
                messageAr = actionProblemAr(result.error),
                failed = true,
            )
        }
        return load().copy(
            messageAr = "أُزيل ${displayName} من أصدقائك. تبقى المحادثة، لكن الإرسال فيها يتوقف حتى تعودا أصدقاء.",
            failed = false,
        )
    }

    suspend fun block(userId: String, displayName: String): FriendsUpdate {
        val result = friends.block(userId)
        if (result is DataResult.Failure) {
            return FriendsUpdate(FriendsView(), actionProblemAr(result.error), failed = true)
        }
        return load().copy(messageAr = "حظرت $displayName. أُزيلت الصداقة وأي طلب معلّق بينكما.")
    }

    /**
     * Lifts a block. The server drops the block and nothing else: the friendship is not restored, so
     * the screen says what to do next rather than implying the two are friends again.
     */
    suspend fun unblock(userId: String, displayName: String): FriendsUpdate {
        val result = friends.unblock(userId)
        if (result is DataResult.Failure) {
            return FriendsUpdate(FriendsView(), actionProblemAr(result.error), failed = true)
        }
        return load().copy(
            messageAr = "رفعت الحظر عن $displayName. الصداقة مش راجعة لوحدها؛ ابعتله طلب صداقة لو عايز.",
        )
    }

    suspend fun reportUser(userId: String, reason: ReportReason, note: String?): DataResult<ReportReceipt> =
        friends.report(CreateReport(userId, ReportTargetType.USER, reason = reason, note = note))

    suspend fun shareConversations(): DataResult<List<Conversation>> = when (val result = friends.shareConversations()) {
        is DataResult.Success -> DataResult.Success(result.value.items.filter { !it.isGroup })
        is DataResult.Failure -> DataResult.Failure(result.error)
    }

    suspend fun share(conversationId: String, type: FriendsShareType, body: String, metadata: Map<String, com.ramadanplus.data.json.JsonValue>): DataResult<Message> =
        friends.shareToConversation(conversationId, FriendsSharePayload(type, body, metadata))

    private fun <T> DataResult<Page<T>>.items(): List<T> =
        (this as? DataResult.Success)?.value?.items.orEmpty()

    private fun <T> DataResult<T>.error(): DataError? = (this as? DataResult.Failure)?.error

    private fun firstFailure(vararg results: DataResult<*>): DataError? =
        results.firstNotNullOfOrNull { (it as? DataResult.Failure)?.error }
}

/**
 * The Arabic line for a failed load.
 *
 * The codes are the contract's, and each one gets its own sentence: "no connection" and "sign in
 * first" send the person to two different actions, so one generic message would be useless.
 */
internal fun loadProblemAr(error: DataError): String = when (error) {
    is DataError.Unauthorized, is DataError.TokenExpired -> "سجّل الدخول أولًا لعرض أصدقائك."
    is DataError.NotConfigured -> "لم يُضبط عنوان الخادم بعد، فلا يمكن تحميل الأصدقاء الآن."
    is DataError.Transport -> "لا يوجد اتصال بالخادم. تحقّق من الإنترنت وحاول مرة أخرى."
    is DataError.RateLimited -> "طلبات كثيرة في وقت قصير. انتظر قليلًا ثم حاول."
    is DataError.Malformed -> "وصل رد غير مفهوم من الخادم. حاول مرة أخرى."
    else -> "تعذّر تحميل الأصدقاء. حاول مرة أخرى."
}

/** The Arabic line for a refused add, which the person can act on. */
internal fun addProblemAr(error: DataError, kind: AddKind): String = when (error) {
    is DataError.Validation -> when (kind) {
        AddKind.FRIEND_CODE -> "كود الصديق غير صحيح."
        AddKind.USER_ID -> "هذا المستخدم غير صالح للصداقة."
        AddKind.USERNAME -> "اسم المستخدم غير صحيح."
    }
    is DataError.NotFound -> when (kind) {
        AddKind.FRIEND_CODE -> "لا يوجد أحد بهذا الكود."
        AddKind.USER_ID -> "لم يعد هذا المستخدم موجودًا."
        AddKind.USERNAME -> "لا يوجد مستخدم بهذا الاسم."
    }
    is DataError.Conflict -> "أنتما صديقان بالفعل، أو يوجد طلب معلّق بينكما."
    is DataError.RateLimited -> "طلبات كثيرة في وقت قصير. انتظر قليلًا ثم حاول."
    is DataError.Unauthorized, is DataError.TokenExpired -> "سجّل الدخول أولًا."
    is DataError.Transport -> "لا يوجد اتصال بالخادم. تحقّق من الإنترنت وحاول مرة أخرى."
    else -> "تعذّر إرسال الطلب. حاول مرة أخرى."
}

/** The Arabic line for a refused accept, decline or remove. */
internal fun actionProblemAr(error: DataError): String = when (error) {
    is DataError.NotFound -> "لم يعد هذا موجودًا. حدّث القائمة."
    is DataError.Forbidden -> "لا يمكنك فعل ذلك."
    is DataError.Conflict -> "تغيّرت الحالة بالفعل. حدّث القائمة."
    is DataError.RateLimited -> "طلبات كثيرة في وقت قصير. انتظر قليلًا ثم حاول."
    is DataError.Unauthorized, is DataError.TokenExpired -> "سجّل الدخول أولًا."
    is DataError.Transport -> "لا يوجد اتصال بالخادم. تحقّق من الإنترنت وحاول مرة أخرى."
    else -> "تعذّر إتمام الطلب. حاول مرة أخرى."
}

/**
 * A request still waiting for an answer.
 *
 * The list endpoint answers with every request in that direction, answered ones included, and the
 * status is what separates them: without this filter an accepted request would sit on the screen
 * asking to be accepted again for ever.
 */
internal val FriendRequest.isPending: Boolean
    get() = status == null || status == "pending"

/** Arabic-Indic digits, which every figure on this screen uses. */
internal fun arabicFigures(number: Int): String = number.toString().map { digit ->
    when (digit) {
        '0' -> '٠'
        '1' -> '١'
        '2' -> '٢'
        '3' -> '٣'
        '4' -> '٤'
        '5' -> '٥'
        '6' -> '٦'
        '7' -> '٧'
        '8' -> '٨'
        '9' -> '٩'
        else -> digit
    }
}.joinToString("")

/** "المستوى ٣ · ٥ أوسمة" - the one line under a friend's name. */
internal fun friendDetailAr(friend: PublicUser): String =
    "المستوى ${arabicFigures(friend.level)} · ${arabicFigures(friend.badgesCount)} أوسمة"

/**
 * The handle to show, or null when the account has no username.
 *
 * Wrapped in a left-to-right isolate, the way the join code is. Without it the "@" is a neutral
 * character in a right-to-left paragraph, so the bidi algorithm moves it to the far end and the
 * handle reads "sara_q@" on the screen while the data says "@sara_q".
 */
internal fun friendHandleAr(friend: PublicUser): String? =
    friend.username?.takeIf { it.isNotBlank() }?.let { "\u2066@$it\u2069" }

/** A person on a request, which the contract may leave out when the account is gone. */
internal fun requestNameAr(request: FriendRequest): String =
    request.otherUser?.displayName?.takeIf { it.isNotBlank() } ?: "مستخدم"

/**
 * The lists to draw after [update].
 *
 * A failed action must not empty the screen: "we could not send that" is not "you have no friends".
 * On failure the previous lists stay and the reason is added; on success the server's answer
 * replaces everything.
 */
fun FriendsView.after(update: FriendsUpdate): FriendsView =
    if (update.failed) copy(problemAr = update.messageAr ?: problemAr) else update.view
