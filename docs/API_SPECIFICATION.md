# API_SPECIFICATION

What the app calls on the server, written from the client's own HTTP layer rather than from memory.
Every row below is a function in `app/src/main/java/com/ramadanplus/data/http/` and the request that
function makes; the file names the function's own file, so a row can be checked against the code
that sends it.

**Base URL:** `https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1` (`data/net/BackendConfig.kt`).
Every path below is relative to it.

**Auth:** a bearer token from the session store, added by `ApiClient`. The three paths that create a
session are marked *no session*: they are the ones a phone calls before it has one. Account-creating
and session-creating calls also carry a device header built by `AppDeps.deviceInfo`.

**Errors:** the server's error body is read by `data/net/ServerMessages.kt`, which prefers the
server's own Arabic sentence when the body has one and falls back to a plain sentence otherwise.
The client never invents a success: a non-2xx answer becomes a `DataResult.Failure` with the kind
(`Validation`, `Unauthorized`, `Conflict`, `Transport`, …) that the screens then render.

**Paging:** list endpoints answer `{items: [...], next_cursor: ...}` and take `cursor`; the client
passes the cursor back unchanged and never builds one.

---

## Accounts and identity — `HttpAccountsApi.kt`

| Call | Request | Notes |
| --- | --- | --- |
| `anonymous(device)` | `POST /auth/anonymous` | no session; creates the guest account, once per install |
| `registerEmail(email, password, displayName, device)` | `POST /auth/email/register` | no session; the email screen's create half |
| `loginEmail(email, password, device)` | `POST /auth/email/login` | no session; the email screen's sign-in half |
| `google(idToken, device)` | `POST /auth/google` | no session; needs a Google client id the app does not have |
| `linkGoogle(idToken)` | `POST /auth/link/google` | attaches a Google identity to the current account |
| `logout()` | `POST /auth/logout` | clears the stored session |
| `deleteAccount()` | `DELETE /accounts/me` | what the account card's «احذف حسابي» calls |
| `me()` | `GET /me` | the account's own profile |
| `updateProfile(...)` | `PATCH /me` | display name and bio |
| `setUsername(username)` | `PUT /me/username` | 409 when the name is taken |
| `usernameAvailable(username)` | `GET /usernames/check?username=` | asked before a save, never after |
| `user(userId)` | `GET /users/{userId}` | one public profile |
| `searchUsers(query)` | `GET /users/search?q=` | refuses a query shorter than the client's own minimum |

## Devices — `HttpDevicesApi.kt`

| Call | Request | Notes |
| --- | --- | --- |
| `register(device)` | `POST /devices` | registers this phone against the account; the deployed Worker requires `fcm_token` (verified 13 Dec 2026) |
| `list()` | `GET /auth/devices` | the account's devices |
| `remove(deviceId)` | `DELETE /auth/devices/{deviceId}` | |

## Prayer, Quran and points — `HttpQuranApi.kt`, `HttpPointsApi.kt`

| Call | Request | Notes |
| --- | --- | --- |
| `progress()` | `GET /quran/progress` | the other phone's place, merged by write instant |
| `saveProgress(...)` | `PUT /quran/progress` | |
| `bookmarks()` | `GET /quran/bookmarks` | |
| `addBookmark(...)` | `POST /quran/bookmarks` | |
| `deleteBookmark(id)` | `DELETE /quran/bookmarks/{id}` | |
| `sharePosition(...)` | `POST /quran/share` | writes a `quran_position` message into a conversation |
| `snapshot()` | `GET /points` | total, level, next level |
| `transactions()` | `GET /points/transactions` | the points log |
| `rewards()` | `GET /me/rewards` | badges, titles, frames, certificates |
| `selectTitle(...)` / `selectFrame(...)` | `PUT /me/rewards` | refuses one that was not earned |
| `report(kind, sourceId)` | `POST /points/events` | a kind and a source id, never an amount |

## Friends — `HttpFriendsApi.kt`, `HttpSocialFriends.kt`

| Call | Request | Notes |
| --- | --- | --- |
| `request(userId)` | `POST /friends/requests` | |
| `requests(incoming, cursor)` | `GET /friends/requests?incoming=&cursor=` | |
| `accept(requestId)` | `POST /friends/requests/{requestId}/accept` | |
| `decline(requestId)` | `POST /friends/requests/{requestId}/decline` | |
| `friends(cursor)` | `GET /friends?cursor=` | |
| `remove(userId)` | `DELETE /friends/{userId}` | |
| `block(userId)` | `POST /blocks` | |
| `report(...)` | `POST /reports` | a reason and a note |
| `shareConversations()` | `GET /conversations` | the conversations a share can go to |
| `shareToConversation(id, payload)` | `POST /conversations/{id}/messages` | the share itself is a message |

## Groups, challenges and the group khatma — `HttpGroupsApi.kt`

| Call | Request | Notes |
| --- | --- | --- |
| `create(name, description)` | `POST /groups` | |
| `mine(cursor)` | `GET /groups?cursor=` | |
| `group(groupId)` | `GET /groups/{groupId}` | |
| `join(joinCode)` | `POST /groups/join` | |
| `members(groupId, cursor)` | `GET /groups/{groupId}/members?cursor=` | |
| `rename(groupId, name)` | `PATCH /groups/{groupId}` | |
| `invite(groupId, userIds)` | `POST /groups/{groupId}/invites` | |
| `acceptInvite(inviteId)` | `POST /groups/invites/{inviteId}/accept` | |
| `kick(groupId, userId)` | `DELETE /groups/{groupId}/members/{userId}` | |
| `setMemberRole(...)` | `PATCH /groups/{groupId}/members/{userId}` | |
| `leave(groupId)` | `POST /groups/{groupId}/leave` | |
| `delete(groupId)` | `DELETE /groups/{groupId}` | |
| `leaderboard(groupId)` | `GET /groups/{groupId}/leaderboard` | |
| `challenges(groupId)` | `GET /groups/{groupId}/challenges` | |
| `createChallenge(...)` | `POST /groups/{groupId}/challenges` | |
| `challenge(challengeId)` | `GET /challenges/{challengeId}` | |
| `joinChallenge(challengeId)` | `POST /challenges/{challengeId}/join` | |
| `khatma(groupId)` | `GET /groups/{groupId}/khatma` | |
| `startKhatma(groupId)` | `POST /groups/{groupId}/khatma` | the server splits the 604 pages |
| `reportKhatmaPages(groupId, pages)` | `POST /groups/{groupId}/khatma/progress` | |
| `remind(...)` | `POST /groups/{groupId}/reminders` | text and time both required by the client |

## Chat — `HttpChatApi.kt`, `HttpMediaApi.kt`

| Call | Request | Notes |
| --- | --- | --- |
| `directConversation(userId)` | `POST /conversations/direct` | |
| `groupConversation(groupId)` | `POST /conversations/group` | |
| `conversations(cursor)` | `GET /conversations?cursor=` | |
| `conversation(id)` | `GET /conversations/{id}` | |
| `messages(id, cursor, limit)` | `GET /conversations/{id}/messages?cursor=&limit=` | ordered by `seq` |
| `send(id, ...)` | `POST /conversations/{id}/messages` | carries a `client_id` so a retry is not a second message |
| `sendMedia(id, ...)` | `POST /conversations/{id}/messages` | type, `media_id`, metadata (a voice note's length) |
| `search(id, query)` | `GET /conversations/{id}/search?q=` | |
| `markDelivered(id, messageIds)` | `POST /conversations/{id}/delivered` | |
| `markRead(id, upToSeq)` | `POST /conversations/{id}/read` | |
| `deleteMessage(messageId)` | `DELETE /messages/{messageId}` | |
| `upload(...)` | `POST /media` | multipart, bytes verbatim |
| `download(url)` | `GET /media/{id}` | with the session's header |

Realtime: a WebSocket (`data/net/WebSocket.kt`) carries the same events; the client checks the
handshake's accept value, masks its frames and reconnects with backoff.

## Gifts — `HttpGiftsApi.kt`

| Call | Request | Notes |
| --- | --- | --- |
| `catalogue()` | `GET /gifts/catalog` | symbolic gifts, not currency |
| `send(toUserId, giftId, message)` | `POST /gifts` | |
| `received(cursor)` | `GET /gifts/received?cursor=` | |
| `sent(cursor)` | `GET /gifts/sent?cursor=` | |
| `thank(giftId)` | `POST /gifts/{giftId}/thank` | |

## The assistant — `HttpAssistantApi.kt`

| Call | Request | Notes |
| --- | --- | --- |
| `ask(question, screen, locale)` | `POST /assistant/ask` | the answer, its sources and its disclaimer are the server's |
| `history()` | `GET /assistant/history` | |

---

## الحالات (statuses) — not implemented, and what the server has to provide

The app now carries a statuses screen (`ui/statuses/`): a status is text, lives 24 hours, is meant for
friends, and is kept on the phone so writing one works with no connection. It is deliberately **not**
wired to any endpoint, because none exists yet: `grep` for `status` across `data/api/` and this
document returned nothing on 2026-12-12. Rather than invent a path and let a screen look finished,
here is the list the backend needs to build. Every row names what the client needs from it, so a
response that omits a field is a field the screen cannot draw.

| Call the client will make | Request | What the client needs back |
| --- | --- | --- |
| `post(text, mediaId?)` | `POST /statuses` | `id`, `createdAt`, `expiresAt`. Text or `mediaId`, at least one; text capped at 280 characters. `mediaId` is the existing `POST /media` upload, so images need no new upload path. |
| `feed(cursor?)` | `GET /statuses` | the live statuses of me and my friends, newest first, paged: `id`, `author {id, displayName, avatarUrl?}`, `text?`, `mediaUrl?`, `createdAt`, `expiresAt`, `seenByMe`, `mine`. Expired statuses must not come back. |
| `markSeen(statusId)` | `POST /statuses/{statusId}/seen` | idempotent; 204 is enough. This is what makes the ring around a friend's circle go quiet, and what feeds `viewerCount`. |
| `viewers(statusId)` | `GET /statuses/{statusId}/viewers` | who saw mine, with their names and when. Only the author may call it; 403 for anyone else. |
| `delete(statusId)` | `DELETE /statuses/{statusId}` | mine only; 204. The phone deletes locally straight away and retries the call, so the endpoint must be idempotent. |
| `seenBy(statusId)` (optional, later) | `GET /statuses/{statusId}` | a single status, for a notification deep link. |

Two rules the client already assumes, so the server should confirm or refuse them explicitly:

- **Friends only.** A status is visible to accepted friends and its author, never to a stranger, and
  never through a public link. The client sends no audience field: the audience is the friend list.
- **24 hours.** `expiresAt` is the server's own answer, not the phone's arithmetic. The phone prunes
  on its own clock as a fallback, so a clock that disagrees shows a status slightly long rather than
  hiding one early.

What the client already does without any of this: writes a status, keeps it across restarts, marks it
as not yet sent, opens it as its author, deletes it, and drops it after a day. What it cannot do is
show a friend's status, count a viewer, or make a status of mine visible to anyone else - which is
exactly the list above.

---

## What this document does not say

- **No request or response schemas beyond the paths.** The bodies are built in the same files and
  read by `data/model/Models.kt`; a schema written from the client's reader would describe what the
  client tolerates, not what the server promises. That half belongs to the backend repository.
- **No rate limits, quotas or retention.** Those are the server's and the client does not know them.
- **No database schema.** Row 1.2 of `PROMPT_CHECKLIST.md` stays open for the same reason: the
  tables live in the backend repository, and inventing them here would be a document that looks
  authoritative and is wrong.

Verified against the code on 2026-12-12 by reading each file in `data/http/`. Where a path is built
inside a function rather than written as a literal, the row above was checked against the string
that function builds.
