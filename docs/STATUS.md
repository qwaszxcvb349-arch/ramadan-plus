
## 2026-12-10 18:40 EET
- Mushaf page body now cut to a whole number of 48sp lines (no half-line at the bottom). Awaiting CI picture.
- OPEN, not closed: playback paused itself at ~4 s in run 48589069722 (commit 9fe58b1), did not reproduce in 48591622295. pause() logs its caller stack and the bar logs every play/pause tap; keep both permanently. Read logcat for "pause called from here" if it recurs.
- Next: printed-mushaf layout behind the same page view (needs Quran Foundation app credentials).
- 18:55: the 4 s pause REPRODUCED in run 48594842299 (78f0b99): log shows a real pointer click on the bar play/pause (status=Playing pos=3411) 4 s after start, then pause(). So something delivered a second click. Not yet known whether harness or app. 78f0b99 test now logs its own click so the order is visible.
- 18:58 likely cause of the 4 s pause: test isolation. Playback is a process singleton; the previous test's ayah was already playing when this test clicked play/pause once, which paused it. No "tapped status=Idle" line precedes the start in the log. Fix is in the harness (@Before stops playback). Stays OPEN until a run with the TEST click logs confirms; app code unchanged.
- 20:25 printed 15-line page renderer pushed (PrintedPage parser + PrintedPageStore week cache + PrintedPageBody) behind MushafPageScreen; fallback Tanzil view. Awaiting CI picture of page 3. KFGQPC font licence still unread, no font bundled.

## 2026-12-10 21:40 EET
- KFGQPC Uthmanic Hafs font bundled unmodified at core/quran/src/main/assets/fonts/UthmanicHafs1Ver18.ttf, with UthmanicHafs-LICENSE.txt beside it and a font line in About. Licence read from the font's own name table (IDs 0 and 13): free to use, copy and distribute; not to be sold or modified. The "reproduced" wording is read as not covering unmodified redistribution in a free app; that judgment is the owner's call and is recorded in docs/DECISIONS.md.
- Word tap on the printed page: tapping a word plays its ayah. Proven on a real page in run 48628040007 (log shows 2:12 starting after the tap).
- Ayah-end medallions drew a double circle because U+06DD was added in front of the digits; f503998 uses the word text as is. Not yet photographed.
- The yellow band had white seams between words because each word and each gap carried its own background box; 52b08aa gives a run of the recited ayah one background behind the whole run. Not yet photographed.
- All three modes are built: the chooser, reading with the khatma flow and the page view reachable from inside the app, audio-only with the foreground service, media session, sleep timer and shuffle, and kids mode (below).

## 2026-12-11 00:05 EET
- Kids mode built: the teaching recitation (Husary Muallim) is preselected, the reciter picker shows
  the current choice at the top, a surah opens its written page with the recitation on, and the page
  carries a repeat counter (1 to 5) and a repeat-after-me control. Repeat after me holds quiet for as
  long as the ayah took (capped at 8 s) and then plays the same ayah again, so a child can say it
  back. Leaving the mode turns the gap off, so it cannot leak into the other modes.
- The picker's top row is the reciter already chosen; without it, entering a mode meant scrolling a
  44-row list to confirm a selection that was already made.
- Not yet proven by a run: the kids page picture and the repeat-after-me log line.

## 2026-12-11 00:20 EET
- Prayer times screen in the worship tab: today's six times (five prayers plus sunrise) for a chosen
  city, the next prayer counting down, and the adhan switch. Calculated on the device with the
  Egyptian General Authority angles, so it works with no network. The city is a fixed list of 16
  Egyptian cities, coordinates taken from the Wikipedia summary endpoint, and the screen says the
  times are for the chosen city rather than the phone's location.
- Adhan engine: one exact AlarmManager alarm for the next prayer, chained from the receiver, rebuilt
  on boot and on every app start, with an inexact fallback that the log and the screen both admit to.
- The adhan has no voice. The notification is high importance with the phone's own sound, and the
  screen says in Arabic that an adhan recording is not bundled because it needs a licence. Any
  recording added later needs its licence checked first, the way the font was.
- Tests: AdhanPlannerTest (JVM, which prayer rings next, sunrise never rings, rolls to tomorrow after
  Isha), PrayerTimesTest and AdhanNotificationTest (device; the second sets a real alarm a few
  seconds out and asserts the notification actually appears).
- Not yet proven by a run: the prayer screen pictures and the alarm-fired notification.

## 2026-12-11 00:00 EET, the night's batch
- Prayer times: levels of detail added by stream/prayer-ui - Hijri date from a pinned Umm al-Qura
  table (1430-1470 AH, every day tested), per-prayer iqama offsets, and a city taken from the
  phone's coarse position when the permission is granted, with a line saying whether the city came
  from the position or from the person's own pick. The city catalogue is now 27 governorate capitals.
- Fixed on the way in: tomorrow's times were reached by adding 24 hours, which is wrong on Egypt's
  two daylight-saving days. Now Calendar.add(DAY_OF_MONTH, 1).
- Adhan: a choice per prayer (ring / silent notification / off), one master switch, sunrise never
  rings, and the engine honours the choice - the scheduler filters the next alarm, the receiver skips
  a prayer switched off, the notifier has a silent channel. No adhan recording is bundled, under any
  licence; the notification uses the phone's own alarm sound and the screen says so.
- Points: levels now follow the server's threshold table [0,100,300,600,1000,...], not a 500-point
  step. At 400 points the app said level 1 where the server says 3; at 1000 it said 3 against 5.
- Backend client: the client layer behind eight interfaces, with the wire format corrected against
  the live service (token refresh answers {tokens:{...}}, /me uses fajr_days and bookmarks, /points
  has no streak_days, friends carry friends_since and omit is_friend, and more). No screen uses it
  yet.
- RULE for whoever builds session startup: anonymous sign-in is not idempotent per device. The same
  device_id called twice creates a second account, so the app must never call anonymous on launch
  when it already holds a session, or the person loses their account.
- Test fix: the worship tab's root tag is screen_prayer_times now, and NavigationShellTest follows it.

## 2026-12-11 00:30 EET, the merges and the home screen
- stream/design, stream/home and stream/worship-loop are merged into main's local line, in that
  order, and the home screen now reads real stores instead of four interfaces with three nulls:
  the next prayer (same city resolution and same sunrise rule as the adhan alarm), the khatma from
  the reading store, and the points and the day's deed from the worship loop's own controller.
- The worship loop was written before the level threshold table landed and threaded a levelStep
  through its controller and screen state. Both are gone; the level comes from the engine, and the
  deeds screen and the home card say "أعلى مستوى" at the top of the table instead of promising a
  next level that does not exist. Two worship tests asserted the old 500-point step's answer and
  now assert the table's (750 points -> level 4, a 200-point khatma -> level 2).
- The challenges tab opens the deeds screen, so its root tag is screen_deeds and the navigation
  test follows it. That is a tag rename, which the build job cannot see: it is the reason the
  device dispatch on the branch exists before main moves.
- The shell screen has no callers left and is deleted. A tab with nothing real behind it is not
  drawn.
- Device evidence for this batch comes from a workflow_dispatch on device/prepush-home-deeds, not
  from a push to main, because the device job only runs on main or on dispatch.

## 2026-12-11 00:30 EET, which clock the prayer times are printed on (RULE)
The screen showed Cairo's Fajr as ٠٣:٠٨ when Cairo's own clock says ٠٥:٠٨. Nothing was
miscalculated. The CI emulator runs on UTC (the runner is UTC and the emulator inherits it), and the
app prints the correct instants on the device's clock.

The rule, written here so it does not get decided twice:

  The app computes absolute instants for the chosen city's coordinates. Every screen prints those
  instants on the device's own clock, the same clock as the countdown and the status bar beside
  them. No line is ever printed on one clock while another line is printed on a different one. When
  the device's zone is not the city's zone, the prayer screen says so in one line under the city
  name instead of leaving a two-hour gap to be discovered.

Why this way round: a person reads "الفجر ٠٥:٠٨" and compares it with their own watch. The instants
are the same either way; the only question is which clock prints them, and the clock beside the
number has to be the one the person is holding. A traveller whose phone is on another zone sees the
same instants on their own clock, which is correct, and now with the notice that says why the
numbers differ from a Cairo timetable.

Held by PrayerClockTest: one instant, two zones, clock strings differing by exactly the offset; no
notice on a Cairo device; a notice naming both offsets on a UTC device.

The Maghrib row is not a bug either. It reads ١٤:٥٥ with an iqama of ١٥:٠٠, which is the +5 minutes
the settings show. In this font ٥ (five) is a hollow circle and ٠ (zero) is a dot, so at the row's
size ٥٥ reads as ٠٠ to anyone looking quickly. Both readings were checked at 6x before this was
written. Legibility of the digit pair was a design question, not an arithmetic one. It is settled without
touching the font and without leaving the Arabic-Indic figures: the clock string is now set larger
than the text around it, in the same font and the same figures, and at row size ٥ and ٠ are
clearly different glyphs. The proof is a capture at real size and one at font scale 1.3 on a 360dp
screen with a long city name.

The CI emulator is now pinned to Africa/Cairo for the whole run, and evidence-timezone.txt records
what the device's zone and clock were before and after.

The run also takes one fixed-clock capture. Every other picture is taken after Isha, when the home
card correctly reads that the day's prayers are over and the prayer screen has nothing left to
count down to; that is true at one in the morning and it is not the state a person sees at
breakfast. So the run moves the device clock to 09:00 Africa/Cairo on its own date, relaunches the
app, and photographs the home card and the prayer screen. Those files are named `fixed-clock-` and
evidence-fixed-clock.txt records the clock before and after and says plainly whether the setting
took, so a fixed capture cannot be read as a live one.

The status bar needed its own fix. Setting `persist.sys.timezone` makes the app print Cairo's hours,
because the app is started after it, but SystemUI was started before it and keeps the zone it booted
with, so it went on drawing a UTC clock. Every picture until now carried a status bar two hours
behind the screen beside it, which is exactly the confusion the 24-hour clock was meant to end. The
run now tells the alarm service the zone and restarts SystemUI before anything is captured.

## 2026-12-11 10:24 EET - integration, guest account, and the pictures run
- Integration is green on branch `nav/screens` (not main): groups, chat, gifts and the friends revision applied with `git am` on `fc2da1b`, then routes, the four account-tab rows, `chats/with/{userId}`, and the contract amended (sections 2, 3 and 5). `:app` unit tests 403, 0 failures, 0 errors, read from the result XMLs.
- main is `fc2da1b`, fast-forwarded and verified against origin after the gold change; the before-and-after picture is `/downloads/gold-before-after.png` (GoldDeep 2.95:1 -> GoldInk 4.95:1).
- Guest account (`data/guest/GuestAccount.kt`): one `POST /auth/anonymous` per install, ever. The flag is written with `commit()` before the call; three states (never, attempting, created); only "never" calls the endpoint; a created account with no tokens is reported as lost, never silently recreated; the explicit button is the only path that calls again. Fired from `MainActivity.onCreate` on the lifecycle scope, never gating the UI. Seven tests in `GuestAccountTest`.
- Assistant text: `tidyNestedQuotes` draws a quotation inside a quotation with inner marks and changes nothing else; the answer is otherwise displayed exactly as received. Fixture is the live `/v1/references/search` row h:65479 (صحيح البخاري 627, HadeethEnc). Five tests in `AssistantQuoteTest`.
- Device run 48740184603 FAILED one instrumented test: `AboutScreensTest.everyAboutPageOpensFromTheAccountTabAndReturns`, "screen_terms never appeared", because the account tab was not scrollable once the guest card and four rows were on it. No screenshots were taken (the script refuses to photograph a broken build). Fixed in 5078c66: the tab scrolls, the test scrolls to the row, and `tap_text_scrolled` in `scripts/emulator-checks.sh` scrolls the capture until its control is on screen. Re-dispatched as run 48744129534.
- OPEN: the adhan sound pipeline does not exist yet. `AdhanChoice.RING` posts the notification with the phone's own alarm sound and none of the three chosen recordings is in the APK, so the "add your own adhan" feature and the three bundled adhans are one piece of work: one picker over bundled recordings plus the person's own file, feeding the notification and the in-app player.

## 2026-12-11 14:30 EET - rewards: the server owns points, badges, certificates, titles and frames
- Phase 9 row 9.2 is closed. The app had points and a level from its own ledger and one Fajr badge
  on the deeds screen; certificates, titles and frames did not exist anywhere. They now exist on the
  server and in the app, and the app draws them and decides nothing.
- Server (`ramadan-plus-backend`, `dev/points`): `GET /me/rewards` answers the points summary, the
  badge, title and frame catalogues with `earned_at` (null = not earned), the certificates and the
  chosen title and frame; `PUT /me/rewards` records a choice and answers 403 for one that was not
  earned. Titles and frames are seeded catalogues with a `rule_kind`/`rule_value` like badges, so a
  new title is a row and not an app release. Certificates issue once per account per type
  (khatma, fajr 30, ramadan complete) with a serial the server derives; the unique index on
  `(user_id, type, serial)` is what makes a second issue impossible. `tests/rewards.test.ts`, 6
  tests against the real service; whole backend suite 121 passed.
- App: `data/model/Rewards.kt`, three calls added to `PointsApi` (`rewards`, `selectTitle`,
  `selectFrame`) and to the in-memory backend, and `ui/rewards/` with the hub plus badges,
  certificates, titles, frames and the points history, reached from the account tab row
  «المكافآت والنقاط». The rule sentence is written by the app from the server's rule; an unknown
  rule says «شرط غير معروف» instead of guessing. A failed call draws the failure and no numbers,
  because a stale balance shown as current is the one lie this screen must not tell.
- Tests: 26 new JVM tests - `RewardsControllerTest` (10), `RewardsFormatTest` (9), and
  `RewardsHttpTest` (7) over `LocalApiServer`, which is a real socket, so the paths, the bodies and
  the JSON reading are exercised for real. `:app:testDebugUnitTest` 494 passed, 0 failed.
- Not proven: no device run and no screenshot. The sandbox has no emulator, so the six new screens
  are compiled and unit-tested and have not been looked at. That needs the emulator CI run.
- Still the deeds stream's call: the challenges tab (`ui/deeds`) still shows the device ledger's
  points, not the server's. `PointsApi.rewards()` and `report()` are the calls to use; the row
  belongs to that stream's files, so it was not touched here.
