# EXTRAS_B wiring - the six Phase 13 extras in `ui/extrasb/`

Everything in this area lives in `app/src/main/java/com/ramadanplus/ui/extrasb/` and its tests in
`app/src/test/java/com/ramadanplus/ui/extrasb/`. No shell file was edited except
`app/src/main/AndroidManifest.xml`, which gained two receivers and one permission (see below).

Two things have to be added by the build stream at merge time. Both are small, and without them
five of the six screens exist but are not reachable.

## 1. The extra calls, on the app's own ApiClient

`ui/extrasb/ExtrasBApi.kt` declares the three calls the eight existing interfaces do not carry, and
`HttpExtrasBApi` implements them over the one `ApiClient` the app already builds. It must be handed
that same client: a second `ApiClient` would hold its own refresh lock, and two racing refreshes
revoke the whole device session.

In `data/RamadanPlusData.kt`, inside `http(...)`, after `val client = ApiClient(...)`:

```kotlin
// The Phase 13 extras' three calls, on the same client as everything else.
com.ramadanplus.ui.extrasb.ExtrasBDeps.install(
    com.ramadanplus.ui.extrasb.HttpExtrasBApi(client),
)
```

Until that line runs, `ExtrasBDeps.api()` answers `not_configured` for every call and the screens
say so in Arabic. There is no stand-in that pretends to send a card.

## 2. The routes

`ui/nav/Routes.kt`:

```kotlin
// Phase 13 extras (extras B).
const val GreetingCards = "extras/cards"
const val FamilyHub = "extras/family"
const val Wird = "extras/wird"
const val VoiceAssistant = "extras/voice"
```

`ui/RamadanPlusApp.kt`, inside the `NavHost`:

```kotlin
composable(Routes.GreetingCards) {
    com.ramadanplus.ui.extrasb.GreetingCardsScreen(onBack = { navController.popBackStack() })
}
composable(Routes.FamilyHub) {
    com.ramadanplus.ui.extrasb.FamilyHubScreen(onBack = { navController.popBackStack() })
}
composable(Routes.Wird) {
    com.ramadanplus.ui.extrasb.WirdScreen(onBack = { navController.popBackStack() })
}
composable(Routes.VoiceAssistant) {
    com.ramadanplus.ui.extrasb.VoiceAssistantScreen(onBack = { navController.popBackStack() })
}
```

And four rows in the account tab (`ui/Screens.kt`, next to الهدايا) that navigate to those routes.
Every screen takes an optional `onBack`, so the shell decides whether the back control is drawn.

## 3. The manifest

Already in the branch:

- `android.permission.RECORD_AUDIO` - the voice assistant's microphone.
- `.ui.extrasb.WirdAlarmReceiver` and `.ui.extrasb.WirdBootReceiver` - the wird alarm, and its
  re-arming after a reboot.

## 4. What is not wired, and why

- **The `card` message bubble.** A greeting card is sent as a chat message of type `card`, which
  the server already accepts. `ui/chat/` draws `gift` specially and everything else as its body, so
  until the chat stream adds a `card` renderer the recipient sees the card's text, not a drawn
  card. The body is written to read correctly in a plain bubble.
- **Discovering a challenge.** The service can create a challenge and read one by id, but it has
  no "list this group's challenges". The app remembers the id of the challenge it created and can
  reopen it; another member learns the id from the group's notification. A list endpoint is the
  missing piece, and it is a backend change, not a client one.
- **The board's badges.** `GET /groups/:id/leaderboard` returns points only, so the shared board
  shows points and rank. Badge counts would be one `GET /users/{id}` per member.
