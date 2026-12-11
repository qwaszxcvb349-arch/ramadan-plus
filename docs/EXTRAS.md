# Phase 13 extras (extras-a stream)

Six of the twelve missing Phase 13 items, closed in `app/src/main/java/com/ramadanplus/ui/extras/`.
Every row below is the prompt's own item; the checklist row number is the one in
`docs/PROMPT_CHECKLIST.md`.

| Row | Item | Where | Test |
|---|---|---|---|
| 13.1 | إذاعة القرآن | `extras/radio/` | `QuranRadioStationsTest` (7) |
| 13.2 | ملاحظات قرآنية شخصية | `extras/notes/` | `QuranNotesTest` (11) |
| 13.3 | منظم رمضان | `extras/organiser/` | `RamadanOrganiserTest` (11) |
| 13.4 | مفاجأة اليوم | `extras/surprise/` | `DailySurpriseTest` (11) |
| 13.5 | حالات الأصدقاء | `extras/status/` | `FriendStatusTest` (6) |
| 13.10 | البحث الصوتي | `extras/voice/` | `VoiceSearchLogicTest` (10) |

56 tests in the six classes. They run on the JVM against the app's own shipped data - the Tanzil
text, the surah index, the radio catalogue - not against fixtures.

## What each one does, and where its content comes from

**إذاعة القرآن** - eleven live recitation stations, played by `RadioPlayback` (one `MediaPlayer`
for the process, like the recitation player) and kept alive by `RadioPlaybackService`, a foreground
service with a stop action in the notification. The catalogue is bundled, not fetched, and every
address was checked on 2026-12-11 (`200`, `content-type: audio/mpeg`, https). Source: mp3quran.net's
radio directory, credited on the screen.

Left out on purpose: إذاعة القرآن الكريم من القاهرة and the Saudi live station. Both answer https
and then redirect to an `http://` edge, which an app targeting 35 refuses to load - shipped, they
would be two dead buttons. They come back when one serves https end to end, or when the app carries
a network security config that names them.

**ملاحظات قرآنية شخصية** - a note on any ayah, stored on the device with the reference only. The
verse under each note is read from the bundled mushaf at draw time, so a note can never carry a
second, drifting copy of Tanzil's text. Add, edit and delete, all local, no account.

**منظم رمضان** - seven acts for the day as a checklist, a streak of finished days, and the two
times the app can actually know: السحور (Fajr minus 30 minutes) and الإفطار (Maghrib), from the same
`PrayerDay.scheduleFor` the prayer screen and the adhan alarm use. Nothing claims a reward and
nothing is awarded.

**مفاجأة اليوم** - one ayah a day, drawn by the calendar day so it cannot be rerolled by
recomposing or rotating. The list holds references only; the words come from the bundled text, and
`DailySurpriseTest` proves every reference exists there and that 30 consecutive days all differ.

**حالات الأصدقاء** - the status is the profile's own `bio` line (`PATCH /me`), and friends' lines
are read from `GET /friends`. That is deliberate: the backend has one free-text line per person and
no status endpoint, so a separate store would have produced a status only its author could see. The
screen says this in Arabic on the screen itself. Presets plus a free line, clearable, capped at 60
characters.

**البحث الصوتي** - the phone's own recogniser through `RecognizerIntent` (no key, no paid service,
nothing recorded by this app), then `VoiceSearchLogic`: it strips diacritics and letter variants,
reads «سورة البقرة آية ٢٥٥» as a verse reference, and otherwise searches the mushaf. A typed field
sits beside the microphone for a phone with no recogniser, and a missing recogniser is said in
Arabic rather than failing silently.

## Registration (the only change outside this stream's files)

`docs/NAVIGATION_CONTRACT.md` gives `RamadanPlusApp.kt`, `Screens.kt` and `ui/nav/Routes.kt` to the
build stream, so this stream did not edit them. Two lines are needed:

```kotlin
// inside the NavHost in RamadanPlusApp.kt
extrasGraph(onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } })
```

and one entry point that navigates to `ExtrasRoutes.Hub`: an account-tab row reading «المزيد». The
build stream chose the account tab for that row, so the home screen is not touched. Until the two
lines land the six screens exist and are not reachable, which `NAVIGATION_CONTRACT.md` §7 calls
expected rather than a bug.

`AndroidManifest.xml` was edited (two additive blocks, no existing line touched): the radio service,
and a `<queries>` entry for `android.speech.action.RECOGNIZE_SPEECH` without which the microphone
finds no recogniser on Android 11+.

## What is not proven

- **No Android build, no emulator in this sandbox.** The 56 JVM tests were run here (JDK 11,
  `kotlinc 2.0.21`, JUnit 4.13.2) and passed. Nothing that needs Compose, `MediaPlayer` or a
  recogniser has been run at all: the six screens, the radio playback and the voice intent are
  **uncompiled**. CI is their first real build.
- **No audio was heard.** The stream addresses answer `200 audio/mpeg` from this sandbox, but
  whether a station plays on the phone is unproven until it is heard.
- **`PATCH /me` with an empty `bio`** is assumed to clear the line. If the service refuses an empty
  string, "مسح الحالة" shows the server's error instead of clearing; that needs one call against the
  deployed service to settle.

## Settled, so nobody asks again

- **The hub row goes on the account tab, reading «المزيد».** The build stream decided it; it is a
  menu row, not a question for the owner.
- **No network security config, and the Cairo and Saudi stations stay out.** Loosening the app's
  cleartext policy to gain two buttons is a worse trade than shipping eleven stations that work.
  Revisit only if one of those two stations starts serving https end to end.
- **Clearing a status sends `PATCH /me` with an empty `bio`.** If the service refuses an empty
  string the screen shows the server's error; there is deliberately no fallback that pretends the
  status was cleared.
- **Row 4.6 (الملاحظات القرآنية) is implemented by `extras/notes/` and row 10.4 (حالات الأصدقاء
  الاختيارية) by `extras/status/`.** The Quran and friends streams were told to stand down on both,
  so neither should grow a second version.
