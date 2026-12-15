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

    // The account by email: the screen the prompt asks for beside the guest account.
    const val EmailAccount = "account/email"

    // The local backup: one file out, one file back in, no server.
    const val Backup = "account/backup"

    // Friends.
    const val Friends = "friends"

    /** The contacts directory: every person, with the letter sections and the actions sheet. */
    /** The accounts flow: welcome, country, phone, code. One destination, four steps. */
    const val Onboarding = "onboarding"

    /**
     * The same flow, opened on the number field.
     *
     * The messaging tab opens here (main, 14 December): tapping واتساب must say "sign in with your
     * number", and in his design the number is the account, so signing in and creating one are the
     * same action - a welcome screen with two doors invents a distinction the app does not make.
     */
    const val OnboardingPhone = "onboarding/phone"

    const val ContactsList = "contacts"

    /** A conversation's media, links and documents. `{conversationId}` is the argument. */
    const val MediaSearchPattern = "chats/{conversationId}/media"

    fun mediaSearch(conversationId: String): String = "chats/$conversationId/media"

    /**
     * الحالات: what a person posts for their friends for a day. Reached from the friends screen, and
     * deliberately not under `friends/` - it is its own thing, not a friend's page.
     */
    const val Statuses = "statuses"

    /** §24: my own status, where the privacy row lives. */
    const val MyStatus = "statuses/mine"

    /** الخصوصية: the two account switches the server keeps - phone visibility and read receipts. */
    const val Privacy = "account/privacy"

    // §29 / §35 / §38: communities and channels. The static segments are registered before the
    // {id} patterns in the NavHost, or "new" is read as an id.
    const val Communities = "communities"
    const val NewCommunity = "communities/new"
    const val CommunityPattern = "communities/{communityId}"
    // §25 / §35 / §38: calls. A call is named by conversation while ringing and by call id after.
    // §37: invites, the QR code, and adding groups.
    const val InviteScan = "invite/scan"
    const val InviteMyCode = "invite/my-code"
    const val InviteGroupPattern = "invite/group/{groupId}"
    const val InviteAddGroups = "invite/add-groups"

    fun inviteGroup(groupId: String): String = "invite/group/$groupId"

    // §32 / §36: the attachment sheet's destinations and a conversation's contact info.
    const val ContactInfoPattern = "chats/{conversationId}/info"
    const val NewContact = "contacts/new"

    fun contactInfo(conversationId: String): String = "chats/$conversationId/info"

    const val Calls = "calls"
    const val NewCall = "calls/new"
    const val CallDetailsPattern = "calls/{callId}"

    fun callDetails(callId: String): String = "calls/$callId"

    const val ChannelsGuide = "channels"
    const val NewChannel = "channels/new"
    const val ChannelPattern = "channels/{channelId}"
    const val ChannelInfoPattern = "channels/{channelId}/info"

    fun community(communityId: String): String = "communities/$communityId"
    fun channel(channelId: String): String = "channels/$channelId"
    fun channelInfo(channelId: String): String = "channels/$channelId/info"
    const val UserProfilePattern = "user/{userId}"

    fun userProfile(userId: String): String = "user/$userId"

    // Groups.
    const val Groups = "groups"
    const val GroupDetailPattern = "groups/{groupId}"

    fun groupDetail(groupId: String): String = "groups/$groupId"

    // RAMADAN CHAT.
    const val ChatList = "chats"

    /** §19: every conversation's notifications in one screen, opened from the chat list. */
    const val Notifications = "notifications"

    /**
     * The mode's own «حسابي». A separate route, not the religious account tab: main compared the two
     * against WhatsApp and the religious screen is the biggest mismatch in the mode, and it has to
     * stay as it is for the religious side.
     */
    const val ModeYou = "mode/you"

    /** The About page as a route, so the mode's settings list can open it like any other screen. */
    const val AboutCredits = "about/credits"
    const val ChatThreadPattern = "chats/{conversationId}"
    const val ChatWithUserPattern = "chats/with/{userId}"

    fun chatThread(conversationId: String): String = "chats/$conversationId"

    /**
     * A thread opened by the person, not by the conversation. The profile screen never learns a
     * conversation id - the friends endpoints return one only at the moment a request is accepted -
     * so chat resolves or creates the direct thread from a user id, which is idempotent on the
     * server. Three segments, so it cannot be confused with `chats/{conversationId}`.
     */
    fun chatWithUser(userId: String): String = "chats/with/$userId"

    // The assistant. No arguments: it reads the session, it does not take a subject.
    const val Assistant = "assistant"

    // Rewards: points, badges, certificates, titles and frames. Every screen reads the server;
    // none of them takes an id, because the account in the session is the subject of all of them.
    const val Rewards = "rewards"
    const val RewardsBadges = "rewards/badges"
    const val RewardsCertificates = "rewards/certificates"
    const val RewardsTitles = "rewards/titles"
    const val RewardsFrames = "rewards/frames"
    const val PointsHistory = "rewards/history"

    /** Your own username and friend code: how another person finds you. */
    const val Identity = "account/identity"

    // Phase 13 extras B: greeting cards, the family hub and the wird plan.
    const val GreetingCards = "extras/cards"
    const val FamilyHub = "extras/family"
    const val Wird = "extras/wird"

    // The Ramadan duas the app carries. Bundled, so it opens at iftar with no connection.
    const val Duas = "duas"

    // Gifts.
    const val Gifts = "gifts"
    const val GiftSendPattern = "gifts/send/{userId}"

    fun giftSend(userId: String): String = "gifts/send/$userId"

    /** The argument names, so a screen reads them from one place instead of retyping them. */
    object Args {
        const val CommunityId = "communityId"
        const val ChannelId = "channelId"
        const val CallId = "callId"
        const val UserId = "userId"
        const val GroupId = "groupId"
        const val ConversationId = "conversationId"
    }
}
