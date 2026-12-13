package com.ramadanplus.data.fake

import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.api.AssistantApi
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.api.DevicesApi
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.api.GiftsApi
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.api.PointsApi
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.CreateReport
import com.ramadanplus.data.model.ReportReceipt
import com.ramadanplus.data.model.Device
import com.ramadanplus.data.model.AdminRights
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupPermissions
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.PinnedMessage
import com.ramadanplus.data.model.PointsTransaction
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.model.User
import com.ramadanplus.data.model.UserGift
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * An in-memory backend that follows the frozen v1 contract, so the app can be built, run and
 * tested before the deployed service exists.
 *
 * It is a real implementation of the eight interfaces, not a recorder: it assigns message `seq`
 * numbers, keeps the points ledger and rejects a replayed award, enforces "friends only" on
 * direct chat, and refuses a non-member a group. What it does not do is anything a server does
 * outside the contract: there is no network, nothing is persisted, and the assistant answers
 * from a fixed script with no model behind it.
 *
 * It holds one signed-in session at a time, like a single phone, and [signInAs] switches it so a
 * test can be two people in turn.
 */
class InMemoryBackend(private val clock: () -> Long = System::currentTimeMillis) {

    internal val lock = Any()
    internal var currentUserId: String? = null
        private set

    private var idCounter = 0

    internal val users = LinkedHashMap<String, User>()
    internal val passwords = HashMap<String, String>()
    internal val emails = HashMap<String, String>()
    internal val usernames = HashMap<String, String>()
    internal val friendCodes = HashMap<String, String>()
    internal val googleIdentities = HashMap<String, String>()
    internal val guestDevices = HashMap<String, String>()
    internal val accessTokens = HashMap<String, String>()
    internal val refreshTokens = HashMap<String, String>()
    internal val devicesByUser = LinkedHashMap<String, MutableList<Device>>()
    internal val friendships = LinkedHashSet<String>()
    internal val blockedUsers = LinkedHashSet<String>()
    internal val reports = mutableListOf<Pair<String, CreateReport>>()
    internal val requests = LinkedHashMap<String, StoredRequest>()
    internal val groupsById = LinkedHashMap<String, StoredGroup>()
    internal val invites = LinkedHashMap<String, StoredInvite>()
    internal val joinRequests = LinkedHashMap<String, StoredJoinRequest>()

    /** Pins, keyed by conversation and message: pinning the same message again replaces its pin. */
    internal val pins = LinkedHashMap<String, StoredPin>()
    internal val challenges = LinkedHashMap<String, StoredChallenge>()
    internal val khatmas = LinkedHashMap<String, StoredKhatma>()
    internal val reminders = LinkedHashMap<String, StoredReminder>()
    internal val conversations = LinkedHashMap<String, StoredConversation>()
    internal val messageByClientId = HashMap<String, Message>()
    internal val sentGifts = mutableListOf<UserGift>()
    internal val pointsLedger = LinkedHashMap<String, MutableList<PointsTransaction>>()
    internal val assistantQuestions = mutableListOf<com.ramadanplus.data.model.AssistantHistoryItem>()

    val accounts: AccountsApi = InMemoryAccountsApi(this)
    val devices: DevicesApi = InMemoryDevicesApi(this)
    val friends: FriendsApi = InMemoryFriendsApi(this)
    val groups: GroupsApi = InMemoryGroupsApi(this)
    val chat: ChatApi = InMemoryChatApi(this)
    val gifts: GiftsApi = InMemoryGiftsApi(this)
    val points: PointsApi = InMemoryPointsApi(this)
    val assistant: AssistantApi = InMemoryAssistantApi(this)

    /** Every incident report the fake server received, in order. */
    internal val reportedIncidents =
        mutableListOf<com.ramadanplus.core.selfheal.IncidentReport>()

    val selfHeal: com.ramadanplus.data.api.SelfHealApi = InMemorySelfHealApi(this)

    // --- helpers the fake and the tests share -------------------------------------------------

    /** Creates an account without going through an auth call, and returns it. */
    fun addAccount(
        displayName: String,
        username: String? = null,
        email: String? = null,
        password: String? = null,
    ): User = synchronized(lock) {
        val id = nextId("usr")
        val user = User(
            id = id,
            displayName = displayName,
            username = username,
            avatarUrl = null,
            bio = null,
            level = 1,
            points = 0,
            pointsToNextLevel = nextLevelAt(0),
            badgesCount = 0,
            friendCode = newFriendCode(),
            accountType = if (email != null) "email" else "anonymous",
            createdAt = now(),
        )
        users[id] = user
        username?.let { usernames[it] = id }
        email?.let {
            emails[it.lowercase(Locale.US)] = id
            passwords[id] = hash(password ?: "", id)
        }
        user
    }

    /** Switches the fake's single session to [userId], as signing in would. */
    fun signInAs(userId: String) {
        synchronized(lock) {
            require(users.containsKey(userId)) { "no such account: $userId" }
            currentUserId = userId
        }
    }

    fun signOutOfEverything() {
        synchronized(lock) { currentUserId = null }
    }

    /** Makes two accounts friends without going through the request flow. */
    fun befriend(first: String, second: String) {
        synchronized(lock) {
            friendships += friendKey(first, second)
            val direct = directConversationId(first, second)
            if (direct == null) createDirectConversation(first, second)
        }
    }

    /** The direct conversation between two accounts, or null. */
    fun conversationBetween(first: String, second: String): String? = synchronized(lock) {
        directConversationId(first, second)
    }

    fun messagesIn(conversationId: String): List<Message> = synchronized(lock) {
        conversations[conversationId]?.messages?.toList() ?: emptyList()
    }

    fun balanceOf(userId: String): Int = synchronized(lock) { ledgerFor(userId).sumOf { it.amount } }

    internal fun groupOf(groupId: String): StoredGroup? = synchronized(lock) { groupsById[groupId] }

    // --- internals ----------------------------------------------------------------------------

    internal fun nextId(prefix: String): String {
        idCounter++
        return prefix + "_" + idCounter.toString().padStart(6, '0')
    }

    internal fun now(): String = isoTime(clock())

    internal fun futureTime(millisAhead: Long): String = isoTime(clock() + millisAhead)

    internal fun meOrNull(): String? = currentUserId

    internal fun requireUser(userId: String): User? = users[userId]

    internal fun publicUser(userId: String): PublicUser? {
        val user = users[userId] ?: return null
        val viewer = currentUserId
        return PublicUser(
            id = user.id,
            displayName = user.displayName,
            username = user.username,
            avatarUrl = user.avatarUrl,
            bio = user.bio,
            level = user.level,
            badgesCount = user.badgesCount,
            isFriend = viewer != null && areFriends(viewer, user.id),
            friendRequestState = viewer?.let { pendingState(it, user.id) },
        )
    }

    internal fun friendKey(first: String, second: String): String =
        if (first <= second) "$first|$second" else "$second|$first"

    internal fun areFriends(first: String, second: String): Boolean =
        friendships.contains(friendKey(first, second)) && !isBlocked(first, second)

    internal fun isBlocked(first: String, second: String): Boolean =
        "$first|$second" in blockedUsers || "$second|$first" in blockedUsers

    internal fun pendingState(viewer: String, other: String): String? {
        val request = requests.values.firstOrNull {
            it.status == "pending" &&
                ((it.from == viewer && it.to == other) || (it.from == other && it.to == viewer))
        } ?: return null
        return if (request.from == viewer) "outgoing_pending" else "incoming_pending"
    }

    /**
     * A friend code: `RM` and four characters, unique within this backend.
     *
     * The prefix is the contract's, not decoration - the app tells people their friend code starts
     * with RM - so it is not the same thing as a group's join code and does not share a generator
     * with it any more.
     */
    internal fun newFriendCode(): String = uniqueCode(prefix = "RM", length = 4, issued = issuedFriendCodes)

    /**
     * A group join code: six characters from the alphabet, unique within this backend.
     *
     * The previous generator was one linear function of the id counter, so the whole fake had
     * exactly thirty-two possible codes: two groups could hold the same one, and a rotation could
     * hand a group a code another group already had. Joining looks a code up by first match, so a
     * test could pass by joining the wrong group. A code space the fake cannot exhaust and a set
     * that refuses a repeat is what makes the collision case expressible at all.
     */
    internal fun newJoinCode(): String = uniqueCode(prefix = "", length = 6, issued = issuedJoinCodes)

    private fun uniqueCode(prefix: String, length: Int, issued: MutableSet<String>): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        while (true) {
            val builder = StringBuilder(prefix)
            repeat(length) { builder.append(alphabet[codeRandom.nextInt(alphabet.length)]) }
            val code = builder.toString()
            if (issued.add(code)) return code
        }
    }

    /** Seeded, so a failing test replays exactly; the real service draws these at random. */
    private val codeRandom = kotlin.random.Random(7)
    private val issuedFriendCodes = mutableSetOf<String>()
    private val issuedJoinCodes = mutableSetOf<String>()

    internal fun newOpaqueToken(prefix: String): String = prefix + "_" + nextId("tok").substringAfter('_')

    internal fun hash(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest((salt + password).toByteArray(Charsets.UTF_8))
        val out = StringBuilder(digest.size * 2)
        for (byte in digest) {
            val value = byte.toInt() and 0xFF
            out.append(Character.forDigit(value shr 4, 16)).append(Character.forDigit(value and 0x0F, 16))
        }
        return out.toString()
    }

    internal fun ledgerFor(userId: String): MutableList<PointsTransaction> =
        pointsLedger.getOrPut(userId) { mutableListOf() }

    internal fun levelFor(balance: Int): Int = LEVEL_THRESHOLDS.count { it <= balance }

    internal fun nextLevelAt(balance: Int): Int = LEVEL_THRESHOLDS.firstOrNull { it > balance } ?: balance

    internal fun userWithCounters(userId: String): User {
        val user = users.getValue(userId)
        val balance = ledgerFor(userId).sumOf { it.amount }
        return user.copy(
            points = balance,
            level = levelFor(balance),
            pointsToNextLevel = (nextLevelAt(balance) - balance).coerceAtLeast(0),
        )
    }

    internal fun directConversationId(first: String, second: String): String? =
        conversations.values.firstOrNull {
            it.type == "direct" && it.memberIds == setOf(first, second)
        }?.id

    internal fun createDirectConversation(first: String, second: String): StoredConversation {
        val stored = StoredConversation(
            id = nextId("cnv"),
            type = "direct",
            groupId = null,
            memberIds = linkedSetOf(first, second),
            createdAt = now(),
        )
        conversations[stored.id] = stored
        return stored
    }

    internal fun conversationView(stored: StoredConversation, viewer: String): Conversation {
        val peer = if (stored.type == "direct") stored.memberIds.firstOrNull { it != viewer } else null
        val lastRead = stored.lastRead[viewer] ?: 0L
        val unread = stored.messages.count { it.seq > lastRead && it.senderId != viewer && !isExpired(it) }
        return Conversation(
            id = stored.id,
            type = stored.type,
            groupId = stored.groupId,
            groupName = stored.groupId?.let { groupsById[it]?.group?.name },
            peer = peer?.let { publicUser(it) },
            unreadCount = unread,
            myLastReadSeq = lastRead,
            // An expired message is gone from every read, so it cannot be the row's preview either.
            lastMessage = stored.messages.lastOrNull { !isExpired(it) },
            createdAt = stored.createdAt,
            groupPermissions = stored.groupId?.let { groupPermissions(it, viewer) },
            pins = livePins(stored.id),
        )
    }

    /**
     * The live pins on one conversation, newest first.
     *
     * A pin drops out when its own instant has passed, when its message was deleted, or when the
     * message itself has disappeared: the banner never draws an empty card.
     */
    internal fun livePins(conversationId: String): List<PinnedMessage> {
        val stored = conversations[conversationId] ?: return emptyList()
        val now = now()
        return pins.values
            .filter { it.conversationId == conversationId }
            .filter { it.expiresAt == null || it.expiresAt!! > now }
            .sortedByDescending { it.pinnedAt }
            .mapNotNull { pin ->
                val message = stored.messages.firstOrNull { it.id == pin.messageId }
                    ?: return@mapNotNull null
                if (message.deletedAt != null || isExpired(message)) return@mapNotNull null
                PinnedMessage(
                    message = message,
                    pinnedAt = pin.pinnedAt,
                    expiresAt = pin.expiresAt,
                    pinnedBy = users[pin.pinnedBy]?.displayName,
                )
            }
    }

    /**
     * The caller's rights on a group conversation, resolved here the way the server resolves them.
     *
     * The fake keeps the three layers - the owner, an admin's stored rights, the group's switches -
     * so a test can prove the app reads the resolved answer rather than re-deriving it.
     */
    private fun groupPermissions(groupId: String, viewer: String): GroupPermissions? {
        val stored = groupsById[groupId] ?: return null
        val member = stored.members.firstOrNull { it.userId == viewer } ?: return null
        val group = stored.group
        // An admin's own row carries their rights; the group's my_permissions belongs to whoever
        // loaded it last, which is not necessarily this caller.
        val rights = if (member.role == "owner") AdminRights.ALL else (member.permissions ?: AdminRights.ALL)
        return GroupPermissions(
            myRole = member.role,
            canSendMessages = when (member.role) {
                "owner" -> true
                "admin" -> rights?.canSendMessages ?: true
                else -> group.membersCanSend
            },
            canEditInfo = when (member.role) {
                "owner" -> true
                "admin" -> rights?.canEditInfo ?: true
                else -> group.membersCanEditInfo
            },
            canAddMembers = when (member.role) {
                "owner" -> true
                "admin" -> rights?.canAddMembers ?: true
                else -> group.membersCanAddMembers
            },
            canInviteByLink = when (member.role) {
                "owner" -> true
                "admin" -> rights?.canInviteByLink ?: true
                else -> group.membersCanInviteByLink
            },
            membersCanSend = group.membersCanSend,
            membersCanEditInfo = group.membersCanEditInfo,
            membersCanAddMembers = group.membersCanAddMembers,
            membersCanInviteByLink = group.membersCanInviteByLink,
        )
    }

    /** The clock's now, moved forward: what a disappearing message's `expires_at` is stamped from. */
    internal fun isoTimePlus(seconds: Int): String = isoTime(clock() + seconds * 1000L)

    /** True once a message's own instant has passed. Both times are UTC and the same width. */
    internal fun isExpired(message: Message): Boolean {
        val expiresAt = message.expiresAt ?: return false
        return expiresAt <= now()
    }

    internal fun isoTime(millis: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date(millis))
    }

    // --- stored shapes ------------------------------------------------------------------------

    internal class StoredRequest(
        val id: String,
        val from: String,
        val to: String,
        var status: String,
        val message: String?,
        val createdAt: String,
    )

    internal class StoredGroup(
        var group: Group,
        val members: MutableList<GroupMember>,
        var joinCode: String,
    )

    /**
     * One person waiting to be let into a group.
     *
     * A rejected person may ask again, so the key is the request id and the same person can hold
     * more than one row over time: only the pending one counts.
     */
    /** One pin: which message, when it was pinned, when it lapses, and by whom. */
    internal class StoredPin(
        val conversationId: String,
        val messageId: String,
        val pinnedBy: String,
        var pinnedAt: String,
        var expiresAt: String?,
    )

    internal class StoredJoinRequest(
        val id: String,
        val groupId: String,
        val userId: String,
        var status: String,
        val createdAt: String,
    )

    internal class StoredInvite(
        val id: String,
        val groupId: String,
        val userId: String,
        var status: String,
        val createdAt: String,
    )

    /** A challenge in one group, with each participant's progress keyed by user id. */
    internal class StoredChallenge(
        val id: String,
        val groupId: String,
        val title: String,
        val description: String?,
        val targetType: String,
        val targetValue: Int,
        val startsAt: String,
        val endsAt: String,
        val createdAt: String,
    ) {
        val participants = LinkedHashMap<String, Int>()
    }

    /** One group khatma: a page range per member and how many of them they have read. */
    internal class StoredKhatma(
        val id: String,
        val groupId: String,
        val totalPages: Int,
        val createdAt: String,
    ) {
        val ranges = LinkedHashMap<String, IntRange>()
        val pagesRead = LinkedHashMap<String, Int>()
    }

    internal class StoredReminder(
        val id: String,
        val groupId: String,
        val text: String,
        val scheduledAt: String,
        val repeat: String,
        val createdAt: String,
    )

    internal class StoredConversation(
        val id: String,
        val type: String,
        val groupId: String?,
        val memberIds: MutableSet<String>,
        val createdAt: String,
    ) {
        val messages = mutableListOf<Message>()
        val lastRead = HashMap<String, Long>()
        var nextSeq = 1L
    }

    internal companion object {
        /** The level thresholds from the contract (section 7), not a local invention. */
        val LEVEL_THRESHOLDS = intArrayOf(0, 100, 300, 600, 1000, 1500, 2200, 3000, 4000, 5200, 6600, 8200, 10000)
    }
}
