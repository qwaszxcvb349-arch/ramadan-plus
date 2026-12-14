# ARCHITECTURE

How the code is put together today. This describes `main`.

## Modules

| Module | Purpose |
|---|---|
| `:core:model` | `TopDestination` and `AppInfo`, shared by everything |
| `:core:design` | Theme: navy and gold for light and dark, Arabic type scale, player bar, ornaments |
| `:core:prayer` | Offline prayer time calculation, calculation conventions |
| `:core:quran` | Quran text, the 604-page division, juz' starts, the printed-page parser |
| `:core:points` | Points table, levels, Fajr badges, the Ramadan deed plan |
| `:core:recitation` | Reciter catalogue, audio and timing sources |
| `:app` | Activity, navigation, screens, data layer, adhan engine, playback |

The four `core` logic modules have no Android dependency, so they are tested on the JVM without an emulator.

## Rules the code follows

1. **RTL once.** `LocalLayoutDirection` is provided as `Rtl` at the activity, so no screen re-implements direction handling.
2. **Routes in one place.** `ui/nav/Routes.kt` holds every route. A screen asks for a route by name and never writes a route string itself. Ids in routes are server ids, never a display name or a phone number.
3. **One way to reach the server.** `ui/nav/AppDeps.kt` is the only place the backend host is written down, and the only place a session is built. Screens call `AppDeps.data(context)` and use one of the eight interfaces on it. There is one `RamadanPlusData` per process, so a sign-out is one sign-out.
4. **No fake data in a screen.** A screen that needs the server and has none says so. It does not show invented numbers.
5. **Server-owned numbers.** Points, levels and membership counts are written by the backend, never by the app. The local points engine exists to show an immediate number, and its level thresholds are the table the backend publishes.
6. **Pure logic stays pure.** Prayer calculation, points rules and Quran pagination are plain Kotlin with tests, not Android classes.

## Data layer

`data/RamadanPlusData.kt` holds eight interfaces: `AccountsApi`, `DevicesApi`, `FriendsApi`, `GroupsApi`, `ChatApi`, `GiftsApi`, `PointsApi`, `AssistantApi`.

Two implementations of each:

- `data/http/` builds the real requests against the documented contract. The wire format is covered by `LiveContractShapesTest`, which is written against bodies captured from the deployed service.
- `data/fake/` runs the same contract in memory for tests and previews, including the error cases.

`data/net/` holds the transport (`HttpURLConnection`), the token store on `SharedPreferences`, and the config that holds the base URL. A call is never attempted without a configured host; it fails as `not_configured` rather than pretending.

Times stay ISO-8601 UTC strings exactly as the server sends them, so ordering is the server's clock and never a device clock converted into a local number.

## Prayer times and the adhan

`core/prayer` computes the six times for a date and a position with the Egyptian General Authority angles, checked against published civil times for Cairo, Alexandria and Makkah.

`prayer/` in `:app` schedules the adhan: `AdhanPlanner` decides which prayer rings next, `AdhanScheduler` sets one exact alarm for it, `AdhanReceiver` fires and chains the next one, and `PrayerBootReceiver` rebuilds the chain after a reboot or an app update. `AdhanNotifier` posts a high-importance notification and honours a per-prayer choice of ring, silent notification or off. If the system refuses exact alarms, the scheduler falls back to an inexact one and the screen says so.

## Quran and playback

The text is bundled in `core/quran` assets and read offline. `MushafPages` holds the 604-page Madani division and `JuzStarts` the 30 juz'. `PrintedPageParser` and `PrintedPageStore` turn the page text into the printed 15-line layout, cached per week, with the plain Tanzil text as the fallback when a page is not available.

`playback/QuranPlayback.kt` owns one media player for the whole process. It is created once and outlives any screen, because a player built inside composition can be rebuilt on recomposition and end up with two players preparing the same ayah. The UI only reads its `StateFlow`. `QuranPlaybackService` is the foreground service that keeps audio alive with the screen off and carries the media session.

## Screens

One package per area under `ui/`, one composable per destination, and a `ViewModel` where a screen has state to hold (`Home`, `Quran`, `Deeds`, `Assistant`). State is hoisted: the screen reads state and sends events, it does not own the data.

## Tests

391 JVM unit tests and 17 instrumented Compose tests on `main`. The instrumented tests drive the real activity on an emulator, click the tabs, and assert what a person would see. `ci.yml` builds the APK, runs the unit tests in every module, then boots an emulator for the instrumented pass and uploads the screenshots.

## Launcher icon

Adaptive icon (`mipmap-anydpi-v26/ic_launcher.xml`) with a navy background `#0B1526` and a gold crescent-and-star foreground, generated for every density and checked in the built APK with `aapt2 dump badging`.
