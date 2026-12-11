# Navigation contract, v1

For the four feature streams: friends, groups, chat, gifts. This is the boundary that lets them
build in parallel without editing the same file. It is written by the build stream, which owns the
navigation shell.

## 1. Who owns which files

The build stream owns these. A stream does not edit them, and sends a patch instead if it thinks
one must change:

- `app/src/main/java/com/ramadanplus/ui/RamadanPlusApp.kt` (the NavHost and the bottom bar)
- `app/src/main/java/com/ramadanplus/ui/Screens.kt` (the five tab screens and the account tab)
- `app/src/main/java/com/ramadanplus/ui/nav/Routes.kt` (every route string)
- `app/src/main/java/com/ramadanplus/ui/nav/AppDeps.kt` (how a screen reaches the server)
- `app/src/main/java/com/ramadanplus/MainActivity.kt`
- `app/build.gradle.kts` and every other build file: no stream adds a dependency line
- everything under `app/src/main/java/com/ramadanplus/data/`

A stream owns exactly one directory and nothing outside it:

| stream | owns |
|---|---|
| friends | `ui/friends/` |
| groups | `ui/groups/` |
| chat | `ui/chat/` |
| gifts | `ui/gifts/` |

Tests for a stream's own screens live beside it under `app/src/test/java/com/ramadanplus/ui/<feature>/`.
No stream adds to the instrumented device suite.

## 2. Routes

Single source of truth is `ui/nav/Routes.kt`. These are the names; do not invent a route string and
do not build one by hand - use the builder function.

| route | pattern | builder | opened from |
|---|---|---|---|
| Friends | `friends` | `Routes.Friends` | account tab row "الأصدقاء" |
| Friend requests | `friends/requests` | `Routes.FriendRequests` | a button on the friends screen |
| User profile | `user/{userId}` | `Routes.userProfile(userId)` | friend row, search result, member row |
| Groups | `groups` | `Routes.Groups` | account tab row "المجموعات" |
| Group detail | `groups/{groupId}` | `Routes.groupDetail(groupId)` | groups list row, invite acceptance |
| Chat list | `chats` | `Routes.ChatList` | account tab row "المحادثات" |
| Chat thread | `chats/{conversationId}` | `Routes.chatThread(conversationId)` | chat list row, friend row, group detail, after accepting a friend request |
| Chat with a person | `chats/with/{userId}` | `Routes.chatWithUser(userId)` | user profile "المحادثة" |
| Gifts | `gifts` | `Routes.Gifts` | account tab row "الهدايا" |
| Send a gift | `gifts/send/{userId}` | `Routes.giftSend(userId)` | user profile, "أهدِ هدية" |

Every id in a route is a server id: a user id, a group id or a conversation id, all opaque and
already URL-safe. A display name, a username or a phone number never goes in a route.

## 3. Entry points

The registration file calls these functions, so the names and the parameter lists are fixed. A
rename or a reordered parameter breaks the build for everyone.

```kotlin
// ui/friends/FriendsScreen.kt
@Composable fun FriendsScreen(
    onOpenChat: (conversationId: String) -> Unit,
    onOpenProfile: (userId: String) -> Unit,
)

// ui/friends/FriendRequestsScreen.kt
@Composable fun FriendRequestsScreen(
    onOpenChat: (conversationId: String) -> Unit,
    onOpenProfile: (userId: String) -> Unit,
)

// ui/friends/UserProfileScreen.kt
@Composable fun UserProfileScreen(
    userId: String,
    onOpenChat: (userId: String) -> Unit,
    onGift: (userId: String) -> Unit,
)

// ui/groups/GroupsScreen.kt
@Composable fun GroupsScreen(onOpenGroup: (groupId: String) -> Unit)

// ui/groups/GroupDetailScreen.kt
@Composable fun GroupDetailScreen(
    groupId: String,
    onOpenChat: (conversationId: String) -> Unit,
)

// ui/chat/ChatListScreen.kt
@Composable fun ChatListScreen(onOpenThread: (conversationId: String) -> Unit)

// ui/chat/ChatThreadScreen.kt
@Composable fun ChatThreadScreen(conversationId: String)

// ui/chat/ChatWithUserScreen.kt
@Composable fun ChatWithUserScreen(
    userId: String,
    onOpenThread: (conversationId: String) -> Unit,
)

// ui/gifts/GiftsScreen.kt
@Composable fun GiftsScreen(onSendTo: (userId: String) -> Unit)

// ui/gifts/GiftSendScreen.kt
@Composable fun GiftSendScreen(userId: String, onSent: () -> Unit)
```

The profile's `onOpenChat` takes a user id, not a conversation id, and the registration sends it to
`chats/with/{userId}`: the profile never learns a conversation id (the friends endpoints return one
only at the moment a request is accepted), and chat resolves or creates the direct thread from a
user id, which the server makes idempotent. The friends list and the requests page keep the
conversation id they were just given, because accepting a request is what creates the thread.

Cross-feature movement happens only through these callbacks. `ui/chat/` never imports
`ui/friends/`, and a thread is opened by its id string, nothing else.

Going back is the system back button, which the NavHost handles. If a screen needs a visible back
control, add `onBack: () -> Unit` as the last parameter and say so; the registration passes
`navController::popBackStack`.

## 4. How a screen reaches the server

One provider, owned by the build stream, in `ui/nav/AppDeps.kt`:

```kotlin
object AppDeps {
    fun data(context: Context): RamadanPlusData   // the process-wide real wiring
    fun session(context: Context): SessionStore   // who is signed in, and sign-out
}
```

Use it from your ViewModel factory:

```kotlin
class FriendsViewModel(private val friends: FriendsApi, private val accounts: AccountsApi) : ViewModel() {
    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            FriendsViewModel(AppDeps.data(context).friends, AppDeps.data(context).accounts) as T
    }
}
```

Never construct `RamadanPlusData`, `ApiClient`, `BackendConfig` or a URL in a screen or a view
model. Never call `accounts.anonymous()`: the deployed service creates a brand new account on every
call, so calling it again abandons the old account and everything on it. Sign-in and sign-out are
the build stream's.

## 5. Which stream calls which endpoint

One owner per fact. A screen that needs another feature's data navigates to it instead of calling
its API.

- **friends**: `friends.requests(incoming = true|false)`, `friends.friends()`, `friends.request()`,
  `friends.accept()`, `friends.decline()`, `friends.remove()`, `accounts.searchUsers()`,
  `accounts.user()`.
- **groups**: `groups.mine()`, `groups.group()`, `groups.create()`, `groups.join()`,
  `groups.members()`, `groups.invite()`, `groups.acceptInvite()`, `groups.kick()`,
  `groups.setMemberRole()`, `groups.rename()`, `groups.leave()`. Group detail reads
  `group.conversationId` and calls `onOpenChat(it)`; it does not create the conversation.
- **chat**: `chat.conversations()`, `chat.conversation()`, `chat.messages()`, `chat.send()`,
  `chat.markRead()`, `chat.deleteMessage()`, and the two creators `chat.directConversation()` and
  `chat.groupConversation()` - the only place a conversation is created. `chat.directConversation()`
  is what `ChatWithUserScreen` calls, so a screen that holds a user id and no conversation id still
  reaches the thread without creating one of its own.
- **gifts**: `gifts.catalogue()`, `gifts.send()`, `gifts.received()`, `gifts.sent()`,
  `gifts.thank()`.

## 6. Rules the API itself imposes, not style

These come from `data/api/*.kt` and from the contract's notes. A screen that breaks one shows the
person something false.

- Messages are ordered by `seq`. `createdAt` comes from a device clock and is never the ordering key.
- A resend reuses the same `clientId`, so a retry cannot duplicate a message.
- Unread counts and read positions come from the server. The app does not count them itself.
- A gift is symbolic: no price, no points, never a balance going down.
- An invite happened only if `InviteOutcome.sent` is non-empty. The deployed service drops an invite
  to a non-friend without an error.
- A group owner cannot leave: `leave` answers `conflict`. Offer transfer or delete instead of
  pretending the leave worked.
- Removing a friend keeps the conversation but sending in it stops working. Do not promise more.
- There is no end-to-end encryption in v1. No screen may claim it.
- Every failure path draws the real error, including `not_configured`. No mock data, no spinner that
  never ends, no button that does nothing.

## 7. Until the shell lands

The account tab rows and the route registration ship in one commit from the build stream. Until
that commit, a stream's screens exist and are not reachable from the UI. That is expected, not a bug.
