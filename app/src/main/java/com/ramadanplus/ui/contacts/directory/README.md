# ui/contacts/directory — the contacts list, its row sheet, and the media/link search

Three screens' worth of work, in one new package under `ui/contacts/`:

- `ContactsListScreen` — the alphabetical list of the people this account can message, with a
  search field over it (§35 C1, C2 and C4 of `docs/WHATSAPP_IOS_SKIN.md`).
- `ContactActionsSheet` — what a long press on a row offers: message, voice call, video call, the
  person's page (§32 P3, §35 C4).
- `MediaSearchScreen` — §32 P4's "media, links and documents": five filters, a grid for pictures and
  video, a date-grouped list for the rest.

Nothing here edits `ContactInfoScreen`, `NewContactScreen` or any file outside this package. The
wiring it needs is at the bottom.

## What is real, and what the server cannot do

| what | source | state |
| --- | --- | --- |
| the list of people | `GET /friends` (`FriendsApi.friends`, cursor-paged) | real |
| the name, the handle, the picture | the same payload | real; drawn only when present |
| the line under the name | the account's `bio` | real; **nothing** is drawn when there is none — the reference's "Hey there! I am using WhatsApp" is WhatsApp's sentence, not this server's |
| the search field | local filter over the loaded pages, on the name and the handle | real. The reference says "name or number": no endpoint returns a phone number, so the field does not promise one |
| the "on the app" badge | `is_friend` / `friends_since` on the row | real. `/friends` only returns accounts, so it is true on every row from that list; it is read from the payload rather than hardcoded, and a row whose source did not say draws no badge |
| message (row sheet) | `onOpenChat(userId)` → the shell's `chats/with/{userId}` route, which resolves the direct conversation server-side | real |
| contact info (row sheet) | `onOpenProfile(userId)` → the existing `user/{userId}` screen | real |
| voice call, video call (row sheet) | nothing | drawn as **states with the reason**. A call rings a conversation and reaches the other phone over a socket no adapter in this app owns yet (`docs/CALLS_ADAPTER_PLAN.md`), so the rows say it would not ring rather than starting a call that goes nowhere. Pass `CallAvailability.Wired` and the same rows become buttons |
| images, videos, audio in the media screen | the conversation's own messages, read through `GET /conversations/{id}/messages` | real, and **incomplete by construction** — see below |
| links | the same read, taking the addresses out of `text` messages | real |
| documents | nothing | the server has **no document message type at all** (§6 lists `text`, `image`, `voice`, `sticker`, `video`, `image_once`, `video_once`, `gift`, `card`, `achievement`, `quran_position`, `khatma_share`). The filter says so in place instead of pretending to search |

### The route the media screen is missing

`API_SPECIFICATION.md` §6 has `GET /conversations/{id}/search?q=` (text) and nothing that lists a
conversation's media, links or documents. The screen is therefore built against
`ConversationMediaIndex`, and the implementation this build ships, `ThreadScanMediaIndex`, reads the
thread:

- **missing:** `GET /conversations/{id}/media?type=image|video|voice&cursor=` — one route that would
  replace the whole scan. It is named in `ThreadScanMediaIndex.MISSING_ROUTE` and in
  `FilterSupport.ReadFromThread`, so a report or a screen can say it without this file being read.
- what the scan costs, said on screen: the list only knows the messages it has read. Every page
  reports `messagesRead`, the screen prints "اتقريت ١٥٠ رسالة", and it offers "اقرا رسايل أقدم"
  while the read has not reached the start of the conversation. It never implies it saw the whole
  thread.
- two deliberate exclusions: a **view-once** photo or video is not listed (it is sealed and cannot
  be opened again, M11), and a **sticker** is not listed as an image.
- a **document** filter can never fill, for the reason in the table above.

When the route exists, write one `ConversationMediaIndex` over it, pass it to `MediaSearchScreen`'s
model, and this package's screens do not change.

## Language and direction

Every screen takes `language: MediaLanguage = MediaLanguage.Arabic` and prints every word in that
language (§34), with numbers following it. Nothing reads a global switch, because there is not one
yet: when it lands its value is passed in here.

Direction: every row, gap and alignment is written with `start`/`end`, `spacedBy` or an `Alignment`
that follows the layout direction. The only direction-bearing glyph is the back arrow, and it is an
auto-mirrored icon, which is the exception §34 keeps for arrows.

Colour: the screens use `groupsColors()` and `GroupsSkin` and nothing else. No new colours were
added. The two sizes the skin does not have (the media grid's square tile and its 4dp gutter) are
written in the screen with a comment, because they are geometry, not palette.

## What was verified, and what was not

Verified on this machine, with the Kotlin 2.0.21 compiler the project pins:

- `DirectoryPeople`, `DirectoryFormat`, `DirectoryCopy`, `ConversationMediaIndex`,
  `ContactsListModel` and `MediaSearchModel` compile, and 45 behaviour checks pass against fakes of
  `FriendsApi` and `ChatApi`: letter sections and hamza folding, search folding, date labels in both
  languages, duration and host formatting, link extraction, every filter of the media index
  (including the deleted, view-once and sticker exclusions), the contacts model's paging, error and
  search paths, and the media model's per-filter paging.

**Not verified: the three composables were not compiled.** `./gradlew :app:compileDebugKotlin` stops
before Kotlin with *"Android Gradle plugin requires Java 17 to run. You are currently using Java
11"*, and this machine has no Android SDK. `ContactsListScreen.kt`, `ContactActionsSheet.kt` and
`MediaSearchScreen.kt` therefore need one real build before they are trusted; the APIs they call are
the ones `ContactInfoScreen` and `GroupDetailScreen` already use.

## Wiring (not done here — these files are outside this package)

`Routes.kt`:

```kotlin
const val ContactsList = "contacts"
const val MediaSearchPattern = "chats/{conversationId}/media"

fun mediaSearch(conversationId: String): String = "chats/$conversationId/media"
```

`RamadanPlusApp.kt`:

```kotlin
composable(Routes.ContactsList) {
    ContactsListScreen(
        onBack = { navController.popBackStack() },
        onOpenChat = { userId -> navController.navigate(Routes.chatWithUser(userId)) { launchSingleTop = true } },
        onOpenProfile = { userId -> navController.navigate(Routes.userProfile(userId)) { launchSingleTop = true } },
        onOpenFriends = { navController.navigate(Routes.Friends) { launchSingleTop = true } },
        // Null today: the two call rows are then drawn as states with the reason.
        // onStartCall = { userId, video -> /* resolve the direct conversation, then CallsGateway.start */ },
    )
}

composable(
    route = Routes.MediaSearchPattern,
    arguments = listOf(navArgument(Routes.Args.ConversationId) { type = NavType.StringType }),
) { entry ->
    MediaSearchScreen(
        conversationId = entry.arguments?.getString(Routes.Args.ConversationId).orEmpty(),
        onBack = { navController.popBackStack() },
        onOpenMessage = { conversationId, _ ->
            navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
        },
    )
}
```

Two entry points:

- the contacts list from wherever the app wants it (the chats list's "new chat", or the friends
  screen);
- the media screen from the thread's search or from the contact page's "media, links and documents"
  row, which `ContactInfoScreen` currently draws as a status row. That row becomes real when the
  shell passes `onOpenMedia = { navController.navigate(Routes.mediaSearch(conversationId)) }` into
  `ContactInfoScreen` — a defaulted parameter, so the contract's signature still holds.

`ChatThreadScreen` needs nothing: `onOpenMessage` lands on the existing thread route.
