# PROJECT_ARCHITECTURE

Named per checklist row 1.1. This file describes what the code does today, read from the code at
`76491dd`; where an older planning text says something different, this file is what the repository
does. Row 1.1 stays 🟡 until someone checks this file against the tree again after the next big
change.

## Modules

From `settings.gradle.kts`, seven modules, all of them real:

| Module | What is in it | State |
| --- | --- | --- |
| `:app` | The activity, the navigation shell, every screen, the data layer, the instrumented tests | exists, the bulk of the code |
| `:core:model` | Pure Kotlin models shared by everything (`TopDestination`, `AppInfo`) | exists |
| `:core:design` | Theme, palette, type scale, spacing, ornaments, cards | exists |
| `:core:quran` | Text, page layout, ayah navigation, sync merge rules | exists |
| `:core:points` | The points engine and the deed/fajr rules | exists |
| `:core:prayer` | Prayer time calculation and settings | exists |
| `:core:recitation` | Reciter catalogue and playback rules | exists |

There is no `:feature:*` module and no `:core:data` or `:core:network` module. Screens live in
`:app` under `com.ramadanplus.ui.*`, and the data layer lives in `:app` under
`com.ramadanplus.data.*`. That is a deliberate size decision, not an unfinished plan: splitting it
now would move files without changing behaviour, and the CI budget is better spent on device runs.

## The data layer

`com.ramadanplus.data` is one layer with clear seams:

| Package | What it holds |
| --- | --- |
| `api` | 12 interfaces, one per area: accounts, assistant, chat, devices, friends, gifts, groups, media, points, quran, statuses, sync |
| `http` | The HTTP implementation of each interface, plus `PathIds` |
| `net` | `ApiClient`, `RawHttp`, `HttpTransport`, `BackendConfig`, `WebSocket`, `PrefsTokenStore`, `ServerMessages` |
| `sync` | `SyncCoordinator` and the connectivity observer behind "catch up when the network returns" |
| `media` | Quota and type rules for pictures |
| `chat` | Chat events and the realtime plumbing |
| `fake` | In-memory implementations used by tests and previews |
| `model`, `json` | Wire models and parsing |

The backend host is configuration (`BackendConfig`), never a literal. While it is null every call
fails with `DataError.NotConfigured` instead of inventing an answer.

## Navigation

Five bottom destinations, from `TopDestination`: الرئيسية، القرآن، العبادات، التحديات، حسابي. The
assistant is a floating button, not a sixth tab. Every destination and every pushed screen has its
own composable and its own route in `ui/nav`, so a screen can be replaced without touching the
shell.

## Rules the code follows

1. **RTL once.** `MainActivity` provides `LocalLayoutDirection = Rtl` around the whole app, so no
   screen re-implements direction handling. The two places that force a direction on purpose are the
   printed Quran page (Rtl) and the playback bar (Ltr, because a progress bar reads left to right).
2. **One composable per destination**, and a screen that is not built says so rather than drawing a
   blank panel.
3. **No invented data.** A screen that shows a server number shows the server's number or says the
   call failed. `data/fake` exists for tests and previews only and is never wired into a release
   path.
4. **Server-owned numbers.** The client reports events (`POST /points` with a kind and a source id)
   and reads totals (`GET /points`, `GET /me/rewards`). There is no request that sends a balance.
5. **Arabic errors.** A failure carries a sentence a person can act on, not a stack trace; the
   server's own Arabic sentence is used when it sends one.

## Build and proof

Two CI jobs, and the names say which side a result came from:

- `build + unit tests [no device]` compiles the app and the instrumented sources and runs the unit
  suite: 965 tests, 0 failed on the last green run.
- `emulator + instrumented tests [device queue: serialised, one emulator]` runs the 29 instrumented
  tests on an emulator and then photographs the screens. One emulator, so the job takes a repo-wide
  lock and waits rather than running beside another branch's device job. It refuses to take
  screenshots when a test fails: a frame from a broken build is not evidence.

A green build job proves the code compiles and the unit tests pass. It proves nothing about a
device. Only the device job does, and the preview APK is published from a green device run.

## Known gaps

- No `:feature:*` split, as above.
- No AAB. Row 19.3 is 🟡 for that reason.
- Performance on a real phone has not been measured (row 19.5): every number so far comes from the
  emulator.
- The two-account scenario (two people adding each other and talking) has not been run end to end
  against the live server (row 19.7).
