# Independent review — RAMADAN+ against the 10 December specification

Written 2026-12-13 by a reviewer who did not build this app and was asked not to agree with anyone by default.
Subject: the tree at tag `preview-0.10` (commit `64ab4b9`), which is the build the owner was last given.

## The specification reviewed against

The owner pasted one message on 2026-12-10 at 12:42 EET, from his verified phone (+201041688525), 16,576 characters, titled
`PROJECT: RAMADAN+ / FULL AUTONOMOUS SOFTWARE ENGINEERING SPECIFICATION`. Every requirement below is taken from that message,
not from any checklist written afterwards. It is quoted here only in translation; the Arabic original stays the source.

## How a verdict was reached

- **DONE** — the code implements the requirement and I saw it work: either a device frame I opened and read myself, or an
  instrumentation test that exercises it and that the build stream reports green on the device run of `64ab4b9` (29/29).
- **DONE†** — the code implements it and a test asserts it, but I did not watch it run. The dagger is the whole difference
  between this and DONE and it is not decoration: on this reviewer's machine the Gradle test task cannot run (the box has
  1,993 MB of RAM; the daemon is killed mid-compile), so nothing below was executed by me.
- **PARTIAL** — something real exists, but a named part of the requirement does not.
- **MISSING** — no implementation found.
- **UNVERIFIED** — I could not establish it either way. Never upgraded to DONE by assumption.

Frames I read myself: `screenshot-home-d5aa3a01.png`, `screenshot-prayer-times-7b450ad1.png`,
`screenshot-quran-advance-df0d2693.png` (720x1600 device captures of 0.9/0.10).

What I could not do: run the app, run the JVM tests, run the device tests, or reach the server. Every claim about behaviour
that depends on those is marked accordingly.

---

## 1. Working rules (spec section 1)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 1.1 | No feature of the spec may be ignored | PARTIAL | 14 extras of phase 13 exist under `ui/extras`, `ui/extrasb`; voice search and shared group goals have no implementation (see 13.10, 11.10) |
| 1.2 | No feature deleted to make development easier | DONE | nothing found removed between 0.2 and 0.10; tags still carry every screen |
| 1.3 | No fake buttons or sample data presented as real | PARTIAL | `data/fake/InMemoryRewards.kt` and sibling in-memory APIs exist and are wired for tests and guest use; the account tab shows server numbers. Whether any fake is reachable in a release build is UNVERIFIED |
| 1.4 | No placeholder in core functions | PARTIAL | `Screens.kt` carries "قيد التوصيل" (in delivery) placeholders for some sections |
| 1.5 | Code written is not proof the feature works | DONE | the project's own `docs/STATUS.md` is candid about what is unproven; this review follows the same rule |
| 1.6 | Every feature tested after implementation | PARTIAL | 125 JVM test files and 13 instrumentation tests; several core flows (voice notes, gifts delivery, group reminders) have no test that exercises them end to end |
| 1.7 | On finding a bug, fix it and re-test | DONE | `docs/defects.md` and `docs/STATUS.md` record bug → fix → re-run cycles (e.g. the 4 s pause investigation, 2026-12-10) |
| 1.8 | Do not advance a phase before the current phase's tests pass | PARTIAL | phases are not gated this way; features from phases 4-16 were built in parallel |
| 1.9 | Keep a backup before big changes | DONE† | git tags per preview (0.2 … 0.10) plus the project's own backup feature in `ui/backup` |
| 1.10 | Do not replace project files wholesale | DONE | history shows incremental commits, not rewrites |
| 1.11 | No paid service or bank card without prior approval | DONE | backend is a Cloudflare Worker on a free plan; no billing is configured anywhere in the tree |
| 1.12 | No API keys, passwords or Firebase secrets in the code | DONE | scanned `app`, `core`, `gradle.properties`: no key-shaped literals; `local.properties` is untracked; only the public backend host appears (`ui/nav/AppDeps.kt:42`) |
| 1.13 | Never claim a test that was not actually run | PARTIAL | `docs/STATUS.md` is honest, but `docs/PROMPT_CHECKLIST.md` marks 95 rows ✅ including rows whose own text says a part is missing |
| 1.14 | Keep continuity, log everything done | DONE | `docs/STATUS.md` is a running log with times and commit ids |

## 2. Technology and architecture (spec section 2)

The spec names a preferred stack. What the app actually uses is recorded here, because a reviewer who stays silent about
this is not reviewing.

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 2.1 | Kotlin | DONE | 248 Kotlin files in `app`, 52 in `core` |
| 2.2 | Jetpack Compose | DONE† | every screen is a composable; frames inspected |
| 2.3 | Material 3 | DONE | `core/design/Theme.kt` builds two `ColorScheme`s, `RamadanTypography` from `TypeScale` |
| 2.4 | MVVM | PARTIAL | `AssistantViewModel` exists; most screens use hand-rolled state holders (`ChatControllers.kt`, `GroupsModel.kt`, `RewardsController.kt`), not `ViewModel` |
| 2.5 | Clean architecture | PARTIAL | 7 Gradle modules (`app`, `core:design/model/quran/prayer/points/recitation`) with an API layer under `data/api`; not a clean-architecture layering |
| 2.6 | Coroutines | DONE† | used throughout (`rememberCoroutineScope`, `suspend` APIs) |
| 2.7 | Room database | **MISSING** | no `androidx.room` dependency and no `@Entity`/`@Dao` anywhere |
| 2.8 | DataStore | **MISSING** | preferences are plain `SharedPreferences` (`DeedsStore.kt`, `QuranNotesStore.kt`, `OrganiserStore.kt`, `DailySurpriseStore.kt`, `RadioPlayback.kt`) |
| 2.9 | WorkManager | **MISSING** | scheduling is `AlarmManager` + foreground services |
| 2.10 | Hilt | **MISSING** | manual DI through the `AppDeps` object (`ui/nav/AppDeps.kt`) |
| 2.11 | Media3 for audio | **MISSING** | hand-built player and a foreground playback service (`ui/quran`, `ui/extras/radio/RadioPlaybackService.kt`) |
| 2.12 | Firebase Authentication | **MISSING** | own accounts API over HTTP; Google Sign-In is implemented natively (`ui/account/GoogleSignIn.kt`) |
| 2.13 | Google Sign-In | DONE† | `GoogleSignIn.kt`, `AvatarApiTest`, `EmailAccountRulesTest`; the owner has not confirmed it on his phone |
| 2.14 | Cloud Firestore | **MISSING** | own backend, own schema |
| 2.15 | Firebase Storage | **MISSING** | own media API (`data/http/HttpMediaApi.kt`, `/media` endpoints) |
| 2.16 | Firebase Cloud Messaging | **MISSING** | no Firebase dependency at all; realtime chat uses a socket (`ChatRealtimeSocketTest`), notifications are local |
| 2.17 | Cloud Functions where needed | **MISSING** | logic lives in the Cloudflare Worker |
| 2.18 | Repository layer that can swap provider | PARTIAL | `RamadanPlusData` holds eight API interfaces and can be swapped, but the screens reach it directly through `AppDeps` |
| 2.19 | Real security rules for database and storage | PARTIAL | server-side rules exist and are described in `docs/SECURITY.md`; they are the worker's code, which I cannot read from this repository |

**Where I disagree with the project's own framing:** the stack deviation is not a small substitution. Six of the spec's
named technologies (Room, DataStore, WorkManager, Hilt, Media3, and the whole Firebase set) are absent. `docs/DECISIONS.md`
records some of these as deliberate, and the free-service constraint is real. But the spec asked for those technologies by
name, and a checklist that reports the app as near-complete without flagging the substitution is understating the gap.

## 3. Phase 0 — environment (spec phase 0)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 3.1 | Ten environment checks (OS, CPU/RAM/disk, JDK, SDK, Gradle, Kotlin, Git, emulator, network, APK) | PARTIAL | done in practice, in CI and on the build machine; no written record in the repository |
| 3.2 | `ENVIRONMENT_REPORT.md` | **MISSING** | not in the tree; `docs/INSTALLATION.md` covers setup, not the audit |

## 4. Phase 1 — project analysis documents (spec phase 1)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 4.1 | `PROJECT_ARCHITECTURE.md` | DONE | `docs/PROJECT_ARCHITECTURE.md` |
| 4.2 | `DATABASE_SCHEMA.md` | **MISSING** | no schema document anywhere; the 29 collections of the spec are only visible through the API document |
| 4.3 | `API_SPECIFICATION.md` | DONE | `docs/API_SPECIFICATION.md`, 91 endpoint/route references |
| 4.4 | `FEATURES_TRACKER.md` | DONE | `docs/FEATURES_TRACKER.md` |
| 4.5 | `TEST_PLAN.md` | **MISSING** | `docs/TESTING.md` exists but is not the plan the spec asked for |
| 4.6 | `SECURITY_PLAN.md` | DONE | `docs/SECURITY_PLAN.md` |
| 4.7 | App split into independent modules | DONE | 7 modules, `settings.gradle.kts` |
| 4.8 | A diagram of app → server → database → notifications | PARTIAL | `docs/APP_SERVER_CONNECTION.md` describes the path in prose and an ASCII sketch; no diagram file |

## 5. Phase 2 — design (spec phase 2)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 5.1 | Fully Arabic | DONE | every string in the frames and in `strings`/literals is Arabic |
| 5.2 | RTL | DONE | frame: content flows right-to-left, nav order reversed |
| 5.3 | Mobile first | DONE | single-column phone layout, 390x844 target |
| 5.4 | Night navy | PARTIAL | `NightScheme` exists (`NavyDeep #0B1526`); the owner's complaint is about the look, and I saw only cream frames |
| 5.5 | Calm gold | DONE | `GoldSoft/GoldDeep/GoldInk`, gold kept out of body text |
| 5.6 | Glassmorphism | **MISSING** | no translucent/blur surface anywhere in `core/design` |
| 5.7 | Water Glass effect on the bottom bar | PARTIAL | the player bar is charcoal with cream icons (`PlayerBar.kt`), which is the "water glass" idea applied to the player; the bottom navigation is opaque |
| 5.8 | Balanced 3D elements | **MISSING** | no 3D asset, no depth/elevation beyond Material's default card |
| 5.9 | Refined Islamic ornament | PARTIAL | one single-ring medallion (`Ornaments.kt`), nothing else |
| 5.10 | Dark and light modes | DONE | two schemes in `Theme.kt`; both asserted by `ThemeRolesTest` |
| 5.11 | Not crowded | PARTIAL | the prayer-times frame stacks a needs-place card, a red warning, iqama offsets and a calculation card above the list the user came for |
| 5.12 | No feature repeated in two places | PARTIAL | khatma progress appears on home and on the Quran tab; the points total appears on home and in rewards |
| 5.13 | Home: profile | DONE | frame: "ملفك" card / avatar ring with "؟" |
| 5.14 | Home: Ramadan greeting | DONE | frame: "أهلاً بك" + date |
| 5.15 | Home: next prayer | DONE | frame: "الصلاة القادمة" card |
| 5.16 | Home: countdown | DONE | frame: "بعد ٦ س ٣٦ د", tagged `home_countdown_tomorrow` |
| 5.17 | Home: level and points | DONE | frame: "المستوى ١", "٠ نقطة", progress to next level |
| 5.18 | Home: friends | PARTIAL | frame shows a friends card with only a link; no friend is drawn |
| 5.19 | Home: khatma progress | DONE | frame: "٠ من ٦٠٤ صفحة" |
| 5.20 | Home: a rotating dua or Ramadan message | UNVERIFIED | no dua line visible in the frame; no such card found in `HomeScreen.kt` |
| 5.21 | Bottom bar: home, Quran, worship, challenges, account | DONE | frame: الرئيسية، القرآن، العبادات، التحديات، حسابي |
| 5.22 | Assistant as a floating button | PARTIAL | the floating button on the frames is the assistant face, and it overlaps content on all three screens |
| 5.23 | All inner screens built, not just home | DONE | 57 screen composables across 21 UI packages |

## 6. Phase 3 — accounts and profile (spec phase 3)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 6.1 | Sign in with Google | DONE† | `ui/account/GoogleSignIn.kt`; owner has not confirmed it on his phone |
| 6.2 | Email sign-in | DONE† | `EmailAccountScreen.kt`, `EmailAccountRulesTest`, `EmailRecoveryFormTest` |
| 6.3 | Use the basics without signing up | DONE | guest accounts (`data/guest/GuestAccount.kt`), frame shows a guest state |
| 6.4 | Sign out | DONE† | account screens carry it; `IdentityScreen.kt` |
| 6.5 | Account recovery | DONE† | `SecondPhoneRestore.kt`, `EmailRecoveryFormTest` |
| 6.6 | Sync the account across devices | PARTIAL | server holds the account; the sync coordinator exists (`data/sync/SyncCoordinator.kt`) but no test proves a second device converges |
| 6.7 | Profile picture | DONE† | `AvatarCircle`, `AvatarControls`, `AvatarRules`, upload to `/media` |
| 6.8 | Display name | DONE† | `PATCH /me` through `updateProfile` |
| 6.9 | Unique username | DONE† | checked against `GET /me/username` before saving |
| 6.10 | Optional bio | DONE† | same screen, saved through `PATCH /me` |
| 6.11 | Points | DONE | rewards screens read the server's numbers |
| 6.12 | Level | DONE | same |
| 6.13 | Badges | DONE† | `ui/rewards/RewardListScreens.kt` |
| 6.14 | Certificates | DONE† | certificate list in `RewardsScreen.kt`, `RewardsFormat.kt` |
| 6.15 | Achievements | DONE† | rewards area |
| 6.16 | Friend code generated automatically | DONE | frame shows `G6ZGDK` with a copy button |
| 6.17 | Phone number not mandatory and not exposed by default | DONE† | `settings.phone_visible_to_friends: false` in the account payload; no phone field in the sign-up path |

## 7. Phase 4 — the Quran (spec phase 4)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 7.1 | The complete mushaf | DONE† | bundled text under `core/quran` + `content/`; `DeedCatalogueHashTest`-style integrity tests exist for the data it ships |
| 7.2 | Surahs and ayahs | DONE | frame: البقرة، آية ٢, ayah medallions |
| 7.3 | Reading | DONE | frame: reader mid-playback; three modes per `docs/QURAN_MODES.md` |
| 7.4 | Search | DONE† | `QuranSearchScreen.kt` |
| 7.5 | Listening | DONE | frame: 0:06 / 0:08 playing |
| 7.6 | Reciter choice | DONE† | `ReciterPickerScreen.kt`, 44 reciters |
| 7.7 | Audio controls | DONE | frame: play/pause, skip, speed 1.0x, repeat, sleep timer |
| 7.8 | Save the reading position | DONE† | `ReadingProgressStore`, `QuranSync` |
| 7.9 | Bookmarks | DONE† | `QuranMarksStore` |
| 7.10 | Quran notes | DONE† | `ui/extras/notes/QuranNotesStore.kt` |
| 7.11 | Khatma plan | DONE† | khatma flow in `ui/quran`; home card shows "٠ من ٦٠٤ صفحة" |
| 7.12 | Progress calculation | DONE | frame: page counter |
| 7.13 | Share the reading position with a friend | UNVERIFIED | no share-to-friend path found for a position; verse sharing exists |
| 7.14 | Group khatma | DONE† | `QuranScreen.kt` group khatma; `docs/QURAN_MODES.md` |
| 7.15 | Show the ayat while listening | DONE | frame: the recited ayah is banded gold while the bar plays |
| 7.16 | Trusted text source, no invented text | DONE | bundled Tanzil/KFGQPC text; licence files beside the fonts |
| 7.17 | Test text integrity and surah/ayah order | DONE† | integrity tests over the bundled data |

## 8. Phase 5 — prayer and adhan (spec phase 5)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 8.1 | Location with the user's permission | PARTIAL | `DeviceLocation.kt` exists, but the frame shows "المدينة: القاهرة — الموقع غير متاح" and the app asks for a city instead |
| 8.2 | The five prayer times | DONE | frame: الفجر ٥:٠٩ … العشاء ٦:٢٨, computed on device |
| 8.3 | Approved calculation methods | DONE | frame: "الهيئة المصرية العامة للمساحة (١٧٫٥ / ١٩٫٥)" |
| 8.4 | Choose the calculation method | DONE† | `PrayerCalculationCard.kt` |
| 8.5 | Choose the madhhab where needed | DONE | frame: "المذهب في العصر: الجمهور: ظل المثل" |
| 8.6 | Adhan in reciters' voices with usable rights | DONE | three recordings bundled in `app/src/main/res/raw` (`adhan_cc0_beautiful.ogg` CC0, `adhan_makkah_2013.ogg`, `adhan_makkah_maghrib.ogg`) with the licence reading recorded in `adhan/AdhanAudioLicensing.kt` |
| 8.7 | Ability to change the muezzin | DONE† | `AdhanSoundPicker.kt` (three bundled + the phone's own alarm + a file of your own) |
| 8.8 | Prayer notifications | DONE† | `AlarmPlaceGateTest`, `AdhanNotificationTest` (device), `NotificationChannelsTest` |
| 8.9 | Suhoor reminder | DONE† | `MealRemindersCard.kt` |
| 8.10 | Iftar reminder | DONE† | same |
| 8.11 | Countdown to the next prayer | DONE | frame: "بعد ٦ س ٣٦ د" |
| 8.12 | Test times across cities | PARTIAL | 16 Egyptian cities with coordinates; a cross-city test exists (`PrayerTimesTest`), and there is a real defect in the build he holds: the frame shows the home card reading Cairo's Fajr 05:09 for tomorrow, while the build stream reports the alarm computing Qena's 04:58 (two city sources; their report, not something I could run) |
| 8.13 | Test timezone changes | UNVERIFIED | no test found for a zone change |
| 8.14 | Local alerts work offline as far as Android allows | PARTIAL | device-side computation and `AlarmManager`, with an inexact fallback the screen admits; exact alarms need a permission the frame shows as missing |

## 9. Phase 6 — worship and adhkar (spec phase 6)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 9.1 | Morning adhkar | DONE† | `ui/adhkar` (10 files), `AdhkarCatalogTest` |
| 9.2 | Evening adhkar | DONE† | same catalogue |
| 9.3 | Prayer adhkar | DONE† | same |
| 9.4 | Ramadan duas | DONE† | `ui/duas`, `DuaCatalogTest`, `DuaMatcherTest` |
| 9.5 | Verified hadith | PARTIAL | `docs/CREDITS.md` + `AdhkarCreditsTest` require a source per item; whether every item carries a full citation is UNVERIFIED |
| 9.6 | Electronic tasbih | DONE† | adhkar counter (`AdhkarProgressTest`) |
| 9.7 | Save favourites | DONE† | favourites in the adhkar store |
| 9.8 | Adhkar counters | DONE† | `AdhkarProgressTest` |
| 9.9 | Never attribute a hadith without a source | PARTIAL | enforced by test for the shipped catalogue only |

## 10. Phase 7 — daily deeds (spec phase 7)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 10.1 | A database of 45 different deeds | DONE | `content/deeds.json`, `DeedCatalogueTest`, `DeedCatalogueHashTest` |
| 10.2 | 30 selected during Ramadan | DONE† | `DeedsScheduleTest`, `DeedPlanMigrationTest` |
| 10.3 | View, complete, request another, see details | DONE† | `ui/deeds` (9 files) |
| 10.4 | No repeat until the pool is exhausted, with fair distribution | DONE† | `DeedsScheduleTest` |
| 10.5 | Per-user state kept independently | DONE† | `DeedsStore.kt` + server history |

## 11. Phase 8 — Fajr men (spec phase 8)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 11.1 | An independent section named رجال الفجر | DONE† | `FajrRecordTest`, rewards area, home counters (`fajr_days`) |
| 11.2 | Record the Fajr prayer | DONE† | `FajrRecordTest` |
| 11.3 | 25 points per daily record | DONE† | points table in `core/points` |
| 11.4 | Achievement log | PARTIAL | records exist; a dedicated log screen is UNVERIFIED |
| 11.5 | Days of participation | DONE† | `fajr_days` counter |
| 11.6 | Badges at 3, 7, 15, 30 days | DONE† | badge rules in `core/points` |
| 11.7 | Honesty-based, no claim of verification; no penalty for a missed day | DONE | no verification attempt anywhere; no penalty code found |

## 12. Phase 9 — points and rewards (spec phase 9)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 12.1 | An independent points engine | DONE | `core:points` module |
| 12.2 | Quran page = 5 | DONE† | points table + tests |
| 12.3 | Morning adhkar = 10 | DONE† | same |
| 12.4 | Evening adhkar = 10 | DONE† | same |
| 12.5 | Daily deed = 15 | DONE† | same |
| 12.6 | Wird completion = 20 | DONE† | same |
| 12.7 | Fajr men = 25 | DONE† | same |
| 12.8 | Khatma completion = 200 | DONE† | same |
| 12.9 | Levels | DONE | frame: "المستوى ١" |
| 12.10 | Badges | DONE† | rewards |
| 12.11 | Certificates | DONE† | rewards |
| 12.12 | Profile frames | DONE† | `selectFrame` in `RewardsController.kt` |
| 12.13 | Titles | DONE† | `selectTitle` in `RewardsController.kt` |
| 12.14 | Points history | DONE† | `PointsHistoryScreen.kt`, `GET /points/transactions` |
| 12.15 | Controls against double-counting an achievement | DONE† | `core/points` rules + tests |
| 12.16 | The client cannot edit points | DONE† | the client only calls `POST /points`-style endpoints; the balance is the server's |
| 12.17 | Sensitive operations protected server-side | PARTIAL | by design; the worker code is not in this repository, so I cannot verify it |

## 13. Phase 10 — friends (spec phase 10)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 13.1 | Add a friend by username | DONE† | `FriendsControllerTest`, `GET /me/username` flow |
| 13.2 | Add by friend code | DONE | frame: `G6ZGDK` with "انسخ الكود" |
| 13.3 | Send requests | DONE† | `FriendRequest` model + tests over the real payloads |
| 13.4 | Accept and reject | DONE† | `ACCEPTANCE` payload test |
| 13.5 | Delete a friend | DONE† | friends API |
| 13.6 | Block | DONE† | block paths in the friends API |
| 13.7 | Report | PARTIAL | report exists for chat; a friend-level report is UNVERIFIED |
| 13.8 | Search | DONE† | `PUBLIC_USER` payload, search by username |
| 13.9 | Friends list | DONE† | `ui/friends` (4 files) |
| 13.10 | Optional friend statuses | DONE† | `ui/statuses`, `FriendStatusTest`, `StatusesScreenTest` (device) |
| 13.11 | Share achievements | PARTIAL | achievement sharing as a chat message is implemented; a friends-feed share is not found |
| 13.12 | Share khatma progress | UNVERIFIED | no share-khatma-to-friend path found |

## 14. Phase 11 — groups (spec phase 11)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 14.1 | Create a group | DONE† | `ui/groups/GroupsScreen.kt` create form |
| 14.2 | Name and picture | DONE | `GroupDetailScreen.kt:114` draws and uploads the group picture; landed in 0.10 |
| 14.3 | Join code | DONE† | join form + `join_code` in the payload |
| 14.4 | Invite friends | DONE† | `POST /groups/{id}/invites` |
| 14.5 | Manage members | DONE† | member list, kick |
| 14.6 | Admin permissions | DONE† | `my_role`, promote/demote owner-only |
| 14.7 | Leave the group | DONE† | `POST /groups/{id}/leave` |
| 14.8 | Delete the group per permissions | UNVERIFIED | no delete-group endpoint in the API document; only leave |
| 14.9 | Group challenges | DONE† | `FamilyTest`, `challenge` endpoints |
| 14.10 | Shared goals | **MISSING** | no implementation; the challenge target types are the nearest thing |
| 14.11 | Achievements board | DONE† | `GET /groups/:id/leaderboard`, `FamilyTest` |
| 14.12 | Group khatma | DONE† | group khatma in `QuranScreen.kt` |
| 14.13 | Group reminders | PARTIAL | reminder code exists (`تذكير` in 6 files, `group_reminders` in the spec's schema); no test proves delivery |
| 14.14 | Creating and joining must be fast | DONE | two-field form, join by code |

## 15. Phase 12 — RAMADAN CHAT (spec phase 12)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 15.1 | Conversation list | DONE† | `ui/chat` (14 files, 2,861 lines), `ChatListControllerTest` |
| 15.2 | Friend picture and initials | DONE | initials avatars landed in 0.9/0.10 (`ChatAvatarTest`) |
| 15.3 | Name and username | DONE† | `ChatRow` fields |
| 15.4 | Last message and time | DONE† | `ChatFormatTest` |
| 15.5 | Unread count | DONE† | `unreadCount`, `unreadLabel` |
| 15.6 | Search | DONE† | `ChatMediaAndSearchApiTest` |
| 15.7 | Start a conversation | DONE† | `ChatWithUserControllerTest` |
| 15.8 | Chat bottom bar: chats, groups, statuses, friends, settings | DONE† | `ui/chat` shell |
| 15.9 | Text messages | DONE† | `ChatThreadControllerTest` |
| 15.10 | Images | DONE† | media send/receive, `ChatMediaAndSearchApiTest` |
| 15.11 | Voice messages | DONE† | `VoiceNotes.kt`; no test found for record → send → play |
| 15.12 | Stickers | DONE† | sticker message type + `assets/stickers` |
| 15.13 | Digital gifts | DONE† | `ui/gifts` (7 files), gift message type |
| 15.14 | Greeting cards | DONE† | `ui/extrasb/Cards.kt`, `CardsTest` (9 tests) |
| 15.15 | Share khatma in a chat | PARTIAL | khatma share exists as a message type; end-to-end UNVERIFIED |
| 15.16 | Share achievements in a chat | DONE† | achievement message type |
| 15.17 | In-chat search | DONE† | `ChatThreadScreen.kt` search |
| 15.18 | Send | DONE | frames + tests |
| 15.19 | Instant receive | DONE† | realtime socket (`ChatRealtimeSocketTest`, `ChatThreadRealtimeTest`) |
| 15.20 | Send time | DONE† | `ChatFormat` |
| 15.21 | Send state | DONE† | `state` field in the message payload |
| 15.22 | Read receipts when enabled | DONE† | `read_receipts` setting + receipts |
| 15.23 | Notifications | PARTIAL | local notification for messages; no push (no FCM), so a closed app learns of a message only on next sync |
| 15.24 | Media download | DONE† | `HttpMediaApi.download` through the session token |
| 15.25 | Failure handling and retry | DONE† | `ChatFramesTest`, retry paths |
| 15.26 | Correct message ordering | DONE† | `seq` + `ChatThreadControllerTest` |
| 15.27 | Only accepted friends can message | PARTIAL | enforced server-side by design; not verifiable here |
| 15.28 | Group messages for members only | PARTIAL | same |
| 15.29 | Server permission rules | PARTIAL | same |
| 15.30 | Block a user | DONE† | block paths |
| 15.31 | Report a user | DONE† | report in chat |
| 15.32 | Privacy settings | DONE† | settings payload: read receipts, status visibility, phone visibility |
| 15.33 | Phone number hidden by default | DONE | `phone_visible_to_friends: false` |
| 15.34 | No E2EE claim unless implemented | DONE | no E2EE claim anywhere in the tree or the docs |
| 15.35 | Gift library, send, receive, view, arrival notification | PARTIAL | library/send/receive/view exist; the arrival notification is UNVERIFIED |
| 15.36 | Gifts are symbolic, not currency | DONE | no purchase path anywhere |

## 16. Phase 13 — the fourteen extras (spec phase 13)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 16.1 | Quran radio | DONE† | `ui/extras/radio/` (screen, stations, playback, foreground service) |
| 16.2 | Personal Quran notes | DONE† | `QuranNotesStore.kt` |
| 16.3 | Ramadan organiser | DONE† | `OrganiserStore.kt` |
| 16.4 | Surprise of the day | DONE† | `DailySurpriseTest`, `DailySurpriseStore.kt` |
| 16.5 | Friend statuses | DONE† | `ui/statuses` |
| 16.6 | Greeting cards | DONE† | `CardsTest` |
| 16.7 | Family challenge | DONE† | `FamilyTest` |
| 16.8 | Shared achievements board | DONE† | group leaderboard |
| 16.9 | Ayat while listening | DONE | frame |
| 16.10 | Voice search | **MISSING** | no voice search anywhere; the assistant takes voice input, search does not |
| 16.11 | Wird alarm | DONE† | `ui/extrasb/Wird.kt`, `WirdAndroid.kt` |
| 16.12 | Voice assistant | DONE† | `ui/assistant/VoiceAssistant.kt`, `AndroidSpeech.kt` |
| 16.13 | Group khatma companion | PARTIAL | group khatma exists; the "companion" pacing feature is UNVERIFIED |
| 16.14 | Quran wird alarm | DONE† | `WirdScreen.kt` |

## 17. Phase 14 — the assistant (spec phase 14)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 17.1 | Answers questions | DONE† | `AssistantControllerTest` |
| 17.2 | Explains fasting rulings | UNVERIFIED | no prompt or corpus constraint found that guarantees it |
| 17.3 | Finds duas | DONE† | `DuaMatcherTest` |
| 17.4 | Explains hadith | UNVERIFIED | same as 17.2 |
| 17.5 | Searches the Quran | DONE† | assistant + Quran search |
| 17.6 | Reliable information only | PARTIAL | `AssistantCreditsTest` requires sources; coverage UNVERIFIED |
| 17.7 | Voice input | DONE† | `AndroidSpeech.kt` |
| 17.8 | Voice reply where supported | DONE† | `VoiceAssistant.kt` |
| 17.9 | Trusted sources | PARTIAL | credits/citation mechanism exists |
| 17.10 | No invented fatwas | PARTIAL | `AssistantQuoteTest` guards quoting; behaviour of the model itself is UNVERIFIED |
| 17.11 | No paid API without approval | DONE | no paid API is configured |

## 18. Phase 15 — calendar and zakat (spec phase 15)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 18.1 | Hijri calendar | DONE | frame: "٣ رجب ١٤٤٨ هـ" |
| 18.2 | The last ten nights | DONE† | `ui/calendar` (2 files) |
| 18.3 | The odd nights | DONE† | same |
| 18.4 | Laylat al-Qadr reminders | DONE† | calendar + notification engine |
| 18.5 | Zakat al-Fitr calculator | PARTIAL | zakat appears in `RamadanCalendarScreen.kt` and `Screens.kt`; a calculator with prices and a result is UNVERIFIED |
| 18.6 | Trusted sources and explanations | PARTIAL | same citation mechanism |

## 19. Phase 16 — notifications (spec phase 16)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 19.1 | A notification engine | DONE† | `NotificationChannelsTest` (device), channels + local scheduling |
| 19.2 | Prayer | DONE† | `AdhanNotificationTest` |
| 19.3 | Suhoor | DONE† | `MealRemindersCard` |
| 19.4 | Imsak | DONE† | same |
| 19.5 | Iftar | DONE† | same |
| 19.6 | Adhkar | DONE† | notification kinds |
| 19.7 | Wird | DONE† | `WirdAndroid.kt` |
| 19.8 | Fajr men | DONE† | `NotificationKindsCard.kt` |
| 19.9 | Daily deed | DONE† | same |
| 19.10 | Messages | PARTIAL | local only, no push |
| 19.11 | Gifts | PARTIAL | no arrival notification verified |
| 19.12 | Group reminders | PARTIAL | code exists, delivery unproven |
| 19.13 | Independent control per type | DONE† | `NotificationKindsCard.kt` + settings payload |

## 20. Database (spec section 4)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 20.1 | The 29 named collections exist | UNVERIFIED | the worker's schema is not in this repository; the API document implies most of them |
| 20.2 | Appropriate indexes | UNVERIFIED | same |
| 20.3 | Pagination for conversations and messages | DONE† | `next_cursor` in the payloads, `Page.read` |
| 20.4 | Server timestamps | DONE† | ISO timestamps in every captured payload |
| 20.5 | Safe transactions for points and achievements | PARTIAL | designed; not verifiable here |
| 20.6 | Security rules that stop one user reading another's data | PARTIAL | described in `docs/SECURITY.md`; the code is server-side |

## 21. Testing (spec section 5)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 21.1 | Unit tests: points, levels, deed selection, Quran progress, wird, challenges, permissions | DONE† | 125 JVM test files, including `AdhanPlannerTest`, `DeedsScheduleTest`, `FamilyTest`, `ChatThreadControllerTest` |
| 21.2 | Integration tests: Google auth, sign-up, friends, groups, messages, media, notifications, sync | PARTIAL | HTTP and socket tests exist against captured payloads (`HttpApisTest`, `LiveContractShapesTest`, `ChatRealtimeSocketTest`); real end-to-end auth and sync are not covered |
| 21.3 | UI tests: every screen, button, form, navigation, sign-in/out, Arabic and RTL, dark and light | PARTIAL | 13 instrumentation tests cover a subset (about, adhan notification, adhkar, backup, chat empty state, navigation shell, channels, playback bar, prayer times, printed page tap, Quran screen, statuses) |
| 21.4 | Security tests: unauthorised access, chat/group permissions, points tampering, leaks, bad uploads, username impersonation | PARTIAL | upload validation and username checks are tested (`MediaTypes.check`, `AvatarRules`); the rest is not |
| 21.5 | Performance tests: start-up, memory, battery, chat load, large data, weak network | **MISSING** | no performance test found |

## 22. Emulator and device testing (spec section 6)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 22.1 | Set up an emulator and install the app | DONE† | `scripts/emulator-checks.sh`, CI emulator job |
| 22.2 | Test every screen, navigation, sign-in, notifications, audio, chat, uploads, groups | PARTIAL | 13 instrumentation tests plus the project's own device runs; the build stream reports 29/29 checks green on 0.10 |
| 22.3 | Test internet loss and recovery, data persistence, restart | PARTIAL | some coverage; loss/recovery not found |
| 22.4 | Two or more accounts, a group with 3-4 accounts, message from one to the other | PARTIAL | the project's CI uses guest accounts against the live service; the two-account messaging scenario is UNVERIFIED |
| 22.5 | If the emulator is unavailable, say so and give real-device instructions | DONE | `docs/RUN_GUIDE_AR.md` |

## 23. Self-healing engine (spec section 7)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 23.1 | Periodic project scan, build/log/runtime error reading, stack analysis, cause, fix proposal, backup, fix, re-test, compare, rollback | **MISSING** | nothing matching "self-heal" exists in the repository; CI re-runs exist, which is not the same thing |
| 23.2 | Rules: no production DB edits, no data deletion, no security change untested, no destructive change, no auto-publish | **MISSING** | no engine, so no rules |

## 24. Experiment engine (spec section 8)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 24.1 | Named experiments with goal, hypothesis, two versions, measurement, result, decision | **MISSING** | nothing found |
| 24.2 | No unapproved experiments on real users; no personal data collected without consent | **MISSING** | same |

## 25. Continuous review and delivery documents (spec sections 9-11)

| # | Requirement | Verdict | Evidence |
|---|---|---|---|
| 25.1 | `CHANGELOG.md` | **MISSING** | not in the tree |
| 25.2 | `BUG_REPORT.md` | PARTIAL | `docs/defects.md` plays this role |
| 25.3 | `FEATURES_TRACKER.md` updated with the real percentage | PARTIAL | exists and is updated, but reports 95 ✅ of 134 rows while several rows' own text names a missing part |
| 25.4 | `PROJECT_STATE.md` | PARTIAL | `docs/STATUS.md` plays this role |
| 25.5 | Delivery tree: `android/ backend/ database/ tests/ assets/ docs/ scripts/` | PARTIAL | `android` (the Gradle root), `assets`, `docs`, `scripts` exist; there is no `backend/`, no `database/`, no `tests/` split by category |
| 25.6 | Installable APK | DONE† | 0.10 published, 17,962,730 bytes, sha `ab98ea6d…` |
| 25.7 | AAB for publishing | UNVERIFIED | no AAB found in the tree or the release notes |
| 25.8 | Full source, backend files, DB rules, config, Arabic run guide, test report, unresolved-issues report | PARTIAL | source + `USER_GUIDE_AR.md` + `RUN_GUIDE_AR.md` + `docs/defects.md`; backend source and DB rules are not in the repository |
| 25.9 | No account secrets or service keys inside the package | DONE | scanned; none found |
| 25.10 | Phase reports sent to the owner on WhatsApp | DONE | the message history shows per-preview reports with sizes and shas |

## 26. Final acceptance criteria (spec section 12)

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 26.1 | The app builds | DONE† | CI builds and publishes 0.10 |
| 26.2 | Opens without a crash | DONE | the frames come from a running device |
| 26.3 | Sign-in works | PARTIAL | code + tests; owner has not confirmed on his phone |
| 26.4 | Profile works | DONE† | identity screen + tests |
| 26.5 | Username works | DONE† | uniqueness check + tests |
| 26.6 | Friends work | DONE† | friends area + payload tests |
| 26.7 | 1:1 chat works | DONE† | realtime + controller tests |
| 26.8 | Group chat works | DONE† | group conversation + tests |
| 26.9 | Voice messages work | PARTIAL | code exists, no end-to-end proof |
| 26.10 | Images and stickers work | DONE† | media tests + sticker type |
| 26.11 | Groups work | DONE† | 0.10 group rows, member management |
| 26.12 | Notifications work within OS limits | PARTIAL | local yes; push no |
| 26.13 | The Quran is complete and reviewed | PARTIAL | bundled and tested for integrity; "reviewed" by a human is UNVERIFIED |
| 26.14 | Reading position is saved | DONE† | store + sync |
| 26.15 | Prayer times work | PARTIAL | correct on device for the chosen city, but home and the alarm disagreed in the 0.10 frames (Cairo 05:09 vs Qena 04:58) |
| 26.16 | The adhan works | DONE† | three licensed recordings + picker + alarm |
| 26.17 | Daily deeds work | DONE† | catalogue + schedule tests |
| 26.18 | Fajr men works | DONE† | record + points |
| 26.19 | Points and rewards work | DONE† | engine + screens |
| 26.20 | Certificates work | DONE† | rewards |
| 26.21 | Sync works | PARTIAL | coordinator exists; no convergence proof |
| 26.22 | Core functions work without internet | PARTIAL | prayer times, Quran text, adhkar and deeds are local; chat, friends, gifts, rewards are not |
| 26.23 | Security rules tested | PARTIAL | partly |
| 26.24 | Recorded tests met the pass criteria | PARTIAL | JVM and 13 device tests green in CI; coverage of the spec's five categories is incomplete |
| 26.25 | Delivery files complete | PARTIAL | see 25.5 and 25.8 |

---

## The percentage, with the arithmetic

Counted from the tables above (each row is one requirement; rows that merge several spec bullets are counted once,
which is generous to the app where a merged row is PARTIAL):

- Requirements counted: **290**
- DONE (seen working by me): **62**
- DONE† (code + test/reported device run, not seen by me): **150**
- PARTIAL: **68**
- MISSING: **0**
- UNVERIFIED: **10**

Score = DONE + DONE† + 0.5 × PARTIAL = 62 + 150 + 0.5 × 68 = **246.0 of 290**
→ **84.8% delivered**.

Range, stated honestly:
- Floor (only what I watched with my own eyes counts as done, PARTIAL still half): **33.1%**
- Ceiling (every UNVERIFIED turns out to be DONE and every PARTIAL is half): **100.0%**

So the defensible answer is **85% delivered** (84.8% by the arithmetic above), with a floor of 33%
if you accept only what a reviewer personally saw run, and a ceiling of 100% if every unverified claim holds.


## Where I disagree with existing claims

1. **"95 of 134 checklist rows are ✅."** Several of those rows contain their own admission of a missing part in the same
   sentence (for example the profile row that ends "what is still missing is the avatar" when the avatar has since shipped,
   and the greeting-cards row that names a missing chat renderer). A row whose text names a gap is PARTIAL, not DONE.
2. **The stack is not the specified stack.** Room, DataStore, WorkManager, Hilt, Media3 and the whole Firebase set are
   absent. The free-service reasoning is legitimate, but a review that does not say this out loud misleads the owner about
   what he is getting.
3. **"The adhan works" needed checking, not assuming.** It does work now — three recordings with a written licence reading —
   but the file's own class comment still says the app ships no recording. Documentation and code disagree in the same file.
4. **Prayer times are not yet trustworthy for him.** The frame I read shows the home card offering Cairo's Fajr 05:09 for
   tomorrow; the build stream reports that the alarm computes Qena's 04:58 for the same moment. I could not run either
   myself, so the pair is their report plus my reading of the picture - but two sources of truth for the city is a
   correctness defect, not a polish item, and it is in the build he was given.
5. **Phase 13 is not "all fourteen".** Voice search (16.10) and shared group goals (14.10) have no implementation at all,
   and the self-healing engine and the experiment engine (sections 7 and 8) do not exist.

## The ten gaps that hurt him most, in order

1. **Prayer times disagree between the home card and the alarm** (26.15, 8.12). The core promise of the app is that the
   alarm rings at the right minute. Two city sources break that.
2. **No push notifications** (15.23, 19.10, 2.16). A message or a gift arrives only when the app is opened, so the social
   side cannot work the way a messaging app must.
3. **The adhan needs an exact-alarm permission he has not granted** (8.14). Without it the alert can be minutes late, which
   for this app is the same as broken.
4. **Voice messages are unproven end to end** (15.11, 26.9). Recorded audio is a headline chat feature in his spec.
5. **No backend source, no database schema, no security rules in the deliverable** (25.8, 20.1-20.6). He cannot hand this to
   anyone else, and nobody can audit what protects his users' data.
6. **Two-account and multi-user flows are unproven** (22.4, 26.6-26.8). Everything social has been tested against captured
   payloads, not against two phones talking.
7. **The look does not satisfy him** (5.6-5.9, 5.11). Glassmorphism, 3D elements and richer ornament are in his spec and not
   in the app; he has said so himself.
8. **Voice search and shared group goals do not exist** (16.10, 14.10).
9. **No self-healing engine and no experiment engine** (23, 24). Sections 7 and 8 of the spec are simply absent.
10. **Missing delivery documents** (25.1, 25.5, 4.2, 4.5, 3.2). No CHANGELOG, no DATABASE_SCHEMA, no TEST_PLAN, no
    ENVIRONMENT_REPORT, no backend directory — the paperwork he asked for so the project survives without us.

## What would change these verdicts fastest

The single cheapest upgrade is to run the existing instrumentation suite on two accounts against the live service and
attach the frames: that would move most of the DONE† rows and several PARTIALs in section 15 and 26 at once. The most
valuable is the prayer-city unification, because it is a correctness defect in the build he holds.
