package com.ramadanplus.ui.nav

/**
 * Every route in the app, in one place.
 *
 * The four feature streams build their screens in parallel and none of them edits navigation, so
 * this object is the whole contract between them and the shell: a stream asks for a route by name,
 * never by writing a string. `docs/NAVIGATION_CONTRACT.md` is the prose half of the same contract.
 *
 * Every id in a route is a server id - a user id, a group id, a conversation id. They are opaque and
 * already URL-safe. A display name, a username or a phone number never goes in a route: it would
 * need encoding, it would leak into a back stack, and it is not an identity.
 */
object Routes {

    // Friends.
    const val Friends = "friends"
    const val FriendRequests = "friends/requests"
    const val UserProfilePattern = "user/{userId}"

    fun userProfile(userId: String): String = "user/$userId"

    // Groups.
    const val Groups = "groups"
    const val GroupDetailPattern = "groups/{groupId}"

    fun groupDetail(groupId: String): String = "groups/$groupId"

    // RAMADAN CHAT.
    const val ChatList = "chats"
    const val ChatThreadPattern = "chats/{conversationId}"

    fun chatThread(conversationId: String): String = "chats/$conversationId"

    // The assistant. No arguments: it reads the session, it does not take a subject.
    const val Assistant = "assistant"

    // Gifts.
    const val Gifts = "gifts"
    const val GiftSendPattern = "gifts/send/{userId}"

    fun giftSend(userId: String): String = "gifts/send/$userId"

    /** The argument names, so a screen reads them from one place instead of retyping them. */
    object Args {
        const val UserId = "userId"
        const val GroupId = "groupId"
        const val ConversationId = "conversationId"
    }
}
