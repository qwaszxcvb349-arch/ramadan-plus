package com.ramadanplus.data.model

import com.ramadanplus.core.points.AwardKind
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.field
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.intOrNull
import com.ramadanplus.data.json.long
import com.ramadanplus.data.json.nested
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.requiredString
import com.ramadanplus.data.json.string

/**
 * The shapes the app exchanges with the backend, as frozen in
 * `ramadan-plus-backend/docs/API_SPECIFICATION.md` (v1, 2026-12-10).
 *
 * Times stay ISO-8601 UTC strings exactly as the server sends them. The server's clock is the
 * only authority for ordering, so nothing here converts a timestamp into a local number that a
 * device clock could then be compared against.
 */

// --- accounts ------------------------------------------------------------------------------

/**
 * A session's tokens. Both are secrets: they are never logged, never put in an error and never
 * written to a file. [toString] redacts them so an accidental interpolation into a log line or a
 * crash report cannot leak a live session.
 */
/** The kinds of session this app can hold. A session that predates this is unknown, not a phone. */
const val ACCOUNT_KIND_PHONE = "phone"
const val ACCOUNT_KIND_EMAIL = "email"
const val ACCOUNT_KIND_GUEST = "guest"

data class Tokens(
    val accessToken: String,
    val accessExpiresAt: String,
    val refreshToken: String,
    val refreshExpiresAt: String,
    val tokenType: String = "Bearer",
    /**
     * What kind of account this session belongs to: `phone`, `email` or `guest`.
     *
     * Added on 14 December because the app could not answer a question it asked constantly - "is
     * this person signed in?" - with anything better than "are there tokens". A guest session has
     * tokens, so the messaging door opened straight into a conversation list for someone who had
     * never signed in, and the account card told that guest «مسجل الدخول». Empty means a session
     * saved before this field existed; it is treated as unknown, never as a phone account.
     */
    val accountKind: String = "",
) {
    override fun toString(): String =
        "Tokens(accessToken=<redacted>, refreshToken=<redacted>, type=$tokenType, accessExpiresAt=$accessExpiresAt)"

    companion object {
        fun read(json: JsonValue): Tokens = Tokens(
            accessToken = json.requiredString("access_token"),
            accessExpiresAt = json.string("access_expires_at") ?: "",
            refreshToken = json.requiredString("refresh_token"),
            refreshExpiresAt = json.string("refresh_expires_at") ?: "",
            tokenType = json.string("token_type") ?: "Bearer",
            // The server does not send this yet; the caller that knows what it just created sets it.
            accountKind = json.string("account_kind") ?: "",
        )
    }
}

/** The signed-in user, as `GET /me` and the auth calls return it. */
data class User(
    val id: String,
    val displayName: String,
    val username: String?,
    val avatarUrl: String?,
    val bio: String?,
    val level: Int,
    val points: Int,
    val pointsToNextLevel: Int,
    val badgesCount: Int,
    val friendCode: String?,
    val accountType: String,
    val createdAt: String,
) {
    companion object {
        fun read(json: JsonValue): User = User(
            id = json.requiredString("id"),
            displayName = json.string("display_name") ?: "",
            username = json.string("username"),
            avatarUrl = json.string("avatar_url"),
            bio = json.string("bio"),
            level = json.int("level"),
            points = json.int("points"),
            pointsToNextLevel = json.int("points_to_next_level"),
            badgesCount = json.int("badges_count"),
            friendCode = json.string("friend_code"),
            accountType = json.string("account_type") ?: "anonymous",
            createdAt = json.string("created_at") ?: "",
        )
    }
}

/**
 * What other people may see. Never email, phone, settings or points transactions.
 *
 * The live service sends a badge *count* (`badges_count`), not the badge list; the list belongs
 * to `GET /me/badges`. `is_friend` and `friend_request_state` are only on the user endpoints, and
 * `friends_since` only on `/friends` items, so all three are optional here.
 */
data class PublicUser(
    val id: String,
    val displayName: String,
    val username: String?,
    val avatarUrl: String?,
    val bio: String?,
    val level: Int,
    val badgesCount: Int,
    val isFriend: Boolean,
    val friendRequestState: String?,
    val friendsSince: String? = null,
) {
    companion object {
        fun read(json: JsonValue): PublicUser = PublicUser(
            id = json.requiredString("id"),
            displayName = json.string("display_name") ?: "",
            username = json.string("username"),
            avatarUrl = json.string("avatar_url"),
            bio = json.string("bio"),
            level = json.int("level"),
            badgesCount = json.int("badges_count"),
            // `/friends` items carry `friends_since` and omit `is_friend`; membership in that
            // list is what makes someone a friend, so either field settles it.
            isFriend = json.boolean("is_friend") || json.string("friends_since") != null,
            friendRequestState = json.string("friend_request_state"),
            friendsSince = json.string("friends_since"),
        )
    }
}

/** `counters` on `GET /me`. The live service sends friends, fajr_days and bookmarks. */
data class Counters(val friends: Int, val fajrDays: Int, val bookmarks: Int) {
    companion object {
        fun read(json: JsonValue): Counters = Counters(
            friends = json.int("friends"),
            fajrDays = json.int("fajr_days"),
            bookmarks = json.int("bookmarks"),
        )
    }
}

/** `GET /me`: the user plus the counters the profile screen shows. */
data class MeProfile(val user: User, val counters: Counters) {
    companion object {
        fun read(json: JsonValue): MeProfile = MeProfile(
            user = User.read(json),
            counters = json.nested("counters")?.let { Counters.read(it) } ?: Counters(0, 0, 0),
        )
    }
}

/** What the app sends to identify the device it is calling from. */
data class DeviceInfo(
    val deviceId: String,
    val deviceName: String,
    val platform: String = "android",
    val fcmToken: String? = null,
    val locale: String = "ar",
)

/**
 * A device row. `POST /devices` answers `{id, platform, locale}` and the list adds
 * `name`, `last_seen_at` and `created_at`, so the display name arrives as `name`.
 */
data class Device(
    val id: String,
    val platform: String,
    val deviceName: String?,
    val locale: String?,
    val lastSeenAt: String?,
    val createdAt: String?,
) {
    companion object {
        fun read(json: JsonValue): Device = Device(
            id = json.string("id") ?: json.requiredString("device_id"),
            platform = json.string("platform") ?: "android",
            deviceName = json.string("name") ?: json.string("device_name"),
            locale = json.string("locale"),
            lastSeenAt = json.string("last_seen_at"),
            createdAt = json.string("created_at"),
        )
    }
}

/** A signed-in session: who it is, and the tokens that prove it. */
data class AuthSession(
    val user: User,
    val tokens: Tokens,
    val created: Boolean = false,
    /**
     * The recovery code, when the server hands one over. It is shown once and never again - the
     * server stores only a hash - so it is carried here rather than fetched later, and it is the
     * only time this app will ever hold it.
     */
    val recoveryCode: String? = null,
) {
    companion object {
        fun read(json: JsonValue): AuthSession = AuthSession(
            user = User.read(json.nested("user") ?: json),
            tokens = Tokens.read(json.nested("tokens") ?: json),
            created = json.boolean("created"),
            recoveryCode = json.string("recovery_code")
                ?: json.objectOrNull("recovery")?.string("code"),
        )
    }
}

// --- friends -------------------------------------------------------------------------------

/**
 * A friend request, in the two shapes the live service actually uses:
 *
 * - `POST /friends/requests` answers `{id, from_user_id, to_user_id, status, message, created_at}`;
 * - `GET /friends/requests` items are `{id, direction, user, message, created_at}` with no status
 *   and only the other party.
 *
 * One type covers both, and [otherUser] / [direction] are filled on the list shape.
 */
data class FriendRequest(
    val id: String,
    val status: String?,
    val direction: String?,
    val message: String?,
    val fromUserId: String?,
    val toUserId: String?,
    val otherUser: PublicUser?,
    val createdAt: String?,
) {
    companion object {
        fun read(json: JsonValue): FriendRequest = FriendRequest(
            id = json.requiredString("id"),
            status = json.string("status"),
            direction = json.string("direction"),
            message = json.string("message"),
            fromUserId = json.string("from_user_id"),
            toUserId = json.string("to_user_id"),
            otherUser = json.nested("user")?.let { PublicUser.read(it) },
            createdAt = json.string("created_at"),
        )
    }
}

/** `POST /friends/requests/{id}/accept`: the new friend and the direct conversation it created. */
data class FriendAcceptance(val friend: PublicUser, val conversationId: String) {
    companion object {
        fun read(json: JsonValue): FriendAcceptance = FriendAcceptance(
            friend = PublicUser.read(json.nested("friend") ?: json),
            conversationId = json.string("conversation_id") ?: "",
        )
    }
}

// --- social: block and report contracts --------------------------------------------------

enum class ReportReason(val wire: String, val labelAr: String) {
    ABUSE("abuse", "محتوى مسيء"),
    SPAM("spam", "رسائل مزعجة"),
    HARASSMENT("harassment", "مضايقة"),
    OTHER("other", "سبب آخر"),
}

enum class ReportTargetType(val wire: String) { USER("user"), MESSAGE("message"), GROUP("group"), STATUS("status") }

data class ReportReceipt(val reportId: String)

data class CreateReport(
    val targetUserId: String,
    val targetType: ReportTargetType = ReportTargetType.USER,
    val targetId: String? = null,
    val reason: ReportReason,
    val note: String? = null,
)

// --- friends-scoped shares ---------------------------------------------------------------

enum class FriendsShareType(val wire: String) { ACHIEVEMENT("achievement"), KHATMA("khatma_share") }

data class FriendsSharePayload(
    val type: FriendsShareType,
    val body: String,
    val metadata: Map<String, JsonValue>,
)

// --- groups --------------------------------------------------------------------------------

/**
 * The four rights an admin can hold in a group.
 *
 * Null on a plain member and on the owner: the owner is never listed and always has all four, and a
 * member has none of them. A first promotion with no rights named grants all four, which is exactly
 * what an admin could do before this existed.
 */
data class AdminRights(
    val canSendMessages: Boolean = true,
    val canEditInfo: Boolean = true,
    val canAddMembers: Boolean = true,
    val canInviteByLink: Boolean = true,
) {
    companion object {
        val ALL = AdminRights()

        fun read(json: JsonValue): AdminRights = AdminRights(
            canSendMessages = json.boolean("can_send_messages", fallback = true),
            canEditInfo = json.boolean("can_edit_info", fallback = true),
            canAddMembers = json.boolean("can_add_members", fallback = true),
            canInviteByLink = json.boolean("can_invite_by_link", fallback = true),
        )
    }
}

/**
 * What asking to join a group answered.
 *
 * A group with join_requests_enabled on files a request instead of adding the person, and the two
 * are the same call: the answer is what tells them apart. Asking again while a request is waiting
 * answers the same request id, never a second request.
 */
sealed interface JoinOutcome {
    data class Joined(val group: Group) : JoinOutcome
    data class Pending(val requestId: String, val groupId: String, val groupName: String) : JoinOutcome
}

/**
 * One pinned message, with the pin's own expiry rather than the message's.
 *
 * A pin is a separate fact from the message: it can end before the message does, and a message that
 * disappears takes its pin with it. `expires_at` null means it stays until somebody unpins it.
 */
data class PinnedMessage(
    val message: Message,
    val pinnedAt: String?,
    val expiresAt: String?,
    val pinnedBy: String?,
) {
    companion object {
        /** Null when the row carries no message: a pin with nothing to show is not a pin. */
        fun read(json: JsonValue): PinnedMessage? {
            val message = json.nested("message") ?: return null
            return PinnedMessage(
                message = Message.read(message),
                pinnedAt = json.string("pinned_at"),
                expiresAt = json.string("expires_at"),
                pinnedBy = json.nested("pinned_by")?.string("display_name")
                    ?: json.string("pinned_by"),
            )
        }
    }
}

/**
 * A group conversation's permissions for the caller, from `group_permissions`.
 *
 * The four `can_*` fields are effective and are the ones to read; the `members_can_*` ones are the
 * group's raw switches, kept so a screen can explain a lockout without a second call.
 */
data class GroupPermissions(
    val myRole: String,
    val canSendMessages: Boolean,
    val canEditInfo: Boolean,
    val canAddMembers: Boolean,
    val canInviteByLink: Boolean,
    val membersCanSend: Boolean,
    val membersCanEditInfo: Boolean,
    val membersCanAddMembers: Boolean,
    val membersCanInviteByLink: Boolean,
) {
    companion object {
        fun read(json: JsonValue): GroupPermissions = GroupPermissions(
            myRole = json.string("my_role") ?: "member",
            canSendMessages = json.boolean("can_send_messages", fallback = true),
            canEditInfo = json.boolean("can_edit_info", fallback = true),
            canAddMembers = json.boolean("can_add_members", fallback = true),
            canInviteByLink = json.boolean("can_invite_by_link", fallback = false),
            membersCanSend = json.boolean("members_can_send", fallback = true),
            membersCanEditInfo = json.boolean("members_can_edit_info", fallback = true),
            membersCanAddMembers = json.boolean("members_can_add_members", fallback = true),
            membersCanInviteByLink = json.boolean("members_can_invite_by_link", fallback = false),
        )
    }
}

/**
 * What a `system` message records, from its `metadata`.
 *
 * Today the spec defines one kind, `member_joined`, written when a join request is approved. A kind
 * this build does not know reads as [kind] with nothing filled in, so the thread can leave it out
 * rather than print a line it invented.
 */
data class MessageSystem(
    val kind: String,
    val userId: String?,
    val userName: String?,
    val approvedByName: String?,
) {
    companion object {
        fun read(json: JsonValue): MessageSystem {
            val metadata = json.nested("metadata")
            val user = metadata?.nested("user")
            val approver = metadata?.nested("approved_by")
            return MessageSystem(
                kind = metadata?.string("kind") ?: "",
                userId = user?.string("user_id"),
                userName = user?.string("display_name"),
                approvedByName = approver?.string("display_name"),
            )
        }
    }
}

/**
 * One hit from the search that runs across every conversation.
 *
 * The message is the same object the thread draws, so one row model renders both, and the
 * conversation it came from travels with it. [snippet] is the server's own excerpt with the matched
 * words in square brackets, so the app never has to guess where the match was.
 */
data class SearchHitMessage(
    val message: Message,
    val conversationId: String,
    val conversationType: String,
    val conversationName: String,
    val conversationAvatarUrl: String?,
    val snippet: String?,
) {
    companion object {
        fun read(json: JsonValue): SearchHitMessage? {
            val conversation = json.nested("conversation") ?: return null
            val id = conversation.string("id") ?: return null
            return SearchHitMessage(
                message = Message.read(json),
                conversationId = id,
                conversationType = conversation.string("type") ?: "direct",
                conversationName = conversation.string("name") ?: "",
                conversationAvatarUrl = conversation.string("avatar_url"),
                snippet = json.string("snippet"),
            )
        }
    }
}

/** One person waiting to be let into a group. */
data class JoinRequest(
    val id: String,
    val userId: String,
    val displayName: String,
    val avatarUrl: String?,
    val createdAt: String?,
) {
    companion object {
        fun read(json: JsonValue): JoinRequest {
            val user = json.nested("user")
            return JoinRequest(
                id = json.requiredString("id"),
                userId = user?.string("user_id") ?: "",
                displayName = user?.string("display_name") ?: "مستخدم",
                avatarUrl = user?.string("avatar_url"),
                createdAt = json.string("created_at"),
            )
        }
    }
}

data class Group(
    val id: String,
    val name: String,
    val description: String?,
    val avatarUrl: String?,
    val ownerId: String?,
    val memberCount: Int,
    val myRole: String,
    val joinCode: String?,
    val conversationId: String?,
    val lastMessageAt: String?,
    val createdAt: String?,
    /** What a plain member may do, four switches the owner or an admin sets. */
    val membersCanSend: Boolean = true,
    val membersCanEditInfo: Boolean = true,
    /** Whether a join code files a request instead of adding the person. Off unless the owner turns it on. */
    val joinRequestsEnabled: Boolean = false,
    /**
     * The group's disappearing-message timer, in seconds: 0, 86400, 604800 or 7776000.
     *
     * It is the timer new messages take, not a fact about old ones: a message carries its own
     * `expires_at` from the moment it was sent, and changing this later does not reach back.
     */
    val disappearingSeconds: Int = 0,
    val membersCanAddMembers: Boolean = true,
    val membersCanInviteByLink: Boolean = false,
    /** The caller's own four rights, so a composer does not have to infer them from the role. */
    val myPermissions: AdminRights? = null,
) {
    companion object {
        fun read(json: JsonValue): Group = Group(
            id = json.requiredString("id"),
            name = json.string("name") ?: "",
            description = json.string("description"),
            avatarUrl = json.string("avatar_url"),
            ownerId = json.string("owner_id"),
            memberCount = json.int("member_count"),
            myRole = json.string("my_role") ?: "member",
            joinCode = json.string("join_code"),
            membersCanSend = json.boolean("members_can_send", fallback = true),
            membersCanEditInfo = json.boolean("members_can_edit_info", fallback = true),
            joinRequestsEnabled = json.boolean("join_requests_enabled", fallback = false),
            disappearingSeconds = json.int("disappearing_seconds", fallback = 0),
            membersCanAddMembers = json.boolean("members_can_add_members", fallback = true),
            membersCanInviteByLink = json.boolean("members_can_invite_by_link", fallback = false),
            myPermissions = json.nested("my_permissions")?.let { AdminRights.read(it) },
            conversationId = json.string("conversation_id"),
            lastMessageAt = json.string("last_message_at"),
            createdAt = json.string("created_at"),
        )
    }
}

/**
 * The answer to a join-code rotation: the new code and when it was made.
 *
 * The old code stops working the moment this comes back, which is why the screen confirms before
 * it asks and says so afterwards.
 */
data class JoinCodeReset(
    val joinCode: String,
    val rotatedAt: String?,
) {
    companion object {
        fun read(json: JsonValue): JoinCodeReset = JoinCodeReset(
            joinCode = json.requiredString("join_code"),
            rotatedAt = json.string("rotated_at"),
        )
    }
}

data class GroupMember(
    val userId: String,
    val displayName: String,
    val avatarUrl: String?,
    val role: String,
    val joinedAt: String?,
    val points: Int,
    /** An admin's four rights. Null for the owner and for a plain member. */
    val permissions: AdminRights? = null,
) {
    companion object {
        fun read(json: JsonValue): GroupMember = GroupMember(
            userId = json.string("user_id") ?: json.requiredString("id"),
            displayName = json.string("display_name") ?: "",
            avatarUrl = json.string("avatar_url"),
            role = json.string("role") ?: "member",
            joinedAt = json.string("joined_at"),
            permissions = json.nested("permissions")?.let { AdminRights.read(it) },
            points = json.int("points"),
        )
    }
}

// --- chat ----------------------------------------------------------------------------------

/**
 * A conversation. [unreadCount] and [myLastReadSeq] are the server's numbers; the app never
 * counts unread messages itself, because a second device would disagree.
 */
/**
 * One person in a conversation, as the chat screens need them.
 *
 * [userId] is the reference a mention keeps; [name] is what the @ list filters on and what is
 * written into the message; [avatarUrl] is the picture the server has, when it has one. It is not
 * [GroupMember]: a group member carries a role, points and a join date, none of which a mention
 * picker has any use for, and this is also what a conversation body sends.
 */
data class ChatMember(
    val userId: String,
    val name: String,
    val avatarUrl: String? = null,
)

data class Conversation(
    val id: String,
    val type: String,
    val groupId: String?,
    val groupName: String?,
    val peer: PublicUser?,
    val unreadCount: Int,
    val myLastReadSeq: Long,
    val lastMessage: Message?,
    val createdAt: String?,
    /** Persisted on the server per account, and read back from the row rather than remembered. */
    val muted: Boolean = false,
    val archived: Boolean = false,
    val pinned: Boolean = false,
    /**
     * The people in this conversation, as the conversation body carries them.
     *
     * For a group this is the member list the @ picker needs. It is read from the body because the
     * body already carries it; the paginated group endpoint is the fuller list.
     */
    val members: List<ChatMember> = emptyList(),
    /**
     * The caller's rights on this conversation, or null in a direct chat.
     *
     * The server resolves the three layers - owner, an admin's stored rights, the group's switches -
     * into the `can_*` fields, so the app reads those and never re-derives them. It is never absent
     * on a group row and never an empty object; null means there is no group to resolve.
     */
    val groupPermissions: GroupPermissions? = null,
    /**
     * The live pins on this conversation, newest first.
     *
     * The conversation body carries them so opening a chat fills the banner without a second call.
     * A pin whose message has disappeared or been deleted is not among them.
     */
    val pins: List<PinnedMessage> = emptyList(),
) {
    val isGroup: Boolean get() = type == "group"

    /** The pin the banner shows: the newest live one. */
    val topPin: PinnedMessage? get() = pins.firstOrNull()

    /** May this person post here right now. True when there is nothing to ask (a direct chat). */
    val canPost: Boolean get() = groupPermissions?.canSendMessages ?: true

    companion object {
        fun read(json: JsonValue): Conversation = Conversation(
            id = json.requiredString("id"),
            type = json.string("type") ?: "direct",
            groupId = json.string("group_id"),
            groupName = json.objectOrNull("group")?.string("name"),
            peer = json.nested("peer")?.let { PublicUser.read(it) },
            unreadCount = json.int("unread_count"),
            muted = json.boolean("muted", fallback = false),
            archived = json.boolean("archived", fallback = false),
            pinned = json.boolean("pinned", fallback = false),
            groupPermissions = json.nested("group_permissions")?.let { GroupPermissions.read(it) },
            pins = json.array("pins").mapNotNull { PinnedMessage.read(it) },
            members = json.array("members").map { member ->
                ChatMember(
                    userId = member.string("user_id") ?: member.string("id") ?: "",
                    name = member.string("display_name") ?: "",
                    avatarUrl = member.string("avatar_url"),
                )
            }.filter { it.userId.isNotEmpty() },
            myLastReadSeq = json.long("my_last_read_seq"),
            lastMessage = json.nested("last_message")?.let { Message.read(it) },
            createdAt = json.string("created_at"),
        )
    }
}

/**
 * The media a message carries: an image, a voice note or a sticker.
 *
 * [url] is absolute and is served only to a signed-in member of the conversation, so it is never
 * handed to an image loader that would fetch it anonymously: the bytes are read with the
 * session's own header, which is what [com.ramadanplus.data.api.MediaApi.download] is for.
 */
data class MessageMedia(
    val id: String,
    val url: String,
    val kind: String,
    val mimeType: String?,
) {
    companion object {
        fun read(json: JsonValue): MessageMedia = MessageMedia(
            id = json.requiredString("id"),
            url = json.string("url") ?: "",
            kind = json.string("kind") ?: "",
            mimeType = json.string("mime_type"),
        )
    }
}

/**
 * One message.
 *
 * [seq] is the per-conversation, gap-free number the server assigns. It is the only ordering
 * the app may use: [createdAt] is a timestamp, and a device clock is never trusted for order.
 */
/** One emoji and how many people used it on a message; [mine] is true when this account did. */
data class MessageReaction(
    val emoji: String,
    val count: Int,
    val mine: Boolean,
) {
    companion object {
        fun read(json: JsonValue): MessageReaction = MessageReaction(
            emoji = json.requiredString("emoji"),
            count = json.int("count", fallback = 1),
            mine = json.boolean("mine", fallback = false),
        )
    }
}

/**
 * One member a message mentions.
 *
 * [userId] is the reference: it is what the message actually points at, so a member who changes
 * their display name is still the same person in the message. [name] is the name that was written
 * into the body when the sender picked them, kept because it is what the bubble has to mark - the
 * text in the body is the name at the moment of sending, not the name today.
 */
data class MessageMention(
    val userId: String,
    val name: String = "",
)

data class Message(
    val id: String,
    val conversationId: String,
    val seq: Long,
    val senderId: String,
    val senderName: String,
    /**
     * The sender's account is gone: the body is null and there is no name to draw. The app does
     * not decide this from a null body or a null sender - it draws what the flag says.
     */
    val senderDeleted: Boolean = false,
    val type: String,
    val body: String?,
    /** The image, voice note or sticker this message carries, when it carries one. */
    val media: MessageMedia? = null,
    /** How long a voice note runs, from the metadata the sender attached to it. */
    val durationMs: Long? = null,
    /**
     * A greeting card's design id and title, from the metadata the extras half sends.
     *
     * The thread drew a card as a line of text with «بطاقة تهنئة:» in front of it, because these two
     * facts never left the JSON. They are read here, and the bubble draws the card.
     */
    val cardDesign: String? = null,
    val cardTitle: String? = null,
    val replyToMessageId: String?,
    /** The reactions on this message, as the server counts them. Empty when nobody reacted. */
    val reactions: List<MessageReaction> = emptyList(),
    /**
     * What the server says about a view-once message, or null when the message carries none.
     *
     * Read by the media package's own reader, so the wire shape lives in one place: the sender's
     * copy carries `view_once.receipt = { opened_at, opened_by }` and the recipient's carries
     * `can_open`. With read receipts off the sender's copy stays unopened by design.
     */
    val viewOnce: com.ramadanplus.ui.chat.media.ViewOnceServerState? = null,
    /**
     * Whether this account starred it. A star is private: the same message reads false for everyone
     * else, so this is never drawn from a shared field and never shown to the other side.
     */
    val starred: Boolean = false,
    val state: String,
    val createdAt: String,
    val deletedAt: String?,
    /**
     * The members this message mentions, by id.
     *
     * The service sends `mentions` (the ids, in sender order) and `mention_users` (the same people
     * with the name and picture the server has for them today). The name from `mention_users` is
     * what a bubble draws, so a member who renames themselves reads correctly in messages sent
     * before the change. The older `metadata.mentions` carrier is still read, because messages sent
     * by the build before the switch are already stored that way.
     */
    val mentions: List<MessageMention> = emptyList(),
    /**
     * The facts behind a `system` message, when this is one.
     *
     * A system message carries no sender and no body: the server writes what happened into
     * `metadata` and leaves the sender block null. The thread draws the line from these facts and
     * ignores the sender, which is why this is read here rather than by guessing at the body.
     */
    val system: MessageSystem? = null,
    /**
     * When this message disappears, frozen at the moment it was sent, or null if it stays.
     *
     * The group's timer is what a new message takes; a message already sent keeps its own instant,
     * so changing the group's timer never resurrects or kills anything. A countdown reads this and
     * never the group's current setting.
     */
    val expiresAt: String? = null,
) {
    companion object {
        fun read(json: JsonValue): Message {
            val sender = json.objectOrNull("sender")
            return Message(
                id = json.requiredString("id"),
                conversationId = json.string("conversation_id") ?: "",
                seq = json.long("seq"),
                senderId = sender?.string("user_id") ?: "",
                senderName = sender?.string("display_name") ?: "",
                senderDeleted = sender?.boolean("deleted") == true,
                type = json.string("type") ?: "text",
                body = json.string("body"),
                media = json.objectOrNull("media")?.let { MessageMedia.read(it) },
                durationMs = json.nested("metadata")?.long("duration_ms")?.takeIf { it > 0 },
                cardDesign = json.nested("metadata")?.string("design"),
                cardTitle = json.nested("metadata")?.string("title_ar"),
                replyToMessageId = json.string("reply_to_message_id"),
                reactions = json.array("reactions").map { MessageReaction.read(it) },
                starred = json.boolean("starred") == true,
                viewOnce = com.ramadanplus.ui.chat.media.ViewOnceServerState.read(json),
                state = json.string("state") ?: "sent",
                createdAt = json.string("created_at") ?: "",
                deletedAt = json.string("deleted_at"),
                mentions = readMentions(json),
                system = if ((json.string("type") ?: "text") == "system") MessageSystem.read(json) else null,
                expiresAt = json.string("expires_at"),
            )
        }

        /**
         * Reads the mentions off a message, from either carrier.
         *
         * An entry is an object (`{id, name}`, which is what this app sends) or a bare id string,
         * which is the shape a first-class field would most likely take. An entry with no id is
         * dropped: a mention with no id is not a reference to anybody.
         */
        private fun readMentions(json: JsonValue): List<MessageMention> {
            val users = json.array("mention_users")
                .mapNotNull { entry -> mentionEntry(entry) }
            if (users.isNotEmpty()) return users
            val ids = json.array("mentions").mapNotNull { entry -> mentionEntry(entry) }
            if (ids.isNotEmpty()) return ids
            return json.nested("metadata")?.array("mentions").orEmpty().mapNotNull { mentionEntry(it) }
        }

        /** One entry of any of the carriers: `{user_id, display_name}` or a bare id string. */
        private fun mentionEntry(entry: JsonValue): MessageMention? {
            if (entry is JsonValue.Str) {
                return entry.value.takeIf { it.isNotEmpty() }?.let { MessageMention(it) }
            }
            val id = entry.string("user_id") ?: entry.string("id")
            if (id.isNullOrEmpty()) return null
            return MessageMention(
                userId = id,
                name = entry.string("display_name") ?: entry.string("name") ?: "",
            )
        }
    }
}

/** One page of a cursor-paginated list: `{ "items": [...], "next_cursor": "..." | null }`. */
data class Page<T>(val items: List<T>, val nextCursor: String?) {
    val isLast: Boolean get() = nextCursor == null

    companion object {
        fun <T> read(json: JsonValue, item: (JsonValue) -> T): Page<T> =
            Page(items = json.array("items").map(item), nextCursor = json.string("next_cursor"))
    }
}

// --- gifts ---------------------------------------------------------------------------------

/** A gift in the server-owned catalogue. The app never hardcodes this list or its names. */
data class GiftOffer(
    val id: String,
    val nameAr: String,
    val emoji: String,
    val descriptionAr: String?,
    val category: String?,
) {
    companion object {
        fun read(json: JsonValue): GiftOffer = GiftOffer(
            id = json.requiredString("id"),
            nameAr = json.string("name_ar") ?: "",
            emoji = json.string("emoji") ?: "",
            descriptionAr = json.string("description_ar"),
            category = json.string("category"),
        )
    }
}

/**
 * A gift that was actually sent. Symbolic, not currency: no points change hands.
 *
 * `POST /gifts` embeds the whole gift plus `from` and `to`; the received/sent lists embed only
 * `gift` and the other party. Both are read here, with the flat ids as a fallback.
 */
data class UserGift(
    val id: String,
    val giftId: String,
    val giftNameAr: String?,
    val giftEmoji: String?,
    val fromUserId: String,
    /** The sender's name as the server sent it, so the row can name who gave it. */
    val fromName: String? = null,
    val toUserId: String,
    val message: String?,
    val conversationId: String?,
    val createdAt: String?,
    /** The sender's account is gone; a gift someone received stays theirs anyway. */
    val senderDeleted: Boolean = false,
) {
    companion object {
        fun read(json: JsonValue): UserGift {
            val gift = json.objectOrNull("gift")
            val from = json.objectOrNull("from")
            val to = json.objectOrNull("to")
            return UserGift(
                id = json.requiredString("id"),
                giftId = gift?.string("id") ?: json.string("gift_id") ?: "",
                giftNameAr = gift?.string("name_ar"),
                giftEmoji = gift?.string("emoji"),
                fromUserId = from?.string("id") ?: json.string("from_user_id") ?: "",
                fromName = from?.string("display_name")?.takeIf { it.isNotBlank() },

                toUserId = to?.string("id") ?: json.string("to_user_id") ?: "",
                message = json.string("message"),
                conversationId = json.string("conversation_id"),
                createdAt = json.string("created_at"),
                senderDeleted = json.boolean("sender_deleted") || from?.boolean("deleted") == true,
            )
        }
    }
}

// --- points --------------------------------------------------------------------------------

/**
 * The kinds of points event the contract accepts, and the award each one is worth *on the
 * server*. The app posts the kind and a stable `source_id` and nothing else: it never sends an
 * amount, so a modified or buggy client cannot invent points.
 *
 * The amounts come from [AwardKind] in `:core:points` so the local ledger and the server's table
 * have one source in this codebase; `PointsEventKindTest` asserts they still match the contract.
 */
enum class PointsEventKind(val wire: String, val award: AwardKind) {
    QuranPage("quran_page", AwardKind.QuranPage),
    MorningAdhkar("morning_adhkar", AwardKind.MorningAdhkar),
    EveningAdhkar("evening_adhkar", AwardKind.EveningAdhkar),
    DailyDeed("daily_deed", AwardKind.DailyDeed),
    WirdComplete("wird_complete", AwardKind.WardCompletion),
    FajrRecord("fajr_record", AwardKind.Fajr),
    KhatmaComplete("khatma_complete", AwardKind.KhatmaCompletion),
    ;

    companion object {
        fun fromWire(wire: String): PointsEventKind? = entries.firstOrNull { it.wire == wire }
    }
}

/**
 * `GET /points`. Every number here is the server's; the app displays them, it does not derive
 * them. The live service sends `points_to_next_level` and does not send a streak, so [streakDays]
 * is null until a contract version adds it.
 */
data class PointsSnapshot(
    val balance: Int,
    val level: Int,
    val levelNameAr: String?,
    val nextLevelAt: Int,
    val pointsToNextLevel: Int,
    val earnedToday: Int,
    val streakDays: Int?,
) {
    companion object {
        fun read(json: JsonValue): PointsSnapshot = PointsSnapshot(
            balance = json.int("balance"),
            level = json.int("level"),
            levelNameAr = json.string("level_name_ar"),
            nextLevelAt = json.int("next_level_at"),
            pointsToNextLevel = json.int("points_to_next_level"),
            earnedToday = json.int("earned_today"),
            streakDays = json.field("streak_days")?.let { json.int("streak_days") },
        )
    }
}

/**
 * `POST /points/events`. [awarded] is what the server decided to credit; a replay of the same
 * kind and source id comes back as [duplicate] with `awarded = 0`. The live service also sends
 * `badges_unlocked`, which the badges stream reads when it lands.
 */
data class PointsAward(val awarded: Int, val balance: Int, val duplicate: Boolean) {
    companion object {
        fun read(json: JsonValue): PointsAward = PointsAward(
            awarded = json.int("awarded"),
            balance = json.int("balance"),
            duplicate = json.boolean("duplicate"),
        )
    }
}

data class PointsTransaction(
    val id: String,
    val kind: String,
    val amount: Int,
    val balanceAfter: Int,
    val sourceId: String?,
    val createdAt: String?,
) {
    companion object {
        fun read(json: JsonValue): PointsTransaction = PointsTransaction(
            id = json.requiredString("id"),
            kind = json.string("kind") ?: "",
            amount = json.int("amount"),
            balanceAfter = json.int("balance_after"),
            sourceId = json.string("source_id"),
            createdAt = json.string("created_at"),
        )
    }
}

// --- assistant -----------------------------------------------------------------------------

/**
 * One credit a source carries. [label] is what a person reads, [url] where a tap goes, [notice]
 * the licence sentence the source's terms require. [required] says the credit is a condition of
 * using the text at all, not a courtesy.
 */
data class AssistantCredit(
    val required: Boolean,
    val label: String,
    val url: String,
    val notice: String,
) {
    companion object {
        fun read(json: JsonValue): AssistantCredit = AssistantCredit(
            required = json.boolean("required"),
            label = json.string("label") ?: "",
            url = json.string("url") ?: "",
            notice = json.string("notice") ?: "",
        )
    }
}

/**
 * One source an answer rests on, discriminated by [type].
 *
 * Every source carries a reference and its own [credit]. A quran source adds the surah and the
 * ayah; a hadith source adds the collection, the number, the grade and who narrated it. The
 * fields that do not belong to a type are null rather than blank, so the screen can tell "the
 * server did not send it" from "the server sent an empty string".
 */
data class AssistantSource(
    val id: String,
    val type: String,
    val referenceAr: String,
    val text: String,
    val credit: AssistantCredit?,
    val surah: Int?,
    val ayah: Int?,
    val surahName: String?,
    val collection: String?,
    val number: String?,
    val grade: String?,
    val attribution: String?,
    val explanation: String?,
) {
    companion object {
        fun read(json: JsonValue): AssistantSource = AssistantSource(
            id = json.string("id") ?: "",
            type = json.string("type") ?: "",
            referenceAr = json.string("reference_ar") ?: "",
            text = json.string("text") ?: "",
            credit = json.objectOrNull("credit")?.let { AssistantCredit.read(it) },
            surah = json.intOrNull("surah"),
            ayah = json.intOrNull("ayah"),
            surahName = json.string("surah_name"),
            collection = json.string("collection"),
            number = json.string("number"),
            grade = json.string("grade"),
            attribution = json.string("attribution"),
            explanation = json.string("explanation"),
        )
    }
}

/**
 * One answer from the assistant. [confidence] and [disclaimerAr] are part of the contract and
 * belong on screen: the server answers from grounded sources, refuses to issue fatwas and says
 * when a question needs a qualified scholar.
 */
data class AssistantAnswer(
    val answer: String,
    val sources: List<AssistantSource>,
    val confidence: String,
    val disclaimerAr: String?,
    val requestId: String?,
    /**
     * `"grounded"` when the answer rests on sources, `"declined"` when the server refused to
     * answer. A decline is a 200 with Arabic prose and an empty source list, so the screen branches
     * on this and never on `sources.isEmpty()`.
     */
    val status: String = "grounded",
    /** The distinct credits behind the whole answer, for one footer line. */
    val credits: List<AssistantCredit> = emptyList(),
    /** `"no_source"` or `"unverified"` - diagnostic only; both draw the same way. */
    val declineReason: String? = null,
) {
    val declined: Boolean get() = status.equals("declined", ignoreCase = true)

    companion object {
        fun read(json: JsonValue): AssistantAnswer = AssistantAnswer(
            answer = json.string("answer") ?: "",
            sources = json.array("sources").map { AssistantSource.read(it) },
            confidence = json.string("confidence") ?: "limited",
            disclaimerAr = json.string("disclaimer_ar"),
            requestId = json.string("request_id"),
            status = json.string("status") ?: "grounded",
            credits = json.array("credits").map { AssistantCredit.read(it) },
            declineReason = json.string("decline_reason"),
        )
    }
}

/** One past question in the user's own history. */
data class AssistantHistoryItem(
    val id: String,
    val question: String,
    val answer: String?,
    val createdAt: String?,
) {
    companion object {
        fun read(json: JsonValue): AssistantHistoryItem = AssistantHistoryItem(
            id = json.string("id") ?: json.string("request_id") ?: "",
            question = json.string("question") ?: "",
            answer = json.string("answer"),
            createdAt = json.string("created_at"),
        )
    }
}

// --- group membership changes --------------------------------------------------------------

/**
 * `POST /groups/{id}/invites`. The live service answers `{created:[invite_id, ...]}`.
 *
 * An empty [created] with a 201 means **no invite was sent**. The deployed service silently drops
 * an invite to someone who is not a friend, to an id that does not exist and to yourself, all
 * with the same empty list (verified 2026-12-10). The screen must say the invite was not sent,
 * never that it was.
 */
data class InviteOutcome(val created: List<String>) {
    val sent: Boolean get() = created.isNotEmpty()

    companion object {
        fun read(json: JsonValue): InviteOutcome = InviteOutcome(
            created = json.array("created").mapNotNull { (it as? JsonValue.Str)?.value },
        )
    }
}

/**
 * `PATCH /groups/{id}/members/{user_id}`. The live service answers only `{user_id, role}`, not a
 * whole member, so this is not a [GroupMember]: there is no display name or points in it.
 */
data class GroupRoleChange(val userId: String, val role: String) {
    companion object {
        fun read(json: JsonValue): GroupRoleChange = GroupRoleChange(
            userId = json.requiredString("user_id"),
            role = json.string("role") ?: "",
        )
    }
}
