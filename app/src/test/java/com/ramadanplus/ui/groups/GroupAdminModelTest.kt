package com.ramadanplus.ui.groups

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.model.GroupChallenge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the group detail screen does with the owner's powers: deleting the group, removing a
 * member, changing a role, inviting a friend, and the group's shared board, challenges, khatma
 * and reminders.
 *
 * Driven against the contract's in-memory service, which enforces the same rules the deployed one
 * does - the owner is not removable, only the owner removes an admin, only an owner or an admin
 * starts a challenge - so a test here fails when the screen would show a button the server refuses.
 */
class GroupAdminModelTest {

    private val backend = InMemoryBackend(clock = { 1_800_000_000_000L })
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private fun person(name: String, username: String) =
        backend.addAccount(name, username = username).also { backend.signInAs(it.id) }

    private fun openAs(userId: String, groupId: String): GroupDetailModel {
        backend.signInAs(userId)
        return GroupDetailModel(backend.groups, scope, groupId, backend.friends).also { it.load() }
    }

    /** A group owned by [owner] with [others] as plain members. */
    private suspend fun groupWith(owner: String, others: List<String>): String {
        backend.signInAs(owner)
        val created = (backend.groups.create("عيلة") as DataResult.Success).value
        others.forEach { member ->
            backend.signInAs(member)
            (backend.groups.join(created.joinCode!!) as DataResult.Success)
        }
        backend.signInAs(owner)
        return created.id
    }

    @Test
    fun `the owner deletes the group and it is gone for everyone`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val groupId = groupWith(ahmed, listOf(sara))

        val owner = openAs(ahmed, groupId)
        assertTrue("the owner is the one who may delete", owner.isOwner)

        owner.deleteGroup()

        assertTrue("the screen says the group is gone", owner.deleted)
        assertNull("and it stops being drawn", owner.group)
        backend.signInAs(ahmed)
        assertEquals(0, (backend.groups.mine() as DataResult.Success).value.items.size)
        backend.signInAs(sara)
        assertEquals(0, (backend.groups.mine() as DataResult.Success).value.items.size)
    }

    @Test
    fun `a member is told that deleting is the owner's, and nothing is deleted`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val groupId = groupWith(ahmed, listOf(sara))

        val member = openAs(sara, groupId)
        assertFalse(member.isOwner)
        member.deleteGroup()

        assertFalse("nothing was deleted", member.deleted)
        assertNotNull("the refusal is drawn", member.notice)
        assertTrue(member.noticeIsError)
        backend.signInAs(ahmed)
        assertEquals(1, (backend.groups.mine() as DataResult.Success).value.items.size)
    }

    @Test
    fun `the owner removes a member and the roster shrinks`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val groupId = groupWith(ahmed, listOf(sara))

        val owner = openAs(ahmed, groupId)
        val target = owner.members.first { it.userId == sara }
        owner.kick(target)

        assertEquals(listOf(ahmed), owner.members.map { it.userId })
        assertEquals("the count follows the roster", 1, owner.group?.memberCount)
        backend.signInAs(sara)
        assertEquals(0, (backend.groups.mine() as DataResult.Success).value.items.size)
    }

    @Test
    fun `an admin cannot remove another admin, and the owner can`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val omar = person("عمر", "omar_3").id
        val groupId = groupWith(ahmed, listOf(sara, omar))

        val owner = openAs(ahmed, groupId)
        owner.setRole(owner.members.first { it.userId == sara }, "admin")
        owner.setRole(owner.members.first { it.userId == omar }, "admin")
        assertEquals("both are admins", 2, owner.members.count { it.role == "admin" })

        val saraView = openAs(sara, groupId)
        saraView.kick(saraView.members.first { it.userId == omar })
        assertNotNull("an admin is refused, in Arabic", saraView.notice)
        assertTrue(saraView.members.any { it.userId == omar })

        val ownerAgain = openAs(ahmed, groupId)
        ownerAgain.kick(ownerAgain.members.first { it.userId == omar })
        assertFalse("the owner may remove an admin", ownerAgain.members.any { it.userId == omar })
    }

    @Test
    fun `the owner promotes and demotes, and a member cannot touch roles`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val groupId = groupWith(ahmed, listOf(sara))

        val owner = openAs(ahmed, groupId)
        owner.setRole(owner.members.first { it.userId == sara }, "admin")
        assertEquals("admin", owner.members.first { it.userId == sara }.role)
        assertTrue("admins may manage the group", owner.canManage)

        val saraView = openAs(sara, groupId)
        assertEquals("admin", saraView.members.first { it.userId == sara }.role)
        saraView.setRole(saraView.members.first { it.userId == ahmed }, "member")
        assertTrue("only the owner changes roles", saraView.noticeIsError)

        val ownerAgain = openAs(ahmed, groupId)
        ownerAgain.setRole(ownerAgain.members.first { it.userId == sara }, "member")
        assertEquals("member", ownerAgain.members.first { it.userId == sara }.role)
    }

    @Test
    fun `an invite reaches a friend and a stranger is reported as not invited`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val stranger = person("غريب", "stranger_9").id
        // Sara is a friend; the stranger is not.
        backend.signInAs(ahmed)
        (backend.friends.request(username = "sara_1") as DataResult.Success)
        backend.signInAs(sara)
        val requestId = (backend.friends.requests(incoming = true) as DataResult.Success).value.items.first().id
        (backend.friends.accept(requestId) as DataResult.Success)

        val groupId = groupWith(ahmed, emptyList())
        val owner = openAs(ahmed, groupId)

        owner.loadInvitable()
        assertEquals("only the friend is offered", listOf(sara), owner.invitable.map { it.id })

        owner.invite(listOf(sara))
        assertFalse("the invite went out", owner.noticeIsError)
        assertEquals(1, backend.invites.size)

        owner.invite(listOf(stranger))
        assertTrue("a stranger is not invited, and the screen says so", owner.noticeIsError)
        assertEquals("no invite was written for the stranger", 1, backend.invites.size)
    }

    @Test
    fun `the shared board orders the members by points`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val groupId = groupWith(ahmed, listOf(sara))
        // Sara earns points, so the board cannot simply repeat the join order.
        backend.signInAs(sara)
        backend.points.report(com.ramadanplus.data.model.PointsEventKind.QuranPage, "page-1")

        val owner = openAs(ahmed, groupId)
        owner.loadBoard()

        assertEquals("the highest points come first", listOf(sara, ahmed), owner.standings.map { it.userId })
        assertTrue(owner.standings.first().points > 0)
    }

    @Test
    fun `an admin starts a challenge, a member joins it, and progress is per member`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val groupId = groupWith(ahmed, listOf(sara))

        val owner = openAs(ahmed, groupId)
        owner.createChallenge("ختمة الأسبوع", GroupChallenge.TARGET_QURAN_PAGES, 100, 7)
        assertNull("creating a challenge is not an error", owner.notice)
        val created = owner.challenges.single()
        assertEquals(100, created.targetValue)
        assertEquals(GroupChallenge.TARGET_QURAN_PAGES, created.targetType)
        assertTrue("it has an end", !created.endsAt.isNullOrBlank())

        val member = openAs(sara, groupId)
        member.loadChallenges()
        val seen = member.challenges.single()
        assertEquals("a member sees the same challenge", created.id, seen.id)
        assertFalse("and has not joined it yet", seen.joined(sara))

        member.joinChallenge(seen)
        assertEquals(1, member.openChallenge?.participants?.size)
        assertEquals("joined at zero", 0, member.openChallenge?.progressOf(sara))
    }

    @Test
    fun `a plain member cannot start a challenge and is told why`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val groupId = groupWith(ahmed, listOf(sara))

        val member = openAs(sara, groupId)
        member.createChallenge("تحدي", GroupChallenge.TARGET_DEEDS, 5, 3)

        assertTrue(member.noticeIsError)
        assertTrue("nothing was created", member.challenges.isEmpty())
    }

    @Test
    fun `the khatma splits all 604 pages and caps a member at their share`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val omar = person("عمر", "omar_3").id
        val groupId = groupWith(ahmed, listOf(sara, omar))

        val owner = openAs(ahmed, groupId)
        assertNull("a group starts with no khatma", owner.khatma)

        owner.startKhatma()
        val khatma = owner.khatma
        assertNotNull(khatma)
        assertEquals(604, khatma!!.totalPages)
        assertEquals("every page is somebody's", 604, khatma.assignments.sumOf { it.pages })
        assertEquals(0, khatma.pagesRead)
        assertEquals("three members", 3, khatma.assignments.size)
        val mine = khatma.mine(ahmed)
        assertNotNull("the owner has a share too", mine)

        owner.reportPages(10_000)
        assertEquals("the server caps it at the share", mine!!.pages, owner.khatma!!.pagesRead)
        assertFalse(owner.khatma!!.complete)
    }

    @Test
    fun `a plain member cannot start the khatma`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val groupId = groupWith(ahmed, listOf(sara))

        val member = openAs(sara, groupId)
        member.startKhatma()

        assertTrue(member.noticeIsError)
        assertNull(member.khatma)
    }

    @Test
    fun `an admin sets a reminder and a plain member cannot`() = runBlocking {
        val ahmed = person("أحمد", "ahmed_92").id
        val sara = person("سارة", "sara_1").id
        val groupId = groupWith(ahmed, listOf(sara))

        val owner = openAs(ahmed, groupId)
        owner.remind("اقرأوا جزء قبل الفجر", 12)
        assertEquals(1, owner.reminders.size)
        assertTrue("the reminder is kept with its time", owner.reminders.single().scheduledAt.endsWith("Z"))

        val member = openAs(sara, groupId)
        member.remind("حاجة", 3)
        assertTrue(member.noticeIsError)
        assertTrue(member.reminders.isEmpty())
    }
}
