package com.ramadanplus.data

import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.model.JoinOutcome
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryFriendsAndGroupsTest {

    private val backend = InMemoryBackend(clock = { 1_800_000_000_000L })
    private val friends = backend.friends
    private val groups = backend.groups
    private val device = DeviceInfo("dev-1", "OPPO A78")

    @Test
    fun `accepting a request makes a friend and a direct conversation`() = runBlocking {
        val ahmed = backend.addAccount("أحمد", username = "ahmed_92")
        val sara = backend.addAccount("سارة", username = "sara_1")

        backend.signInAs(ahmed.id)
        val request = friends.request(username = "sara_1", message = "رمضان كريم").value()
        assertEquals("pending", request.status)
        assertEquals(ahmed.id, request.fromUserId)
        assertEquals("رمضان كريم", request.message)

        backend.signInAs(sara.id)
        assertEquals(1, friends.requests(incoming = true).value().items.size)
        assertEquals(0, friends.requests(incoming = false).value().items.size)
        val acceptance = friends.accept(request.id).value()
        assertEquals(ahmed.id, acceptance.friend.id)
        assertTrue(acceptance.conversationId.isNotBlank())
        assertTrue(friends.friends().value().items.single().isFriend)

        backend.signInAs(ahmed.id)
        assertEquals("sara_1", friends.friends().value().items.single().username)
    }

    @Test
    fun `a request needs exactly one identifier`() = runBlocking {
        val ahmed = backend.addAccount("أحمد", username = "ahmed_92")
        backend.addAccount("سارة", username = "sara_1")
        backend.signInAs(ahmed.id)

        assertEquals("validation_failed", friends.request().errorCode())
        assertEquals("validation_failed", friends.request(username = "sara_1", friendCode = "RM1234").errorCode())
        assertEquals("not_found", friends.request(username = "nobody").errorCode())
    }

    @Test
    fun `a request can be sent by friend code and cannot be duplicated or sent to yourself`() = runBlocking {
        val ahmed = backend.addAccount("أحمد", username = "ahmed_92")
        val sara = backend.addAccount("سارة", username = "sara_1")
        backend.signInAs(ahmed.id)

        assertEquals("conflict", friends.request(username = "ahmed_92").errorCode())

        val code = backend.accounts.me().value().user.friendCode!!
        backend.signInAs(sara.id)
        val request = friends.request(friendCode = code).value()
        assertEquals(sara.id, request.fromUserId)
        assertEquals("conflict", friends.request(friendCode = code).errorCode())
        assertEquals("conflict", friends.request(userId = ahmed.id).errorCode())
    }

    @Test
    fun `declining leaves the two as strangers`() = runBlocking {
        val ahmed = backend.addAccount("أحمد", username = "ahmed_92")
        val sara = backend.addAccount("سارة", username = "sara_1")
        backend.signInAs(ahmed.id)
        val request = friends.request(username = "sara_1").value()

        backend.signInAs(sara.id)
        friends.decline(request.id).value()
        assertEquals(0, friends.friends().value().items.size)

        backend.signInAs(ahmed.id)
        assertEquals(0, friends.friends().value().items.size)
        assertEquals("declined", friends.requests(incoming = false).value().items.single().status)
    }

    @Test
    fun `only the person a request was sent to can accept it`() = runBlocking {
        val ahmed = backend.addAccount("أحمد", username = "ahmed_92")
        backend.addAccount("سارة", username = "sara_1")
        val stranger = backend.addAccount("خالد")
        backend.signInAs(ahmed.id)
        val request = friends.request(username = "sara_1").value()

        backend.signInAs(stranger.id)
        assertEquals("not_found", friends.accept(request.id).errorCode())
    }

    @Test
    fun `removing a friend needs an existing friendship`() = runBlocking {
        val ahmed = backend.addAccount("أحمد")
        val sara = backend.addAccount("سارة")
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)

        friends.remove(sara.id).value()
        assertEquals(0, friends.friends().value().items.size)
        assertEquals("not_found", friends.remove(sara.id).errorCode())
    }

    @Test
    fun `a group is created with a join code and a conversation`() = runBlocking {
        val ahmed = backend.addAccount("أحمد")
        backend.signInAs(ahmed.id)

        val group = groups.create(name = "أهل القرآن", description = "ختمة").value()
        assertEquals("owner", group.myRole)
        assertEquals(1, group.memberCount)
        assertTrue(group.joinCode!!.isNotBlank())
        assertEquals(1, groups.mine().value().items.size)

        val conversation = backend.chat.groupConversation(group.id).value()
        assertEquals("group", conversation.type)
        assertEquals("أهل القرآن", conversation.groupName)
    }

    @Test
    fun `joining needs the code, works once, and only members can read the group`() = runBlocking {
        val ahmed = backend.addAccount("أحمد")
        val sara = backend.addAccount("سارة")
        backend.signInAs(ahmed.id)
        val group = groups.create("أهل القرآن").value()

        backend.signInAs(sara.id)
        assertEquals("not_found", groups.group(group.id).errorCode())
        assertEquals("not_found", groups.members(group.id).errorCode())
        assertEquals("not_found", groups.join("WRONG1").errorCode())

        // join answers with the outcome, not the group: the group is what a Joined carries, and a
        // Pending outcome has none because the person is not in yet.
        val joined = (groups.join(group.joinCode!!).value() as JoinOutcome.Joined).group
        assertEquals("member", joined.myRole)
        assertEquals(2, joined.memberCount)
        assertEquals("conflict", groups.join(group.joinCode!!).errorCode())
        assertEquals(2, groups.members(group.id).value().items.size)
    }

    @Test
    fun `only the owner may rename and only a member may leave`() = runBlocking {
        val ahmed = backend.addAccount("أحمد")
        val sara = backend.addAccount("سارة")
        backend.signInAs(ahmed.id)
        val group = groups.create("أهل القرآن").value()
        val code = group.joinCode!!

        backend.signInAs(sara.id)
        groups.join(code).value()
        assertEquals("forbidden", groups.rename(group.id, "اسم آخر").errorCode())
        groups.leave(group.id).value()
        // A member who left can no longer read the group at all.
        assertEquals("not_found", groups.members(group.id).errorCode())

        backend.signInAs(ahmed.id)
        assertEquals(1, groups.members(group.id).value().items.size)
        assertEquals("أهل القرآن ٢", groups.rename(group.id, "أهل القرآن ٢").value().name)
        // The live service answers 403 forbidden when the owner tries to leave, not 409.
        assertEquals("forbidden", groups.leave(group.id).errorCode())
    }

    @Test
    fun `an invite to a friend can be accepted, promoted and kicked`() = runBlocking {
        val ahmed = backend.addAccount("أحمد")
        val sara = backend.addAccount("سارة")
        backend.signInAs(ahmed.id)
        val group = groups.create("أهل القرآن").value()

        // Not friends yet: the server creates no invite and answers an empty list, with no error.
        assertTrue(groups.invite(group.id, listOf(sara.id)).value().created.isEmpty())

        val request = friends.request(userId = sara.id).value()
        backend.signInAs(sara.id)
        friends.accept(request.id).value()

        backend.signInAs(ahmed.id)
        val invite = groups.invite(group.id, listOf(sara.id)).value()
        assertTrue(invite.sent)

        backend.signInAs(sara.id)
        assertEquals(2, groups.acceptInvite(invite.created.single()).value().memberCount)
        assertEquals("conflict", groups.acceptInvite(invite.created.single()).errorCode())

        backend.signInAs(ahmed.id)
        assertEquals("admin", groups.setMemberRole(group.id, sara.id, "admin").value().role)
        assertEquals("validation_failed", groups.setMemberRole(group.id, sara.id, "boss").errorCode())

        backend.signInAs(sara.id)
        assertEquals("forbidden", groups.kick(group.id, ahmed.id).errorCode())

        backend.signInAs(ahmed.id)
        groups.kick(group.id, sara.id).value()
        assertEquals(1, groups.members(group.id).value().items.size)

        backend.signInAs(sara.id)
        assertEquals("not_found", groups.group(group.id).errorCode())
    }

    @Test
    fun `every anonymous call creates a fresh guest, as the live service does`() = runBlocking {
        val first = backend.accounts.anonymous(device).value()
        val second = backend.accounts.anonymous(device).value()
        // Checked against production on 2026-12-10: the same device id gets a brand new account,
        // so the app must keep its session in the token store and never call this again on launch.
        assertTrue(first.user.id != second.user.id)
    }
}
