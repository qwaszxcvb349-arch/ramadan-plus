# ui/contacts — §32 P1–P6 and §36 N1–N4

Two screens from `docs/WHATSAPP_IOS_SKIN.md`:

- `ContactInfoScreen` — §32's contact page (frames 224/225).
- `NewContactScreen` — §36's new contact (frames 232/233).

Both take `language: MediaLanguage = MediaLanguage.Arabic` and print every word in that language
(§34), with numbers following it. Neither reads a global language switch, because there is not one
yet: when it lands its value is passed in here.

## Contact info — what is real

| row | source | what it does |
| --- | --- | --- |
| message | P3 | `onOpenChat(conversationId)` |
| mute switch | P5 | `chat.setSettings(muted = …)` — the one notification setting the server stores |
| block / unblock | P6 | `friends.block` / `friends.unblock` (the deployed service answers both) |
| report | P6 | `friends.report` with one of the four reasons the endpoint accepts |
| remove from friends | P1 more menu | `friends.remove` |
| copy username | P1 more menu | local clipboard, only when the account has a handle |

Drawn as states, because the service has nothing behind them:

| row | why |
| --- | --- |
| call and video shortcuts (P3) | the calls tab already says the service carries no calls (`CallsViewModel`) |
| media, links and documents (P4) | no shared-media list endpoint |
| starred messages (P4) | `PUT /messages/{id}/star` exists, but no endpoint lists what is starred |
| temporary messages (P5) | the disappearing timer is a group setting; there is no per-chat one |
| the phone number (P2) | no endpoint returns a phone number (`API_SPECIFICATION.md`), so the line shows the handle, then says there is no number |

## New contact — what it draws, and why Save never lights up

N1 draws Save disabled until the form is usable; in this build it is never usable, because the
service has no contact book, no phone-number sharing and no endpoint that adds a person by number
(`API_SPECIFICATION.md`: "No phone-number sharing, no contact-book upload, no location on the
server"). The screen draws the reference's own empty state — the blank form and a disabled Save —
and says why in place, with the route that does work: the friends screen, which adds a person by
username or friend code.

The country picker (no country list in this build) and the QR row (no scanner route yet) are drawn
as states for the same reason.

## Wiring (not done here — these files are outside this package)

`Routes.kt`:

```kotlin
const val ContactInfoPattern = "chats/{conversationId}/info"
const val NewContact = "contacts/new"

fun contactInfo(conversationId: String): String = "chats/$conversationId/info"
```

`RamadanPlusApp.kt`, beside the existing chat routes:

```kotlin
composable(
    route = Routes.ContactInfoPattern,
    arguments = listOf(navArgument(Routes.Args.ConversationId) { type = NavType.StringType }),
) { entry ->
    ContactInfoScreen(
        conversationId = entry.arguments?.getString(Routes.Args.ConversationId).orEmpty(),
        onBack = { navController.popBackStack() },
        onOpenChat = { id -> navController.navigate(Routes.chatThread(id)) { launchSingleTop = true } },
    )
}

composable(Routes.NewContact) {
    NewContactScreen(
        onClose = { navController.popBackStack() },
        onOpenFriends = { navController.navigate(Routes.Friends) { launchSingleTop = true } },
    )
}
```

And an entry point from the thread header: `ChatThreadScreen` takes a new defaulted callback
`onOpenContactInfo: () -> Unit = {}` (the contract's signature is
`ChatThreadScreen(conversationId: String)`, so the parameter must be optional) and the shell passes
`{ navController.navigate(Routes.contactInfo(conversationId)) }`.

## Tests

There are no unit tests in this package because `app/src/test` is outside it. The pure parts are
written to be testable as they stand: `ContactsFormat.normalizePhone`, `ContactsFormat.numberLine`,
`ContactsCopy.notice`, and `AttachmentCell.available`.
