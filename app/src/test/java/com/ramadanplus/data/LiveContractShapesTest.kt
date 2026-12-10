package com.ramadanplus.data

import com.ramadanplus.data.json.Json
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Device
import com.ramadanplus.data.model.FriendAcceptance
import com.ramadanplus.data.model.FriendRequest
import com.ramadanplus.data.model.GiftOffer
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.GroupRoleChange
import com.ramadanplus.data.model.InviteOutcome
import com.ramadanplus.data.model.MeProfile
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PointsSnapshot
import com.ramadanplus.data.model.PointsTransaction
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.model.Tokens
import com.ramadanplus.data.model.UserGift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bodies captured from the deployed service (https://ramadan-plus-backend.hmoo-al-king.workers.dev,
 * 2026-12-10) and parsed by the model that reads them in the app.
 *
 * This is the test that keeps the client honest about the real wire format: the contract document
 * left several objects unnamed, and where the live body and the document disagreed the live body
 * won. Tokens and friend codes in these fixtures are redacted; the field names are untouched.
 */
class LiveContractShapesTest {

    private fun json(text: String): JsonValue = Json.parse(text)

    private val INVITE_CREATED = """{"created":["01M9GZ9MKPQP74S330CK4KCG5J"]}"""
    private val INVITE_DROPPED = """{"created":[]}"""
    private val ROLE_CHANGED = """{"user_id":"01M9GZAJXQXZXF7WDX080K0B3C","role":"admin"}"""

    private val REQUEST_CREATED = """{"id": "01M9GYXEQXFNP9KGKVB5V647S2", "from_user_id": "01M9GYX7VY8R548HQ7DW8JMVWE", "to_user_id": "01M9GYXCTZBV1JCVKAK6KAY702", "status": "pending", "message": "رمضان كريم", "created_at": "2026-12-10T21:49:25.117Z"}"""

    private val REQUEST_LIST = """{"items": [{"id": "01M9GYXEQXFNP9KGKVB5V647S2", "direction": "incoming", "user": {"id": "01M9GYX7VY8R548HQ7DW8JMVWE", "display_name": "ضيف 52w", "username": "bc_a939363", "avatar_url": null, "bio": null, "level": 1, "badges_count": 0}, "message": "رمضان كريم", "created_at": "2026-12-10T21:49:25.117Z"}], "next_cursor": null}"""

    private val PUBLIC_USER = """{"id": "01M9GYXCTZBV1JCVKAK6KAY702", "display_name": "ضيف AcA", "username": "bc_b939363", "avatar_url": null, "bio": null, "level": 1, "badges_count": 0, "is_friend": true, "friend_request_state": null}"""

    private val DEVICE_CREATED = """{"id": "01M9GYX7ZZ7Z0YY1SP05P2SG64", "platform": "android", "locale": "ar"}"""

    private val DEVICE_LIST = """{"items": [{"id": "01M9GYX7ZZ7Z0YY1SP05P2SG64", "name": "OPPO A78", "platform": "android", "locale": "ar", "last_seen_at": "2026-12-10T21:49:44.054Z", "created_at": "2026-12-10T21:49:18.207Z"}], "next_cursor": null}"""

    private val GROUP_CREATED = """{"id": "01M9GYY1NGVG23CRS5B9DCQQV8", "name": "bc مجموعة", "description": "اختبار", "avatar_url": null, "owner_id": "01M9GYX7VY8R548HQ7DW8JMVWE", "my_role": "owner", "member_count": 1, "join_code": "B4JN2M", "conversation_id": "01M9GYY1NG69R071NQZDAM1JEM", "last_message_at": null, "created_at": "2026-12-10T21:49:44.496Z"}"""

    private val GROUP_MEMBERS = """{"items": [{"user_id": "01M9GYX7VY8R548HQ7DW8JMVWE", "display_name": "ضيف 52w", "avatar_url": null, "role": "owner", "joined_at": "2026-12-10T21:49:44.496Z", "points": 5}], "next_cursor": null}"""

    private val GIFT_CATALOGUE = """{"items": [{"id": "gift_lantern", "name_ar": "فانوس رمضان", "emoji": "🏮", "description_ar": "فانوس يضيء المحادثة.", "category": "classic"}, {"id": "gift_dates", "name_ar": "تمر الإفطار", "emoji": "🌴", "description_ar": "طبق تمر للإفطار.", "category": "iftar"}, {"id": "gift_water", "name_ar": "كوب ماء", "emoji": "💧", "description_ar": "ماء بارد على الإفطار.", "category": "iftar"}, {"id": "gift_coffee", "name_ar": "قهوة السحور", "emoji": "☕", "description_ar": "فنجان قهوة للسحور.", "category": "suhoor"}, {"id": "gift_moon", "name_ar": "هلال", "emoji": "🌙", "description_ar": "هلال رمضان.", "category": "classic"}, {"id": "gift_star", "name_ar": "نجمة", "emoji": "⭐", "description_ar": "نجمة في سماء رمضان.", "category": "classic"}, {"id": "gift_quran", "name_ar": "مصحف", "emoji": "📖", "description_ar": "مصحف هدية.", "category": "quran"}, {"id": "gift_beads", "name_ar": "سبحة", "emoji": "📿", "description_ar": "سبحة للذكر.", "category": "worship"}, {"id": "gift_prayer_mat", "name_ar": "سجادة صلاة", "emoji": "🕌", "description_ar": "سجادة صلاة.", "category": "worship"}, {"id": "gift_roses", "name_ar": "ورد", "emoji": "🌹", "description_ar": "وردة تهنئة.", "category": "greeting"}, {"id": "gift_dua", "name_ar": "دعوة", "emoji": "🤲", "description_ar": "دعوة صادقة.", "category": "greeting"}, {"id": "gift_heart", "name_ar": "قلب", "emoji": "💚", "description_ar": "محبة في الله.", "category": "greeting"}, {"id": "gift_sweet", "name_ar": "حلوى العيد", "emoji": "🍬", "description_ar": "حلوى العيد.", "category": "eid"}, {"id": "gift_fireworks", "name_ar": "فرحة العيد", "emoji": "🎉", "description_ar": "فرحة العيد.", "category": "eid"}, {"id": "gift_kahk", "name_ar": "كحك العيد", "emoji": "🥮", "description_ar": "كحك العيد.", "category": "eid"}], "version": "1"}"""

    private val GIFT_SENT = """{"id": "01M9GYY2QYVKBEDR2TT55HPM7Z", "gift": {"id": "gift_lantern", "name_ar": "فانوس رمضان", "emoji": "🏮", "description_ar": "فانوس يضيء المحادثة.", "category": "classic"}, "from": {"id": "01M9GYX7VY8R548HQ7DW8JMVWE", "display_name": "ضيف 52w", "username": "bc_a939363", "avatar_url": null, "bio": null, "level": 1, "badges_count": 0}, "to": {"id": "01M9GYXCTZBV1JCVKAK6KAY702", "display_name": "ضيف AcA", "username": "bc_b939363", "avatar_url": null, "bio": null, "level": 1, "badges_count": 0}, "message": "لك", "conversation_id": null, "created_at": "2026-12-10T21:49:45.598Z"}"""

    private val GIFT_LIST = """{"items": [{"id": "01M9GYY2QYVKBEDR2TT55HPM7Z", "gift": {"id": "gift_lantern", "name_ar": "فانوس رمضان", "emoji": "🏮", "description_ar": "فانوس يضيء المحادثة.", "category": "classic"}, "to": {"id": "01M9GYXCTZBV1JCVKAK6KAY702", "display_name": "ضيف AcA", "username": "bc_b939363", "avatar_url": null, "bio": null, "level": 1, "badges_count": 0}, "message": "لك", "created_at": "2026-12-10T21:49:45.598Z"}], "next_cursor": null}"""

    private val POINTS = """{"balance": 5, "level": 1, "level_name_ar": "بداية الطريق", "next_level_at": 100, "points_to_next_level": 95, "earned_today": 5}"""

    private val TRANSACTIONS = """{"items": [{"id": "01M9GYXTQJBFJ5SFN21T4DP7ZA", "kind": "quran_page", "amount": 5, "balance_after": 5, "source_id": "bc-test:page:1", "created_at": "2026-12-10T21:49:37.394Z"}], "next_cursor": null}"""

    private val MESSAGE = """{"id": "01M9GYXQT9X38CGEHKVMC3Z5R7", "conversation_id": "01M9GYXFC50RREK5EDV3Z4T7QX", "seq": 1, "sender": {"user_id": "01M9GYX7VY8R548HQ7DW8JMVWE", "display_name": "ضيف 52w", "avatar_url": null}, "type": "text", "body": "السلام عليكم", "media": null, "metadata": {}, "reply_to_message_id": null, "state": "sent", "created_at": "2026-12-10T21:49:34.409Z", "edited_at": null, "deleted_at": null}"""

    private val CONVERSATION = """{"id": "01M9GYXFC50RREK5EDV3Z4T7QX", "type": "direct", "group_id": null, "peer": {"id": "01M9GYXCTZBV1JCVKAK6KAY702", "display_name": "ضيف AcA", "username": "bc_b939363", "avatar_url": null, "bio": null, "level": 1, "badges_count": 0}, "group": null, "members": [{"user_id": "01M9GYX7VY8R548HQ7DW8JMVWE", "display_name": "ضيف 52w", "avatar_url": null, "role": "member"}, {"user_id": "01M9GYXCTZBV1JCVKAK6KAY702", "display_name": "ضيف AcA", "avatar_url": null, "role": "member"}], "last_message": null, "unread_count": 0, "my_last_read_seq": 0, "created_at": "2026-12-10T21:49:25.765Z"}"""

    private val ACCEPTANCE = """{"friend": {"id": "01M9GYXCTZBV1JCVKAK6KAY702", "display_name": "ضيف AcA", "username": "bc_b939363", "avatar_url": null, "bio": null, "level": 1, "badges_count": 0}, "conversation_id": "01M9GYXFC50RREK5EDV3Z4T7QX"}"""

    private val REFRESH = """{"tokens": {"access_token": "at-redacted", "access_expires_at": "2026-12-10T22:19:56.000Z", "refresh_token": "rt-redacted", "refresh_expires_at": "2027-02-08T21:49:56.892Z", "token_type": "Bearer"}}"""

    private val ME = """{"id": "01M9GYX7VY8R548HQ7DW8JMVWE", "display_name": "ضيف 52w", "username": "bc_a939363", "avatar_url": null, "bio": null, "level": 1, "points": 5, "points_to_next_level": 95, "badges_count": 0, "friend_code": "RM0000", "account_type": "anonymous", "email": null, "email_verified": false, "created_at": "2026-12-10T21:49:18.078Z", "counters": {"friends": 1, "fajr_days": 0, "bookmarks": 0}, "settings": {"phone_visible_to_friends": false, "read_receipts": true, "status_visibility": "friends", "notifications": {"prayer": true, "suhoor": true, "iftar": true, "adhkar": true, "wird": true, "fajr": true, "daily_deed": true, "messages": true, "gifts": true, "groups": true}, "quiet_hours": {"from": null, "to": null, "enabled": false}, "locale": "ar", "theme": "dark"}}"""

    @Test
    fun `a friend request as created carries flat user ids and a status`() {
        val request = FriendRequest.read(json(REQUEST_CREATED))
        assertEquals("01M9GYX7VY8R548HQ7DW8JMVWE", request.fromUserId)
        assertEquals("01M9GYXCTZBV1JCVKAK6KAY702", request.toUserId)
        assertEquals("pending", request.status)
        assertEquals("رمضان كريم", request.message)
        assertNull("the created shape embeds no user object", request.otherUser)
    }

    @Test
    fun `a friend request in the list carries direction and the other user`() {
        val page = Page.read(json(REQUEST_LIST)) { FriendRequest.read(it) }
        val request = page.items.single()
        assertEquals("incoming", request.direction)
        assertEquals("bc_a939363", request.otherUser?.username)
        assertNull("the list shape has no status", request.status)
        assertNull("the list shape has no flat ids", request.fromUserId)
        assertTrue(page.isLast)
    }

    @Test
    fun `a public user carries a badge count, not a badge list`() {
        val user = PublicUser.read(json(PUBLIC_USER))
        assertEquals("bc_b939363", user.username)
        assertEquals(0, user.badgesCount)
        assertTrue(user.isFriend)
        assertNull(user.friendRequestState)
    }

    @Test
    fun `a device carries its display name as name and its last seen time`() {
        val page = Page.read(json(DEVICE_LIST)) { Device.read(it) }
        val device = page.items.single()
        assertEquals("OPPO A78", device.deviceName)
        assertEquals("android", device.platform)
        assertEquals("2026-12-10T21:49:44.054Z", device.lastSeenAt)

        // POST /devices answers a server id and does not echo the name.
        val created = Device.read(json(DEVICE_CREATED))
        assertEquals("01M9GYX7ZZ7Z0YY1SP05P2SG64", created.id)
        assertNull(created.deviceName)
    }

    @Test
    fun `a group carries its owner, join code and conversation`() {
        val group = Group.read(json(GROUP_CREATED))
        assertEquals("01M9GYX7VY8R548HQ7DW8JMVWE", group.ownerId)
        assertEquals("01M9GYY1NG69R071NQZDAM1JEM", group.conversationId)
        assertEquals("B4JN2M", group.joinCode)
        assertEquals("owner", group.myRole)
        assertEquals(1, group.memberCount)
    }

    @Test
    fun `a group member carries a role and points`() {
        val member = Page.read(json(GROUP_MEMBERS)) { GroupMember.read(it) }.items.single()
        assertEquals("owner", member.role)
        assertEquals(5, member.points)
        assertEquals("01M9GYX7VY8R548HQ7DW8JMVWE", member.userId)
    }

    @Test
    fun `the gift catalogue is wrapped in items with a version`() {
        val offers = json(GIFT_CATALOGUE).array("items").map { GiftOffer.read(it) }
        assertEquals("gift_lantern", offers.first().id)
        assertEquals("فانوس رمضان", offers.first().nameAr)
        assertEquals("🏮", offers.first().emoji)
        assertEquals("classic", offers.first().category)
    }

    @Test
    fun `a sent gift embeds the gift, the sender and the recipient`() {
        val gift = UserGift.read(json(GIFT_SENT))
        assertEquals("gift_lantern", gift.giftId)
        assertEquals("فانوس رمضان", gift.giftNameAr)
        assertEquals("🏮", gift.giftEmoji)
        assertEquals("01M9GYX7VY8R548HQ7DW8JMVWE", gift.fromUserId)
        assertEquals("01M9GYXCTZBV1JCVKAK6KAY702", gift.toUserId)
        assertEquals("لك", gift.message)
    }

    @Test
    fun `a gift in the sent list has no sender object`() {
        val gift = Page.read(json(GIFT_LIST)) { UserGift.read(it) }.items.single()
        assertEquals("gift_lantern", gift.giftId)
        assertEquals("01M9GYXCTZBV1JCVKAK6KAY702", gift.toUserId)
        assertEquals("the list shape omits the sender, so it reads as empty", "", gift.fromUserId)
    }

    @Test
    fun `points carry the next level threshold and no streak`() {
        val snapshot = PointsSnapshot.read(json(POINTS))
        assertEquals(5, snapshot.balance)
        assertEquals(1, snapshot.level)
        assertEquals("بداية الطريق", snapshot.levelNameAr)
        assertEquals(100, snapshot.nextLevelAt)
        assertEquals(95, snapshot.pointsToNextLevel)
        assertEquals(5, snapshot.earnedToday)
        assertNull("the live service sends no streak", snapshot.streakDays)
    }

    @Test
    fun `a points transaction carries its kind, amount and source`() {
        val entry = Page.read(json(TRANSACTIONS)) { PointsTransaction.read(it) }.items.single()
        assertEquals("quran_page", entry.kind)
        assertEquals(5, entry.amount)
        assertEquals(5, entry.balanceAfter)
        assertEquals("bc-test:page:1", entry.sourceId)
    }

    @Test
    fun `a message carries the server seq and the sender snapshot`() {
        val message = Message.read(json(MESSAGE))
        assertEquals(1L, message.seq)
        assertEquals("text", message.type)
        assertEquals("السلام عليكم", message.body)
        assertEquals("sent", message.state)
        assertEquals("ضيف 52w", message.senderName)
        assertNull(message.deletedAt)
    }

    @Test
    fun `a direct conversation carries its peer and its members`() {
        val conversation = Conversation.read(json(CONVERSATION))
        assertEquals("direct", conversation.type)
        assertEquals("bc_b939363", conversation.peer?.username)
        assertNull(conversation.groupId)
    }

    @Test
    fun `accepting a request answers the friend and the new conversation`() {
        val acceptance = FriendAcceptance.read(json(ACCEPTANCE))
        assertEquals("bc_b939363", acceptance.friend.username)
        assertEquals("01M9GYXFC50RREK5EDV3Z4T7QX", acceptance.conversationId)
    }

    @Test
    fun `refresh answers the tokens inside a wrapper`() {
        val root = json(REFRESH)
        val tokens = Tokens.read(root.objectOrNull("tokens") ?: root)
        assertEquals("at-redacted", tokens.accessToken)
        assertEquals("rt-redacted", tokens.refreshToken)
        assertEquals("2026-12-10T22:19:56.000Z", tokens.accessExpiresAt)
    }

    @Test
    fun `an invite answers the ids it created, and an empty list when it created none`() {
        val sent = InviteOutcome.read(json(INVITE_CREATED))
        assertTrue(sent.sent)
        assertEquals(listOf("01M9GZ9MKPQP74S330CK4KCG5J"), sent.created)

        // The live service answers this exact body for a non-friend, an unknown id and yourself.
        assertTrue("an empty created list means no invite was sent", !InviteOutcome.read(json(INVITE_DROPPED)).sent)
    }

    @Test
    fun `a role change answers only the user and the role`() {
        val change = GroupRoleChange.read(json(ROLE_CHANGED))
        assertEquals("01M9GZAJXQXZXF7WDX080K0B3C", change.userId)
        assertEquals("admin", change.role)
    }

    @Test
    fun `my own profile counts bookmarks, not khatma pages`() {
        val profile = MeProfile.read(json(ME))
        assertEquals(1, profile.counters.friends)
        assertEquals(0, profile.counters.bookmarks)
        assertEquals(95, profile.user.pointsToNextLevel)
        assertEquals("anonymous", profile.user.accountType)
    }
}
