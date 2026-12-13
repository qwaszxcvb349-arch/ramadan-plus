package com.ramadanplus.ui.friends

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.model.FriendAcceptance
import com.ramadanplus.data.model.FriendRequest
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.model.CreateReport
import com.ramadanplus.data.model.ReportReason
import com.ramadanplus.data.model.ReportTargetType
import com.ramadanplus.data.model.FriendsShareType
import com.ramadanplus.data.json.JsonValue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The friends screen's behaviour against the contract's own in-memory implementation.
 *
 * These go through [FriendsApi] the same way the screen does - no mocking of the thing under test,
 * and no assertion that would still pass with the screen deleted: each one sets up accounts, calls
 * the controller the screen calls, and then reads the lists the screen draws.
 */
class FriendsControllerTest {

    private class Session(val backend: InMemoryBackend, val meId: String) {
        val controller: FriendsController get() = FriendsController(backend.friends)
    }

    private fun signedIn(displayName: String = "أحمد", username: String? = "ahmed_28"): Session {
        val backend = InMemoryBackend()
        val me = backend.addAccount(displayName, username = username)
        backend.signInAs(me.id)
        return Session(backend, me.id)
    }

    /** A second person who sends me a request, then leaves the session as me. */
    private fun Session.withIncomingRequest(fromUsername: String = "mona"): String {
        val other = backend.addAccount("منى", username = fromUsername)
        backend.signInAs(other.id)
        val sent = runBlocking { backend.friends.request(username = "ahmed_28") }
        check(sent is DataResult.Success) { "the request was not created: $sent" }
        backend.signInAs(meId)
        return (sent as DataResult.Success).value.id
    }

    @Test
    fun anAccountWithNobodyInItSaysSoInsteadOfShowingARow() = runBlocking {
        val session = signedIn()
        val update = session.controller.load()
        assertTrue(update.view.friends.isEmpty())
        assertTrue(update.view.incoming.isEmpty())
        assertTrue(update.view.outgoing.isEmpty())
        assertTrue("no friends is the empty state, not a problem", update.view.isEmpty)
        assertNull(update.view.problemAr)
        assertFalse(update.failed)
    }

    @Test
    fun theFriendsListIsTheServersAnswer() = runBlocking {
        val session = signedIn()
        val mona = session.backend.addAccount("منى", username = "mona")
        session.backend.befriend(session.meId, mona.id)

        val update = session.controller.load()
        assertEquals(1, update.view.friends.size)
        assertEquals("منى", update.view.friends.single().displayName)
        assertFalse(update.view.isEmpty)
    }

    @Test
    fun aRequestISendShowsAsOutgoingAndOnlyThenSaysItWasSent() = runBlocking {
        val session = signedIn()
        session.backend.addAccount("منى", username = "mona")

        val update = session.controller.add("mona", AddKind.USERNAME)
        assertFalse("a refused call must not read as sent", update.failed)
        assertEquals("أُرسل طلب الصداقة.", update.messageAr)
        assertEquals(1, update.view.outgoing.size)
        assertEquals("منى", update.view.outgoing.single().otherUser?.displayName)
        assertTrue("an outgoing request is not a friend yet", update.view.friends.isEmpty())
    }

    @Test
    fun acceptingAnIncomingRequestMakesAFriendAndHandsBackTheConversation() = runBlocking {
        val session = signedIn()
        val requestId = session.withIncomingRequest()

        val loaded = session.controller.load()
        assertEquals(1, loaded.view.incoming.size)
        assertEquals("منى", loaded.view.incoming.single().otherUser?.displayName)

        val accepted = session.controller.accept(requestId)
        assertFalse(accepted.failed)
        assertEquals(1, accepted.view.friends.size)
        assertEquals("منى", accepted.view.friends.single().displayName)
        assertTrue("the request is no longer pending", accepted.view.incoming.isEmpty())
        assertNotNull("accepting is what creates the thread", accepted.conversationId)
        assertEquals(
            session.backend.conversationBetween(session.meId, accepted.view.friends.single().id),
            accepted.conversationId,
        )
    }

    @Test
    fun decliningLeavesThemOutOfTheFriendList() = runBlocking {
        val session = signedIn()
        val requestId = session.withIncomingRequest()

        val declined = session.controller.decline(requestId)
        assertFalse(declined.failed)
        assertTrue(declined.view.incoming.isEmpty())
        assertTrue("a declined request never becomes a friendship", declined.view.friends.isEmpty())
        assertEquals("رُفض الطلب.", declined.messageAr)
    }

    @Test
    fun removingAFriendTakesThemOffTheListAndSaysTheThreadStays() = runBlocking {
        val session = signedIn()
        val mona = session.backend.addAccount("منى", username = "mona")
        session.backend.befriend(session.meId, mona.id)

        val removed = session.controller.remove(mona.id, "منى")
        assertFalse(removed.failed)
        assertTrue(removed.view.friends.isEmpty())
        assertTrue("the removal must not promise the conversation is gone", removed.messageAr!!.contains("تبقى المحادثة"))
    }

    @Test
    fun blockingRemovesFriendshipAndPreventsThemReappearingInSearchOrFriends() = runBlocking {
        val session = signedIn()
        val mona = session.backend.addAccount("منى", username = "mona")
        session.backend.befriend(session.meId, mona.id)
        val blocked = session.controller.block(mona.id, mona.displayName)
        assertFalse(blocked.failed)
        assertTrue(blocked.view.friends.isEmpty())
        assertTrue(blocked.messageAr!!.contains("حظرت"))
        assertTrue("server records the block", "${session.meId}|${mona.id}" in session.backend.blockedUsers)
        assertEquals("forbidden", session.backend.chat.directConversation(mona.id).let { (it as DataResult.Failure).error.code })
    }

    @Test
    fun aBlockIsVisibleAndCanBeLifted() = runBlocking {
        val session = signedIn()
        val mona = session.backend.addAccount("منى", username = "mona")
        session.backend.befriend(session.meId, mona.id)
        session.controller.block(mona.id, mona.displayName)

        // Blocking used to be a one-way door: nothing listed who was blocked and nothing could lift
        // it. The list is the way back.
        val afterBlock = session.controller.load()
        assertEquals(listOf(mona.id), afterBlock.view.blocked.map { it.id })

        val lifted = session.controller.unblock(mona.id, mona.displayName)
        assertFalse(lifted.failed)
        assertTrue("the block is gone on the server", "${session.meId}|${mona.id}" !in session.backend.blockedUsers)
        assertTrue("and it is gone from the list the screen draws", lifted.view.blocked.isEmpty())
        assertTrue(
            "the confirmation says the friendship does not come back by itself",
            lifted.messageAr!!.contains("الصداقة مش راجعة"),
        )
        assertTrue("a lifted block is not a friendship", lifted.view.friends.isEmpty())
    }

    @Test
    fun liftingABlockThatIsNotThereIsReportedRatherThanSilentlyIgnored() = runBlocking {
        val session = signedIn()
        val mona = session.backend.addAccount("منى", username = "mona")

        val lifted = session.controller.unblock(mona.id, mona.displayName)

        assertTrue(lifted.failed)
        assertFalse(lifted.messageAr.isNullOrBlank())
    }

    @Test
    fun sharingUsesOnlyAConversationThePersonAlreadyHasAndSendsTypedKhatma() = runBlocking {
        val session = signedIn()
        val empty = session.controller.shareConversations()
        assertTrue((empty as DataResult.Success).value.isEmpty())
        val mona = session.backend.addAccount("منى", username = "mona")
        session.backend.befriend(session.meId, mona.id)
        val existing = session.backend.conversationBetween(session.meId, mona.id)!!
        val choices = session.controller.shareConversations()
        assertEquals(existing, (choices as DataResult.Success).value.single().id)
        val sent = session.controller.share(existing, FriendsShareType.KHATMA, "تقدم ختمتي", emptyMap())
        assertEquals("khatma_share", (sent as DataResult.Success).value.type)
        assertEquals(1, session.backend.messagesIn(existing).size)
        assertEquals("تقدم ختمتي", session.backend.messagesIn(existing).single().body)
    }

    @Test
    fun anUnknownUsernameIsRefusedInArabicAndChangesNothing() = runBlocking {
        val session = signedIn()
        val update = session.controller.add("لا_يوجد", AddKind.USERNAME)
        assertTrue(update.failed)
        assertEquals("لا يوجد مستخدم بهذا الاسم.", update.messageAr)
        assertTrue(update.view.outgoing.isEmpty())
    }

    @Test
    fun aBlankIdentifierIsRefusedWithoutAskingTheServer() = runBlocking {
        val session = signedIn()
        val update = session.controller.add("   ", AddKind.FRIEND_CODE)
        assertTrue(update.failed)
        assertEquals("اكتب كود الصديق أولًا.", update.messageAr)
        val outgoing = session.backend.friends.requests(incoming = false)
        assertTrue(outgoing is DataResult.Success)
        assertTrue((outgoing as DataResult.Success).value.items.isEmpty())
    }

    @Test
    fun aFriendCodeAddsThePersonItBelongsTo() = runBlocking {
        val session = signedIn()
        val mona = session.backend.addAccount("منى", username = "mona")
        val code = checkNotNull(mona.friendCode) { "a new account always has a friend code" }

        val update = session.controller.add(code, AddKind.FRIEND_CODE)
        assertFalse(update.failed)
        assertEquals(1, update.view.outgoing.size)
        assertEquals("منى", update.view.outgoing.single().otherUser?.displayName)
    }

    @Test
    fun askingSomeoneWhoIsAlreadyAFriendIsRefusedWithTheContractsConflict() = runBlocking {
        val session = signedIn()
        val mona = session.backend.addAccount("منى", username = "mona")
        session.backend.befriend(session.meId, mona.id)

        val update = session.controller.add("mona", AddKind.USERNAME)
        assertTrue(update.failed)
        assertEquals("أنتما صديقان بالفعل، أو يوجد طلب معلّق بينكما.", update.messageAr)
    }

    @Test
    fun aFailedLoadDrawsTheRealErrorRatherThanAnEmptyListThatLooksLikeNoFriends() = runBlocking {
        val controller = FriendsController(UnreachableFriends)
        val update = controller.load()
        assertTrue(update.failed)
        assertFalse("an unreachable server is not 'you have no friends'", update.view.isEmpty)
        assertEquals("لا يوجد اتصال بالخادم. تحقّق من الإنترنت وحاول مرة أخرى.", update.view.problemAr)
    }

    @Test
    fun notConfiguredIsDrawnAsItsOwnSentenceBecauseThatIsTheStateTheAppIsIn() = runBlocking {
        val controller = FriendsController(NotConfiguredFriends)
        val update = controller.load()
        assertEquals("لم يُضبط عنوان الخادم بعد، فلا يمكن تحميل الأصدقاء الآن.", update.view.problemAr)
    }

    @Test
    fun aFailedActionKeepsTheListsThatWereAlreadyOnScreen() {
        val friend = PublicUser("u1", "منى", "mona", null, null, 3, 2, true, null)
        val shown = FriendsView(friends = listOf(friend))
        val failed = FriendsUpdate(view = FriendsView(), messageAr = "لا يوجد اتصال بالخادم. تحقّق من الإنترنت وحاول مرة أخرى.", failed = true)

        val after = shown.after(failed)
        assertEquals("the friend must not vanish because a button failed", 1, after.friends.size)
        assertEquals(failed.messageAr, after.problemAr)
        assertFalse(after.isEmpty)
    }

    @Test
    fun figuresAndTheDetailLineAreArabic() {
        val friend = PublicUser("u1", "منى", "mona", null, null, 3, 12, true, null)
        assertEquals("٣", arabicFigures(3))
        assertEquals("١٢", arabicFigures(12))
        assertEquals("المستوى ٣ · ١٢ أوسمة", friendDetailAr(friend))
        // The isolates are the fix, not decoration: without them the "@" is moved to the far end
        // of a right-to-left line and the handle reads "mona@" on the screen.
        assertEquals("\u2066@mona\u2069", friendHandleAr(friend))
        assertNull(friendHandleAr(friend.copy(username = " ")))
        assertEquals(
            "a request with no account attached still has a name",
            "مستخدم",
            requestNameAr(FriendRequest("r1", "pending", "incoming", null, null, null, null, null)),
        )
    }
}

/** Every call fails as if the phone had no network. */
private object UnreachableFriends : FriendsApi {
    private fun <T> fail(): DataResult<T> = DataResult.Failure(DataError.Transport("no route to host"))
    override suspend fun request(username: String?, friendCode: String?, userId: String?, message: String?) = fail<FriendRequest>()
    override suspend fun requests(incoming: Boolean, cursor: String?) = fail<Page<FriendRequest>>()
    override suspend fun accept(requestId: String) = fail<FriendAcceptance>()
    override suspend fun decline(requestId: String) = fail<Unit>()
    override suspend fun friends(cursor: String?) = fail<Page<PublicUser>>()
    override suspend fun remove(userId: String) = fail<Unit>()
}

/** Every call fails as the app does today, before the host is wired. */
private object NotConfiguredFriends : FriendsApi {
    private fun <T> fail(): DataResult<T> = DataResult.Failure(DataError.NotConfigured("friends"))
    override suspend fun request(username: String?, friendCode: String?, userId: String?, message: String?) = fail<FriendRequest>()
    override suspend fun requests(incoming: Boolean, cursor: String?) = fail<Page<FriendRequest>>()
    override suspend fun accept(requestId: String) = fail<FriendAcceptance>()
    override suspend fun decline(requestId: String) = fail<Unit>()
    override suspend fun friends(cursor: String?) = fail<Page<PublicUser>>()
    override suspend fun remove(userId: String) = fail<Unit>()
}
