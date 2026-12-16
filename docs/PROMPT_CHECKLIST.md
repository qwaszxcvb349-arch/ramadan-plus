# PROMPT_CHECKLIST — RAMADAN+ against his own prompt

The definition of done for this project is the prompt itself, not this file. This file exists so
that "is it done" has one visible answer instead of a conversation.

**Source of truth:** the original prompt as he sent it, WhatsApp message
`wamid.HBgMMjAxMDQxNjg4NTI1FQIAEhggQUNFNENGQzkyQkY1QTlEMzI4Q0QwOTQ2MDM5ODdGRjIA`,
10 December 2026, 12:42, 16,576 characters. Every row below is one requirement quoted or closely
paraphrased from that message, in the prompt's own order. Where the audit's 111-item list disagrees
with the prompt text, the prompt text wins and the disagreement is noted.

**Statuses**

| Status | Means |
| --- | --- |
| ✅ | Exists and is covered by a test or a device run. |
| 🟡 | Exists but falls short of the prompt in a way named in the row. |
| ❌ | Not in the app at all. |
| ❓ | Not verified — the code may exist; nobody has checked it against the prompt yet. |

**How this was filled in:** by reading the code on `nav/screens` (26ace7a at the time of writing)
and the unit and instrumented suites. A row marked ✅ without a file or test named next to it is a
row I have not earned, and should be treated as ❓.

---

## Phase 0 — Environment

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 0.1 | فحص البيئة وإنشاء ENVIRONMENT_REPORT.md | ✅ | `docs/ENVIRONMENT_REPORT.md`: الـJDK 17 والـGradle 8.13 والـAGP 8.7.3 و`compileSdk 35` / `minSdk 24` / `targetSdk 35`، وجهاز الفحص (API 34، `google_apis`، `x86_64`، `pixel_6`)، وكل رقم مقروء من `gradle/wrapper/gradle-wrapper.properties` و`app/build.gradle.kts` و`.github/workflows/ci.yml` مش من الذاكرة. وفيه كمان الفشلين المعروفين في البيئة (`checkDebugAarMetadata` بمسار فاضي، و`shortMsg=Process crashed` اللي بيمنع أي ادعاء بنتيجة اختبار). `docs/INSTALLATION.md` فضل زي ما هو للتركيب. 15 ديسمبر 2026. |

## Phase 1 — Project analysis and the six documents

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 1.1 | PROJECT_ARCHITECTURE.md | ✅ | `docs/PROJECT_ARCHITECTURE.md` — modules from `settings.gradle.kts`, the data layer, five destinations, build and proof. |
| 1.2 | DATABASE_SCHEMA.md | ❌ | The schema lives in the backend repo, not here. |
| 1.3 | API_SPECIFICATION.md | ✅ | `docs/API_SPECIFICATION.md`, written on 2026-12-12 by reading every file in `data/http/`: each row is a client function and the request it makes, grouped by area, with the base URL, the three calls that create a session, the error contract and the paging shape. It says in its own last section what it does not cover - request and response schemas, rate limits and the database - because those belong to the backend and a document written from the client's reader would describe what the client tolerates, not what the server promises. |
| 1.4 | FEATURES_TRACKER.md | ✅ | `docs/FEATURES_TRACKER.md` points at this file rather than copying its statuses. |
| 1.5 | TEST_PLAN.md | ✅ | `docs/TESTING.md`, with counts read from result files. |
| 1.6 | SECURITY_PLAN.md | ✅ | `docs/SECURITY_PLAN.md` — what the app sends and holds, permissions, what the server owns, open items (token storage is not encrypted at rest). |
| 1.7 | Modules مستقلة | ✅ | `core/design`, `core/model`, `core/points`, `core/prayer`, `core/quran`, `core/recitation`. |
| 1.8 | مخطط اتصال التطبيق بالسيرفر | ✅ | `docs/APP_SERVER_CONNECTION.md` — a diagram plus a per-path table that says «مُتحقق» only where a test or device run proves it. |

## Phase 2 — Interface design

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 2.1 | عربي بالكامل و RTL | ✅ | Every screen; `LayoutDirection` handled in the shell. |
| 2.2 | كحلي ليلي وغذائي ذهبي هادئ | ✅ | `core/design/Palette.kt`, contrast tests (`PaletteTest`). |
| 2.3 | Glassmorphism و Water Glass للشريط السفلي | 🟡 | Glass surfaces exist (`Glass` in 4 files); no gradient/blur pass over the bar. |
| 2.4 | عناصر 3D وزخارف إسلامية | 🟡 | Ornaments exist and are tested; no 3D treatment. |
| 2.5 | وضع ليلي ونهاري | ✅ | `isSystemInDarkTheme` in the theme; both palettes tested. |
| 2.6 | الصفحة الرئيسية: الملف الشخصي، رمضان مبارك، الصلاة القادمة، العد التنازلي، المستوى والنقاط، الأصدقاء، تقدم الختمة، دعاء متغير | ✅ | Seven of the eight are in `ui/home`: the greeting (Ramadan's only inside Ramadan), the next prayer with a live countdown (now also in the day-done state, counting to tomorrow's Fajr), level and points, the khatma, the friends door, and the daily duaa, which is now filtered by season before it is chosen so a Laylat al-Qadr duaa cannot appear in December (`HomeDuaChoiceTest`). The eighth, the profile block, is built and draws from the first launch: with an identity the server has confirmed it shows the name, the username and the friend code, kept on the phone so a dead network leaves the last confirmed identity on screen instead of an error; without one it shows a «ملفك» card that opens the account tab, because the prompt's home list starts with the profile and drawing nothing there leaves the element missing exactly when it is most useful (`ProfilePrompt` in `ui/home/HomeScreen.kt`, `IdentityCache`, `DeviceProfile`). Proven by picture: `screenshot-home.png` from run 48913856059 shows «ملفك» with «أنشئ حسابك ليظهر اسمك هنا ويُحفظ تقدمك» above the greeting on a fresh install, and the same screen's earlier frames show the prayer card, the khatma, the points, the deed and the friends door. |
| 2.7 | الشريط السفلي: الرئيسية، القرآن، العبادات، التحديات، حسابي | ✅ | `TopDestination`. |
| 2.8 | المساعد الذكي كزر عائم | ✅ | `RamadanPlusApp` draws an `ExtendedFloatingActionButton` tagged `fab_assistant` over the home, worship, challenges and account tabs, and it opens `screen_assistant`. Hidden on the Quran tab because that is where the player bar lives, and on its own screen. `NavigationShellTest` asserts it exists, opens the assistant, and stays off the Quran tab. The bar went back to the prompt's five at the same time. | واتشغّل فعلاً على جهاز: `NavigationShellTest` نجح في تشغيل 16 ديسمبر 2026 (49650685661) اللي خلّص 48 اختبار instrumented بـ0 فشل، فهو مش «مكتوب ومتشغّلش» تاني.
| 2.9 | جميع الشاشات الداخلية | 🟡 | 15 screen packages exist; several prompt features have no screen yet (see Phases 12–13). |

## Phase 3 — Registration and accounts

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 3.1 | تسجيل الدخول بـ Google | 🟡 | Built and waiting on the one thing only the owner can supply, which he now has: `ui/account/GoogleSignIn.kt` asks the system through Credential Manager for a Google ID token minted for the web client ID (`setServerClientId`), and hands it to the same `POST /auth/google` the client already had; the audience is verified by the backend against that same value, and the client secret is not in the app. The button sits on the email screen beside the form, with the Testing-mode limit said before the tap and said again in words if Google refuses - `GoogleSignInTest` pins the wording and the classification (cancelled, no account, testing-only, network, unknown). Still partial because nothing has run against Google yet: the consent screen is in Testing with one test user, so the first real check is his own tap on his own phone. |
| 3.2 | البريد الإلكتروني | 🟡 | `ui/account/EmailAccountScreen.kt` now draws the form the client could already speak to: address, password and display name, with the checks that save a round trip (`EmailAccountRules`, 4 tests) and both halves - create an account, or sign back into one - over `POST /auth/email/register` and `POST /auth/email/login`. Yellow, not green, because the flow has never completed end to end: the server is over its write budget on 2026-12-11 and refuses to create an account, and the screen shows that refusal rather than a fake success. |
| 3.3 | استخدام الأساسيات دون تسجيل | ✅ | Offline-first; guest account is created once per install and nothing blocks on it. |
| 3.4 | تسجيل الخروج | 🟡 | The account tab now offers «تسجيل الخروج» for an account the server calls `email`, behind a confirmation that says what stays (the progress on this phone) and what ends (the session). `AppDeps.signOut` tells the server first and clears the tokens whether or not it answers; `SignOutRuleTest` pins the rule that a guest, and an account of an unknown kind, get no row at all. Not proven on a device: the row needs an email account to appear, and no run has created one, so there is no frame of it. |
| 3.5 | استعادة الحساب | 🟡 | التدفق موجود مش ناقص: `ui/account/EmailAccountScreen.kt` فيه تبديل «استعادة» بيفتح `recovery_code_field` و`recovery_new_password_field` و`recovery_submit`، وبيبعتها لـ`accounts.recoverWithCode` اللي بينده `POST /auth/email/recover` (إيميل + كود + كلمة سر جديدة، والسيرفر بيقفل كل الجلسات ويرجّع كود جديد). الكود بيتكتب بالمسافات زي ما بيتعرض، والعميل بيشيلها قبل ما يبعتها. أصفر لأن مفيش تشغيل على جهاز استخدمه فعلاً: محتاج حساب إيميل موجود والكود بتاعه، ومحدش عمل كده لسه. كود الاستعادة لحساب مسجّل دخول موجود كمان في `rotateRecoveryCode` (`POST /auth/email/recovery-code`، 409 لحساب جوجل). مراجَعة 15 ديسمبر 2026. |
| 3.6 | مزامنة الحساب بين الأجهزة | 🟡 | Server-side; the client does not reconcile two devices yet. |
| 3.7 | صورة شخصية، اسم، Username فريد، نبذة | 🟡 | The editor exists and is reachable from the account tab row «اسم المستخدم وكود الصديق» (`IdentityScreen`): a unique username checked against `GET /me/username` before it is saved, the friend code with a copy button, and now the name people see and a short bio saved through `PATCH /me` (`updateProfile`), with the screen showing what the server returned rather than what was typed. What is still missing is the avatar: there is no upload endpoint, and a button that cannot upload would be a fake. Pictured on the emulator in run 48928479274: `screenshot-identity.png` shows the header, «لسه مفيش اسم مستخدم» with the account's own name under it, the friend code `G6ZGDK` with «انسخ الكود», and the «اسمك ونبذتك» card with the display-name field filled with «ضيف IF0», the «نبذة قصيرة» field and «احفظ» - the name the server itself reports for a guest account, not a name typed by the capture script. |
| 3.8 | النقاط، المستوى، الأوسمة، الشهادات، الإنجازات | 🟡 | Points, level, badges, certificates and the achievements they stand for now exist as real screens, reached from the account tab row «المكافآت والنقاط» (`ui/rewards/`), and every number on them is the server's. What is still short of the row: the account tab does not draw them beside the profile itself, and the profile editor (avatar, name, username, bio) is not drawn yet - that half is the accounts stream's. |
| 3.9 | التحقق من Username قبل الاعتماد | ✅ | Server 409 handling in `HttpAccountsApi`. |
| 3.10 | كود صداقة تلقائي | ✅ | `friend_code` on the account, drawn on the account tab. |
| 3.11أ | رقم الهاتف **غير مكشوف** لأي مستخدم تاني | ✅ | `PublicProfile` في `data/model/Models.kt:87` معرّف بـ«اللي الناس تقدر تشوفه: أبدًا إيميل ولا رقم ولا إعدادات»، ومفيش أي موضع في `ui/` بيرسم رقم شخص تاني: الأرقام اللي بتظهر على الشاشة هي رقم المستخدم نفسه في التسجيل والاستعادة (واحد بس)، واللي بيكتبه هو في `NewContactScreen` و`NewChatByNumberSheet`. مراجَعة 14 ديسمبر 2026 على الهيد `90a3662`. |
| 3.11ب | رقم الهاتف **غير إلزامي** لإنشاء حساب | 🟡 تغيّر بقراره | البند ده اتنقض بتعليماته هو، 14 ديسمبر: «Signup is phone number first» والرقم بقى هو الحساب وطريق الدخول للجانبين. العميل بيعمل كده دلوقتي (`ui/onboarding`: رقم ثم كود، و`POST /auth/phone/start`). مش بنبني دخول بالإيميل بس عشان نرضّي سطر من برومبت أقدم، ومش بنشيل السطر من غير ما يتكتب إنه اتغيّر وليه. |

## Phase 4 — Quran

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 4.1 | المصحف كاملًا، السور والآيات، القراءة | ✅ | Tanzil text, 604 pages, `core/quran` tests walk the text. |
| 4.2 | البحث | ✅ | `ui/quran/QuranSearchScreen.kt` searches the bundled Tanzil text from the Quran tab (the repository's `search` is the matcher, basmala rule included). `QuranSectionTextTest` holds the summary and the surah/ayah line; the core matcher is covered by `TanzilQuranTextTest`. |
| 4.3 | الاستماع واختيار القارئ والتحكم بالصوت | ✅ | `core/recitation`, player bar, reciter picker. |
| 4.4 | حفظ موضع القراءة | ✅ | `ReadingProgressStore`, now with the instant of the write; `ui/quran/QuranSync.kt` sends it to `PUT /quran/progress` and adopts the server's place only when the other phone's write is strictly later (`QuranSyncMergeTest`). |
| 4.5 | العلامات المرجعية | ✅ | A verse bookmark with a label (`ui/quran/QuranMarks.kt`), a screen that lists them beside the written page's page marks (`QuranMarksScreen.kt`), and the server rows behind `GET/POST/DELETE /quran/bookmarks`. `QuranMarksCodecTest` (8) holds the list rules; `QuranSyncMergeTest` (9) holds the two-phone merge. |
| 4.6 | الملاحظات القرآنية | ✅ | `ui/extras/notes/QuranNotesScreen.kt` and its store: a note on a verse, kept on the phone. `QuranNotesTest` - 11 tests. Reached from the extras hub (`ExtrasRoutes.Notes`), which the shell registers through `extrasGraph`. Not photographed on a device yet. |
| 4.7 | خطة الختمة وحساب التقدم | ✅ | Khatma progress on home and in the reader. |
| 4.8 | مشاركة موضع القراءة مع صديق | 🟡 | `QuranShareScreen.kt` shares a verse to a friend or a group through `POST /quran/share`, and to any app as text. **تصحيح 16 ديسمبر 2026**: الجملة اللي كانت هنا - «the chat thread does not draw that type yet» - بقت غلط. النوع بيترسم: `ChatFormat.mediaLabel` و`bubbleText` فيهم `quran_position` → «📖 موضع في المصحف»، و`ChatControllers.kt:913` بيبني نص الفقاعة من `bubbleText`، فالصديق بيشوف فقاعة عليها اسمها مش سطر فاضي. `ChatFormatTest` فيه الحالتين (body فاضي، وbody مسافات). اللي لسه ناقص: السورة والآية جوه الفقاعة - `docs/API_SPECIFICATION.md:467` و`:683` معرّفين النوع ونداء المشاركة بس، ومفيش ولا مفتاح `metadata` مذكور، فالعميل اللي هيقرا `metadata.surah` هيبقى بيقرا حاجة السيرفر عمره ما وعد بيها. السطر يفضل أصفر لحد ما السيرفر يوثّق الحقول. (نفس الجملة القديمة لسه في `docs/SPEC_AUDIT.md:78`.) |
| 4.9 | الختمة الجماعية | ✅ | `GroupKhatmaScreen.kt`: a group's 604 pages split by the server (`POST /groups/{id}/khatma`), each member's range, my progress and the one-tap report of a page I read. `GroupKhatmaText` and `HttpQuranApiTest` cover the lines, the range arithmetic and the wire format. |
| 4.10 | عرض الآيات أثناء الاستماع | ✅ | `ui/quran/ListeningScreen.kt`: a screen with only the verse on it, large and centred, reached from the Quran index («الاستماع»), with the surah name and the ayah number above it, the position underneath, play/pause, and previous/next that ask the player for the neighbouring ayah of the same surah with the same reciter - so it is the same playback as the reader, not a second one. With nothing playing it says so and offers the reader instead of drawing an empty verse. The reader's own highlight stays. Pictured on the emulator in run 48924752529: `screenshot-listening.png` shows «البقرة · الآية 4», the verse itself, the position line and the three controls, with the pause button naming the state it would move to - so the recitation was running, not paused for the picture - and `evidence-listening.txt` reads the same words back off the device. The verse was centred vertically in the layout just after that frame, so the picture is one commit behind the spacing, not behind the behaviour. |
| 4.11 | مصدر موثوق للنص واختبار سلامته | ✅ | Tanzil, with a text-integrity test. |

## Phase 5 — Prayer and adhan

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 5.1 | تحديد الموقع بإذن المستخدم | ✅ | `DeviceLocation`, permission flow on the prayer screen. |
| 5.2 | مواقيت الصلوات الخمس وطرق حساب معتمدة واختيارها | ✅ | `core/prayer`, method picker, city list. |
| 5.3 | تحديد المذهب عند الحاجة | ✅ | `PrayerCalculationCard` draws «المذهب في العصر» as its own row (`calculation_madhab`) with its own dialog (`calculation_dialog_madhab`), choosing between الجمهور (one shadow) and الحنفي (two), and the choice goes into the same `PrayerSettings` the calculation and the adhan alarm read. The row said there was no madhhab option; there is. |
| 5.4 | الأذان بأصوات تتوفر حقوقها وتغيير المؤذن | ✅ | Three licensed recordings in the APK, picker, credits page, playback service. |
| 5.5 | تنبيهات الصلاة والسحور والإفطار | ✅ | Prayer alarms and adhan fire and are measured on a device (see 5.8). Suhoor, imsak and iftar are planned, defaulted and scheduled by `MealReminders.scheduleAll`, called at app start, on boot, on a change on the screen and after a fire (`ReminderScheduling` tests; `RemindersTest` asserts every kind with a default is owned by one of the two schedulers). What is not proven: none of the three has been heard ringing on a device. |
| 5.6 | عداد الصلاة القادمة | ✅ | `PrayerCountdown`, tested. |
| 5.7 | اختبار اختلاف التوقيت بين المدن والمناطق الزمنية | ✅ | Prayer schedule tests across cities and zones. |
| 5.8 | عمل التنبيهات دون إنترنت | ✅ | Alarms are local; `setAlarmClock` with the exemption. |
| 5.9 | إثبات تشغيل الصوت المختار على جهاز | ✅ | `AdhanPlaybackServiceTest` passed on the emulator in run 48866224334 (24 instrumented tests, 0 failures, 0 skipped): the chosen recording starts, its position advances, the notification carries «إيقاف الأذان», and stopping takes both the sound and the notification away. |

## Phase 6 — Worship and adhkar

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 6.1 | أذكار الصباح والمساء وأذكار الصلاة | ✅ | Morning and evening from حصن المسلم (`adhkar.tsv`, 24 items, pinned line by line by `AdhkarCatalogTest`), and now the remembrance after the prayer as its own set: `assets/adhkar/post_prayer.tsv`, six items from صحيح مسلم ٥٩١ و٥٩٦أ و٥٩٧أ - three istighfar, the salam, 33 tasbih, 33 tahmid, 34 takbir and the tahlil that completes the hundred, 105 taps - with its own chip, its own per-dhikr counters and its own progress (`PostPrayerAdhkarTest` pins the six ids, the repeats and the 105). It is not a time of day: `forHour` never returns it, tested for all 24 hours. Pictured on the emulator in run 48932721351: `screenshot-adhkar-after-prayer.png` shows the chip selected, «٠ من ٦» and «٠ من ١٠٥ عدّة», and the cards with «عدّ ٠/١» and «عدّ ٠/٣٣». That frame also caught the list keeping the morning set's scroll position, so it opened at the second dhikr; the set now resets to its first item when it is chosen. |
| 6.2 | أدعية رمضان | ✅ | `AdhkarLibraryScreen.kt` presents Ramadan duas from the Quran and sourced reports, with Arabic text and citations; `RamadanWorshipTest` checks catalog contents, sources, and stable links. |
| 6.3 | أحاديث صحيحة موثقة | ✅ | Browsable Arabic hadith records in `AdhkarLibraryScreen.kt`, each with source, grade and link; includes three authentic post-prayer adhkar reports. `RamadanWorshipTest` asserts those fields and excludes a known weak wording. |
| 6.4 | السبحة الإلكترونية | ✅ | `TasbihStore` saves a local counter and `AdhkarLibraryScreen.kt` provides increment/reset; `RamadanWorshipTest` checks increment/reset/overflow and `AdhkarLibraryScreenTest` exercises Android preferences on-device. |
| 6.5 | حفظ المفضلة وعدادات الأذكار | ✅ | `AdhkarFavoritesStore` saves favourites across adhkar, duas and hadith, beside the daily counters. `AdhkarLibraryScreenTest` (3 tests) has now run on the emulator and passed, in run 48866224334. |

## Phase 7 — The daily deed

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 7.1 | 45 عملًا، 30 منهم في رمضان | ✅ | `content/deeds.json` (45 rows, sha256 pinned), `RamadanDeedPlan`. |
| 7.2 | مشاهدة العمل وإنجازه وطلب عمل آخر والتفاصيل | ✅ | `ui/deeds`, with the swap record. |
| 7.3 | عدم التكرار حتى استنفاد المجموعة بآلية عادلة | ✅ | Plan rotation, tested. |
| 7.4 | حفظ حالة كل مستخدم بشكل مستقل | ✅ | Per-user store; the server keeps per-user state. |
| 7.5 | الكتالوج المعتمد هو نصه | ✅ | `content/deeds.json`, hash test on both sides; not one word reworded. |

## Phase 8 — رجال الفجر

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 8.1 | تسجيل الفجر و25 نقطة | ✅ | `WorshipController`, points engine. |
| 8.2 | سجل الإنجازات وعدد أيام المشاركة | ✅ | Fajr record screen with the run. |
| 8.3 | أوسمة 3 و7 و15 و30 | ✅ | `FajrBadges`, consecutive days. |
| 8.4 | الأمانة وعدم ادعاء التحقق وعدم العقوبة | ✅ | Stated on the screen; a missed day removes no badge. |

## Phase 9 — Points and rewards

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 9.1 | Points Engine مستقل بالنسب المحددة | ✅ | `core/points`, values tested. |
| 9.2 | مستويات وأوسمة وشهادات وإطارات وألقاب وسجل نقاط | ✅ | All six exist and all six come from the server. `core/points` keeps the level table; `GET /me/rewards` answers the badge, title and frame catalogues with `earned_at` plus the certificates; `PUT /me/rewards` records the chosen title and frame and refuses one that was not earned (403); `GET /points/transactions` is the log. Screens: `ui/rewards/` (hub, badges, certificates, titles, frames, points history). Tests: `RewardsControllerTest` (10), `RewardsFormatTest` (9), `RewardsHttpTest` (7) over a real loopback socket, and `tests/rewards.test.ts` (6) against the real service. |
| 9.3 | منع احتساب الإنجاز مرتين | ✅ | Duplicate guard by kind + source id, tested on both sides. |
| 9.4 | منع تعديل النقاط من التطبيق | ✅ | The client posts a kind and a source id, never an amount. |
| 9.5 | العمليات الحساسة محمية من السيرفر | ✅ | Server-side award; 401/403 tests. |

## Phase 10 — Friends

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 10.1 | إضافة بالـUsername وبكود الصداقة | ✅ | `ui/friends`. |
| 10.2 | طلبات وقبول ورفض وحذف وحظر وإبلاغ | ✅ | Requests, accept, reject and delete exist, and so do block and report: `FriendsScreen` draws «حظر» with a confirmation (`friends_block_confirm`) and «إبلاغ» with a reason list and a note (`friends_report_submit`), over `POST /blocks` and the report call. `FriendsControllerTest` covers the controller. Not verified on a device. |
| 10.3 | البحث وقائمة الأصدقاء | ✅ | Friends list and search. |
| 10.4 | حالات الأصدقاء الاختيارية | ✅ | `ui/extras/status/FriendStatusesScreen.kt`: a status the person chooses and can clear, with the rules in `FriendStatusTest` - 6 tests. Reached from the extras hub. Not photographed on a device yet. |
| 10.5 | مشاركة الإنجازات وتقدم الختمة | ✅ | The home card carries «شارك» under the khatma progress and under the level (`home_khatma_share`, `home_points_share`); each hands the phone's own share sheet the app's words about the person's own numbers, built from what the card is showing so a share cannot disagree with the screen (`ShareFormat`, 4 tests). |

## Phase 11 — Groups

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 11.1 | إنشاء مجموعة باسم وصورة وكود انضمام | 🟡 | Create with a name and a join code exists. The group picture exists too, but it is set from the group's own screen after creating it (`GroupDetailScreen` uploads and replaces it), not in the create flow the prompt describes. |
| 11.2 | دعوة الأصدقاء وإدارة الأعضاء وصلاحيات المشرف | 🟡 | الأعضاء والأدوار موجودين، والدعوة مش رقيقة زي ما كان مكتوب: `ui/groups/GroupDetailSections.kt` بيرسم شيت «إضافة أعضاء» بيقرا الأصدقاء من `GET /friends` وبعدين يشيل اللي في المجموعة محليًا (`GroupsModel.loadInvitable`)، باختيار متعدد و`GroupsModel.invite(userIds)` بيبعتهم كلهم مرة واحدة، ولكل فشل جملة عربية (`inviteFailureText`). وفي `GroupDetailScreen.kt` صف «دعوة بكود الانضمام» بيشير الكود بره التطبيق للي مش صديق، والصف بيقول إن الدعوة للأصدقاء بس. صلاحيات المشرف موجودة كسويتشات على العضو (`setMemberSwitches`: يبعت، يعدّل معلومات، يضيف أعضاء، يدعو بلينك). الناقص: مفيش سجل دعوات (مين اتدعا وامتى)، وإرسال آخر الرسائل مش مدعوم على السيرفر فالسويتش مقفول بنص بيقول كده. مراجَعة 15 ديسمبر 2026. |
| 11.3 | مغادرة وحذف وفق الصلاحيات | ✅ | `ui/groups`. |
| 11.4 | تحديات جماعية وأهداف مشتركة ولوحة إنجازات | ✅ | `GroupDetailScreen` draws «لوحة المجموعة» from `GET /groups/{id}/leaderboard` and «التحديات» with each challenge's target, participants and a join button, over `GET /groups/{id}/challenges` and `POST /challenges/{id}/join`. `GroupAdminModelTest` covers an admin starting one, a member joining, per-member progress, and a plain member being told why they cannot. |
| 11.5 | ختمة جماعية وتذكيرات للمجموعة | 🟡 | The khatma half is done: `GroupKhatmaScreen` splits the 604 pages by the server, shows each member's range, my progress and a one-tap report (row 4.9). The reminders half is not: `NotificationKind.GroupReminders` is drawn as a switch the app marks undeliverable, because the client has no server event to remind from. |

## Phase 12 — RAMADAN CHAT

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 12.1 | قائمة محادثات بصورة واسم وusername وآخر رسالة ووقت وغير مقروء | 🟡 | الصورة والاسم وآخر رسالة والوقت وغير مقروء كلهم موجودين: `ChatListRow` في `ui/chat/ChatListScreen.kt` بيرسم `ChatAvatar` (حرف أول ذهبي، والصورة بتتحط فوقه لما السيرفر يبعتها) والاسم وآخر رسالة والوقت وبادج غير المقروء. الـ username كان ناقص فعلاً: `ChatRow` مفيهوش حقل ليه، والسيرفر بيبعته على `peer` من الأول. اتضاف الحقل في `ChatState.kt`، وبيتعبّى في `ChatFormat.row` للمحادثة المباشرة بس (المجموعة عندها «مجموعة» ومفيش شخص واحد تتسمى)، وبيترسم جنب الاسم مش تحته لأن السطر اللي تحت الاسم هو آخر رسالة والصف ارتفاعه سطر واحد. `ChatFormatTest` فيه تلات حالات (اسم موجود، مجموعة، ولا حاجة). لسه 🟡 لأن الرسم نفسه مش متصوّر على جهاز: مفيش محادثة على الإيموليتور تصوّر صف فيه username. مراجَعة 15 ديسمبر 2026 على الهيد `9d861980`.
| 12.2 | البحث وبدء محادثة | ✅ | `ChatListScreen`, `chatWithUser`. |
| 12.3 | شريط سفلي للشات: محادثات، مجموعات، حالات، أصدقاء، إعدادات | 🟡 | الشريط موجود فعلاً في نصف الواتساب بخمس خانات: التحديثات (الحالات)، المكالمات، جهات الاتصال (الأصدقاء)، المحادثات، حسابي (الإعدادات) - ومعه `wa_exit` للرجوع لرمضان. متصوّر في `screenshot-signup-walk-5-landed.png` من تشغيل 15 ديسمبر 2026 (49604786717). اللي مش مطابق لسطر البرومبت: المجموعات مش خانة، وهي في قائمة قائمة المحادثات (`chat_list_communities`، «المجتمعات والقنوات»)، والمكالمات خانة زيادة البرومبت ماسماهاش. الاتنين مقصودين: الخانات الخمسة هي شريط واتساب اللي هو طلبه، ومش هنغيّر شريط اتظبط على طلبه عشان نطابق سطر أقدم - وده قرار يخصه لو عايز تاب للمجموعات. 🟡 لأن سطر القائمة نفسه (المجموعات/الإشعارات/المظهر) متأكد من الكود بس ومش متصوّر على جهاز. مراجَعة 15 ديسمبر 2026 على الهيد `5f6347b3`.
| 12.4 | رسائل نصية | ✅ | Full path with send, retry, ordering by seq, read receipts. Read state is now drawn: «تمت القراءة» on my own bubble, only from a live `message.read` event, and only for a seq that event covers (`ChatThreadRealtimeTest`). Nothing claims "delivered", because the client has no such evidence. |
| 12.5 | الصور والرسائل الصوتية والملصقات والستيكرات | 🟡 | مسار الإرسال كامل ومختبر على سوكيت حقيقي: `POST /media` multipart بالبايتات زي ما هي، وبعدها رسالة بـ`type` و`media_id` ونفس `client_id` عند الإعادة، وتنزيل بنفس هيدر الجلسة بيرجّع البايتات زي ما هي (`MediaApiTest`، `ChatMediaAndSearchApiTest`). الملصقات أربعة في الـAPK نفسه. **واتبعتت على جهاز فعلاً**: تشغيل 16 ديسمبر 2026 (49650685661) فتح المحادثة، فتح شيت الملصقات، اختار «هلال»، والفقاعات زادت من ١ لـ٢ - `screenshot-signup-walk-10-sticker-sent.png` بيبيّن فقاعة الهلال ووقتها، و`evidence-signup-walk-10-sticker.txt` فيه العدّ. اللي لسه مش متحقّق: منتقي الصور (نظام مش بيتدارج على إيموليتور بدون لمس) وتسجيل الصوت وسماعه - مفيش مايك في الإيموليتور، فالصورة والتسجيل محتاجين تليفونه. مراجَعة 16 ديسمبر 2026 على الهيد `05a22eb0`.
| 12.6 | الهدايا الرقمية وبطاقات التهنئة | 🟡 | الاتنين موجودين: الهدايا على السيرفر، وبطاقات التهنئة في `ui/extrasb/GreetingCardsScreen.kt` بتوصل من `RamadanPlusApp.kt:1038` بأربع تصميمات وبتتبعت كرسالة من نوع `card`. اللي ناقص إن البطاقة نفسها ما اتصوّرتش على جهاز، فالسطر يفضل أصفر لحد ما صورة منها تطلع من تشغيل الجهاز. (الوصف القديم «greeting cards are not» بقى غلط؛ 13.6 كان الصح.) |
| 12.7 | مشاركة ختمة القرآن والإنجازات | ✅ | The same feature as 10.5, closed once: `ShareFormat` and the two share buttons on the home card. Not photographed on a device yet. |
| 12.8 | البحث داخل المحادثة | 🟡 | `GET /conversations/{id}/search` is called with the query as an encoded parameter and the hits are drawn newest first with the matched text marked (`ChatThreadRealtimeTest` covers the call, the ordering and the marked ranges; a one-letter query is answered without a request). What is not verified: the search panel has never been drawn on a device. |
| 12.9 | استقبال فوري وإشعارات | 🟡 | A real WebSocket client (`data/net/WebSocket.kt`, handshake with the accept value checked, masked frames, fragmented text, ping/pong) drives a reconnect loop (`ChatRealtime`), proved against a real WebSocket server in `ChatRealtimeSocketTest`: an event pushed by the server reaches the screen's controller, a closed socket reconnects, and a dead port backs off instead of spinning. Pushed messages merge by id, so a message cannot appear twice, and a delete or a read receipt is applied in place (`ChatThreadRealtimeTest`). Message notifications exist as a channel plus a poster that honours the «الرسائل» switch and the system permission, and a foreground service keeps the socket alive off-screen. What is not verified: nothing here has run on a device, so no notification has actually appeared and the service has never been started by Android. **مراجَعة 16 ديسمبر 2026 (تشغيل 49734222747)**: الشق ده اتقفل. `MessageNotificationDeviceTest` جديد وفيه 3 حالات وعدّى على الجهاز (الملخّص: «OK (3 tests)» جوه تشغيل جهاز أخضر، 23 كلاس / 55 اختبار / 0 فشل): بينشر من `MessageNotifier.notify` الحقيقي وبعدين بيقرا الإشعار اللي أندرويد ماسكه على قناة `messages` - العنوان «سارة» والسطر «السلام عليكم» - وبعدين بيقفل مفتاح «الرسائل» فما بيتنشرش حاجة، وبيخلي المحادثة مفتوحة فما بيزوّغش. الخدمة الأمامية كمان بقت متجرّبة على الجهاز (`ChatRealtimeServiceStartTest`). اللي لسه ناقص: رسالة جاية من السيرفر الحقيقي توصل كإشعار من غير ما حد يلمس التليفون. |
| 12.10 | حماية: أصدقاء فقط، أعضاء فقط، حظر، إبلاغ، خصوصية | 🟡 | أصدقاء-فقط وأعضاء-فقط مفروضين ومختبرين. الحظر والإبلاغ في صفحة المحادثة: `ui/contacts/ContactInfoScreen.kt` بيرسم «حظر»/«إلغاء الحظر» (`contact_info_block`، قراءة من `GET /blocks` وكتابة بـ`POST /blocks`/`DELETE /blocks/{id}`) و«إبلاغ» (`contact_info_report`)، وفي `ui/chat/MessageActionSheet.kt` إبلاغ عن رسالة بعينها. وشاشة الخصوصية موجودة **ومتصوّرة**: `screenshot-privacy.png` من تشغيل 16 ديسمبر 2026 (49650685661) بيبيّن «الخصوصية» بمفتاحين - «رقمي يبان لأصدقائي» مقفول و«إشعار قراءة الرسائل» مفتوح - وشرح تحت كل واحد وسطر بيقول إن الاتنين إعدادات على السيرفر بتتغيّر بـ`PATCH /me/settings` (`PrivacyScreen.kt`، `Routes.Privacy` من تبويب حسابي). واتغطّت على جهاز: `PrivacyScreenTest` (اختبارين) عدّى في تشغيل 16 ديسمبر 2026 (49693866506) - بيقلب كل مفتاح لوحده ويتأكد إن اللي اتبعت هو الحقل ده بس والتاني `null` (ده عقد `PATCH /me/settings` الجزئي)، وحالة الرفض بتقول في الكلام وبتسيب المفتاح زي ما السيرفر سيبه. مراجَعة 16 ديسمبر 2026 على الهيد `add69ab6`.
| 12.11 | لا ادعاء E2EE | ✅ | Nothing claims encryption. |
| 12.12 | الهدايا رمزية وليست عملة | ✅ | Stated on screen; no points move. |
| 12.13 | رسالة من حساب محذوف تظهر كحساب محذوف | ✅ | «حساب محذوف», with tests on both message and gift. |

## Phase 13 — المميزات الإضافية (14 items)

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 13.1 | إذاعة القرآن | ✅ | `ui/extras/radio/`: a station list (`QuranRadioStations.kt`, 7 tests on the list and its licences), playback through `RadioPlaybackService`. Reached from the extras hub. Not photographed or heard on a device yet. **مراجَعة 16 ديسمبر 2026 (تشغيل 49734222747)**: اتصوّرت. الشاشة بترسم العنوان «إذاعة القرآن»، وكارت «لا شيء يعمل الآن / اختر إذاعة من القائمة»، وصفوف الإذاعات كل واحد جنبه «تشغيل»: عبد الباسط عبد الصمد (مرتل، مجوّد، برواية ورش)، محمود خليل الحصري، محمد صديق المنشاوي، مصطفى إسماعيل. الصورة في `screenshot-extras-radio.png`. اللي لسه ناقص: مفيش تشغيل ضغط «تشغيل» واتأكد إن الصوت شغال. |
| 13.2 | ملاحظات قرآنية شخصية | ✅ | The same feature as 4.6, closed once: `ui/extras/notes/`, `QuranNotesTest` - 11 tests. |
| 13.3 | منظم رمضان | ✅ | `ui/extras/organiser/`: a seven-item daily checklist with ticks, a per-day store and the day rollover (`OrganiserStore`), and the two times it can know - suhoor and iftar - taken from the same prayer schedule the adhan uses. `RamadanOrganiserTest` - 11 tests. Reached from the extras hub. |
| 13.4 | مفاجأة اليوم | ✅ | `ui/extras/surprise/`: the day's ayah by day of the year, held as a reference and drawn from the bundled mushaf so the card can never print a verse that is not Tanzil's. `DailySurpriseTest` - 11 tests. |
| 13.5 | حالات الأصدقاء | ✅ | The same feature as 10.4, closed once: `ui/extras/status/`, `FriendStatusTest` - 6 tests. |
| 13.6 | بطاقات التهنئة | 🟡 | `ui/extrasb/Cards.kt` و`GreetingCardsScreen.kt`: أربع تصميمات، وسطر بيكتبه اللي بيبعت، وبتتبعت كرسالة شات من نوع `card` (نوع السيرفر نفسه). `CardsTest` - 9 اختبارات. **والفقاعة بقت بترسم البطاقة**: `Message` بقى بيقرا `design` و`title_ar` من `metadata` (`cardDesign`/`cardTitle` في `Models.kt`)، و`ChatBubble.cardTitle`، و`ChatCardBubble` في `ChatThreadScreen.kt` بيرسم عنوان التصميم وسطر اللي بعت جوه إطار - بدل سطر نص مكتوب قدامه «بطاقة تهنئة:». `ChatFormatTest` فيه حالة بتغطي التلات طرق (عنوان من الرسالة، عنوان من الكتالوج بالـid، ولا حاجة). اللي لسه ناقص: البطاقة نفسها مش متصوّرة على جهاز - الرسم اتكتب والاختبارات عدّت في JVM، ومحتاج تشغيل جهاز يبعت بطاقة ويفتحها. مراجَعة 16 ديسمبر 2026 على الهيد `b85ed111`.
| 13.7 | تحدي العائلة | 🟡 | `ui/extrasb/Challenge.kt` و`FamilyHubScreen.kt`: تحدي في جروب العيلة بأنواع الأهداف الأربعة اللي السيرفر بيقبلها، ونافذة أيام، وتقدم كل عضو، والانضمام. `FamilyTest` - القواعد والحساب ومسار الإنشاء والقراءة. **تصحيح 16 ديسمبر 2026**: السطر ده كان بيقول إن السيرفر مالوش «هات تحديات الجروب» - غلط. `docs/API_SPECIFICATION.md:430` فيه `GET /groups/{group_id}/challenges` بيرجّع `{items: [Challenge & {participant_count, joined}], next_cursor}`، والعضو اللي مش في الجروب بياخد 404 مش ليستة فاضية. الناقص عند العميل مش عند السيرفر: `ExtrasBApi` فيه `createChallenge` و`challenge(id)` و`joinChallenge` بس، ومفيش نداء للليستة - فالعضو التاني لسه محتاج الـid. ده الشغل الجاي في السطر ده. مراجَعة 16 ديسمبر 2026 على الهيد `bf13fdde`.
| 13.8 | لوحة الإنجازات المشتركة | 🟡 | `ui/extrasb/Board.kt`, `FamilyHubScreen.kt`: the group's own ranking from `GET /groups/:id/leaderboard`, ties sharing a rank, the group total. `FamilyTest`. Falls short: points only - the endpoint carries no badge count. **مراجَعة 16 ديسمبر 2026**: الادعاء صح على السيرفر - `docs/API_SPECIFICATION.md:429` بيقول «members ordered by points earned inside the group window» وخلاص، مفيش عدّ شارات في الرد. فالسطر يفضل أصفر لحد ما السيرفر يرجّع شارات، أو لحد ما نقرر إن النقاط هي الإنجاز ونشيل الادعاء من السطر. |
| 13.9 | عرض الآيات أثناء الاستماع | ✅ | The same feature as 4.10, built once and pictured once: `ui/quran/ListeningScreen.kt`, described and evidenced there. The prompt lists it twice; there is one listening view, not two. |
| 13.10 | البحث الصوتي | ✅ | `ui/extras/voice/`: speech in through the phone's recogniser, the transcript searched against the bundled text, every recogniser failure named in Arabic. `VoiceSearchLogicTest` - 10 tests. The recogniser itself has not run on a device. |
| 13.11 | منبه الورد | 🟡 | `ui/extrasb/Wird.kt`, `WirdAndroid.kt`, `WirdScreen.kt`: a 604-page plan over 30 days that adds up exactly, a clock time the person sets, the system alarm clock (`setAlarmClock`), a silent notification naming today's pages, and re-arming after a fire and after a reboot. `WirdTest` - 11 tests on the plan, the clock and the reading. Falls short: the alarm has not been heard on a device. **تصحيح 16 ديسمبر 2026**: الشق التاني من الجملة القديمة («the route is registered at merge») بقى غلط - الشاشة مسجّلة (`RamadanPlusApp.kt:1061` على `Routes.Wird`) وليها صف في تاب حسابي (`account_row_wird`، «الورد القرآني»)، والتشغيل الجاي بيفتحها ويصوّرها وبيشغّل المفتاح ويسجّل قايمة المنبهات من `dumpsys alarm`. اللي يفضل ناقص: إن المنبه يرن بنفسه على جهاز - خطوات الشاشة خمسطعشر دقيقة، فالتشغيل مش قادر يطلب منبه دقيقتين ويستناه. |
| 13.12 | المساعد الصوتي | 🟡 | `ui/extrasb/Voice.kt`, `VoiceAndroid.kt`, `VoiceAssistantScreen.kt`: speech in through the phone's recogniser, the answer spoken back in Arabic through the phone's own voice, the disclaimer spoken with it, every recogniser failure named in Arabic. `VoiceTest` - 8 tests. Falls short: the recogniser and the voice have not run on a device, and a phone with no Arabic voice says so instead of reading. |
| 13.13 | رفيق الختمة الجماعية | 🟡 | `ui/extrasb/Khatma.kt`, `FamilyHubScreen.kt`: the group khatma's deal, my pages and where I continue, the group's progress, reporting pages capped at my share. `FamilyTest`. Falls short: the group khatma itself (11.5) is the groups stream's row; this is the companion view over the same three endpoints. |
| 13.14 | منبه الورد القرآني | 🟡 | The same feature as 13.11, closed once: `ui/extrasb/Wird.kt`, `WirdAndroid.kt`, `WirdScreen.kt`, `WirdTest`. The prompt lists it twice; there is one wird, not two. |

## Phase 14 — The assistant

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 14.1 | الإجابة عن الأسئلة وشرح الأحكام والبحث في القرآن والأحاديث | ✅ | Server answers from the corpus; the app renders answer, sources, credits. |
| 14.2 | مصادر موثوقة وعدم اختراع فتاوى أو أحاديث | ✅ | Server substitutes source text; the client shows the credit per source and the «المصدر غير معروف» fallback. |
| 14.3 | عدم الجزم فيما يحتاج متخصصًا | ✅ | `status: declined` draws as an answer; disclaimer line. |
| 14.4 | استقبال الأسئلة بالصوت والرد صوتيًا | ✅ | The assistant screen has both ends already: «اسأل بصوتك» listens through the phone's recogniser (`assistant_voice`) and «اسمع الجواب» reads the answer back (`assistant_speak`), and the spoken answer includes the disclaimer, because an answer that needs a specialist must not lose that sentence on the way to being heard. The recogniser and the voice have not run on a device, and a phone with no Arabic voice says so rather than reading Arabic in another language's sounds. A second, complete voice screen exists in `ui/extrasb/VoiceAssistantScreen.kt` and is deliberately not routed: one assistant, not two microphones behind two rows. |
| 14.5 | لا API مدفوع دون موافقة | ✅ | The deployed service is on free tiers. |

## Phase 15 — Calendar and zakat

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 15.1 | التقويم الهجري | ✅ | `HijriCalendar` (Umm al-Qura table), tested against the JDK chronology. |
| 15.2 | العشر الأواخر والليالي الوترية | ✅ | `RamadanNights`, calendar screen, 11 tests. |
| 15.3 | تذكيرات ليلة القدر | ✅ | `NotificationKind.Qadr` («ليلة القدر») is a kind with its own switch, and `QadrReminders.scheduleAll` walks to the next odd night of the last ten, sets one alarm half an hour after that night's Maghrib, and takes the alarm away once the ten are over. `QadrNightsTest` (6) holds the arithmetic: never an even night, never outside the last ten, and it stops at the end of the calendar's own table instead of guessing. Not heard on a device. |
| 15.4 | حاسبة زكاة الفطر | ✅ | `ZakatAlFitr`; refuses to compute without a real amount. |
| 15.5 | مصادر وتوضيحات موثوقة | ✅ | Sources card on the calendar screen. |

## Phase 16 — Notifications

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 16.1 | Notification Engine لكل نوع | ✅ | Kinds, per-kind settings, the editable reminder plan, `ReminderScheduler` (one alarm per kind, so a changed time replaces the old one) and `ReminderReceiver` (re-checks the switch, posts silently) exist and are tested. The missing call now exists too: `MealReminders` owns suhoor, imsak and iftar, and `Reminders` owns the adhkar, wird, fajr and daily deed, both called at app start, on boot, on a change on the screen and after a fire, with `RemindersTest` asserting that every kind with a default is owned by one of the two and that a passed time rolls forward rather than disappearing. `QadrReminders` handles the odd nights separately because they are dates, not a daily habit. |
| 16.2 | تحكم مستقل لكل نوع | ✅ | One switch per kind on the prayer screen (`NotificationKindsCard`), 7 tests. The three kinds that need a server event are drawn disabled with the reason, not as live switches. |

## Phase 19 — التسليم والنشر (delivery and release)

These rows exist because the delivery work has a checklist of its own now, and without rows here it
would be invisible to the only file we use to measure. None of them is done yet; every one is a
thing a person outside the build has to be able to open, run or repeat.

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| 19.1 | حزمة تسليم كاملة: نسخة قابلة للتركيب، وقائمة ما بداخلها، وما لم يُختبر بعد | ✅ | Release `preview-0.5`: asset `ramadan-plus-0.5-preview-debug.apk`, 15,158,161 bytes, SHA-256 `5332ff7a…c7993`, built from `3b1de2f` by run 48913856059, tag verified to point at that commit and the downloaded asset re-hashed to the same value. The release page carries what is in it, what was verified in that build (916 unit tests, 26 instrumented tests, cold start 2208 ms, certificate fingerprint), what was not (a real phone, corporate notification killing, speaker audio, Google sign-in, account recovery), the one-uninstall note, and the backup export/import steps; `docs/RUN_GUIDE_AR.md` is the tester's half. |
| 19.2 | دليل تشغيل عربي لمن يجرّب التطبيق | ✅ | `docs/RUN_GUIDE_AR.md`: install, and the honest choice about the old install - its build has no export screen, so the numbers either stay behind with it or are given up - plus the backup export/import that protects everything from 0.5 onward, the order to try the app in (ten numbered steps, each checking something different), what to write down when something breaks, what needs the network, and what has not been tested on a real phone. | `docs/USER_GUIDE_AR.md` covers using the app. There is no run guide for a tester: install steps, what to try in what order, what to write down when something breaks. |
| 19.3 | حزمة AAB للنشر على المتجر | 🟡 | Not built, and the reason is his decision rather than missing work: an AAB is a Play upload format, he has dropped Play over the card fee and installs from a direct link, and a bundle cannot be installed by hand. Producing one is free, but signing it needs a publishing key that must outlive CI and stay out of a public repository, and the token this stream holds cannot write repository secrets. If he ever wants Play, the first step is generating that one key and storing it somewhere durable. |
| 19.4 | سكربتات البناء قابلة للتشغيل من خارج هذا الوكيل | ✅ | `scripts/ci-locally.sh` runs what CI runs, in the same order and with the same scripts: the CI layout guard, the preview key, `assembleDebug`, every module's unit tests, the summary CI gates on, and the pinned-certificate check. It says where it stops - the instrumented suite needs an emulator, and `scripts/emulator-checks.sh` is the file the workflow runs on one. | `.github/workflows` builds and tests on every push, so CI is reproducible by anyone with the repo. There is no single script a person runs locally that says "do what CI does". |
| 19.5 | قياس أداء على جهاز حقيقي: فتح التطبيق، التمرير في المصحف، الشات | 🟡 | The device run now measures a cold start: it force-stops the app, launches it with `am start -W` and records `TotalTime` in `cold-start.txt`, which is printed in the job log and kept with the screenshots. That is one of the three numbers the row asks for, on an emulator rather than his phone, so the row stays yellow. Frame timing while scrolling the mushaf and the chat are not measured. |
| 19.6 | تغطية الشاشات: كل شاشة موجودة تُفتح وتُصوَّر | 🟡 | A set exists and is rebuilt on every device run: `scripts/emulator-checks.sh` drives the app and captured 105 frames in the run of 16 December 2026 (49665456962), up from 94 on 15 December (49526816057), from the home and its end of scroll through the Quran reader, the prayer screen with its refusals, the adhkar, the deeds, the account tab, the adhan picker and the sleep timer, plus a fixed-clock session and the location steps. What it does not cover: the extras hub and its six screens, the extras hub's own screens (the chat screens are covered now: the signup walk reaches the conversation list, a conversation, a sent message and a sticker), and the rewards screens. On 15 December the harness also gained a step that photographs الخصوصية and one that posts a status and captures the seen-by sheet, though the second has not produced a frame yet: it needs the statuses screen with a write button, which no run has reached. So: many screens, not every screen. **مراجَعة 16 ديسمبر 2026 (تشغيل 49734222747)**: اتفتحت شاشة «المزيد» (6 صفوف) وشاشة إذاعة القرآن، والصورتين في `screenshot-extras-hub.png` و`screenshot-extras-radio.png`. الأربع شاشات التانية (الملاحظات، المنظم، مفاجأة اليوم، حالات الأصدقاء) والصوت اتقال عليهم «no row on the hub» لأن البلوك داس BACK مرتين والتانية طلعت من الـhub - اتصلح، والتشغيل الجاي بيدخلهم. |
| 19.7 | سيناريو حسابين: شخصان يضيفان بعضهما ويتحدثان | 🟡 | The gap is closed in the app: `ui/account/IdentityScreen.kt` shows the account's own friend code with a copy button and sets a username, and the account tab leads with it (`account_row_identity`). `UsernameRulesTest` covers the validation. What is not done is the scenario itself: nobody has run two phones through add, accept and message, so the row stays yellow until someone does. |

---

## Cross-cutting requirements added after the prompt

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| X.1 | التطبيق يحدّث نفسه عند عودة الإنترنت دون فتحه | ✅ | `data/sync` (watcher + coordinator), 8 tests, first target is the guest account. |
| X.2 | كل ما يحتاج شبكة يلحق نفسه: دردشة، أصدقاء، مجموعات، هدايا، نقاط، مساعد | 🟡 | الطبقة موجودة: `data/sync/SyncCoordinator.kt` بتعمل تمريرة عند رجوع الشبكة، وفيها نوعين — كتابات مستنية (`SyncTask`) وقراءات قديمة (`SyncRefresh`). القراءات بقت مسجّلة بالاسم من 15 ديسمبر، والتسجيل التاني بنفس الاسم بيستبدل الأول، فشاشة بتتفتح كتير مش بتسيب وراها كولباك لكل فتحة (`SyncCoordinatorTest`). المسجّلين حاليًا: حساب الضيف، قائمة المحادثات، قائمة الأصدقاء، وقائمة المجموعات. الناقص: الهدايا والنقاط والمساعد لسه مش مسجّلين، ومفيش ولا كتابة بتتحط في الطابور عن طريق الكوردنتور لحد الآن — الكتابات اللي بتفشل أوفلاين بيتعامل معاها كل شاشة لوحدها. مراجَعة 15 ديسمبر 2026. |


## The five things he asked for on 2026-12-12

His words, WhatsApp, 2026-12-12: «ضيف الحاجات الناقصة دي وخلي في نظام حالات وستوريهات… وحسن من شكل
التطبيق… وبالنسبة للصوت بتاع القرآن ما شغلش». These five rows are his list, not the prompt's; they are
kept here so the same file answers "what is left" for both.

| # | Requirement | Status | Evidence |
| --- | --- | --- | --- |
| N.1 | صوت القرآن شغال على تليفونه | ✅ | Two defects fixed at `270dd15` (nothing asked the system for audio focus; one source was tried with no second) and proven on a device in run 48963556872 on `72a6b03`: `PlaybackBarOnDeviceTest` three tests, none skipped, including `theSelectedAyahSoundsWithARealDurationAndKeepsAdvancing`, which reads a real duration and then a position that moves forward without going backwards and with no playback error. The test refuses to run unless the recitation hosts answer, so a skip would have shown as one. Not yet heard on his own phone. |
| N.2 | نظام حالات وستوريهات: نص أو صورة، للأصدقاء، ٢٤ ساعة، مقروء/غير مقروء، مين شاف | ✅ | Wired to the six endpoints the backend published: `ui/statuses/` (`StatusesViewModel`, `StatusesScreen`), `data/api/StatusApi.kt`, `data/http/HttpStatusApi.kt`. The tray and the rings come from one `GET /statuses`, the viewer from `GET /statuses/{user_id}`, seen on every open, delete takes the picture with it, expiry is the server's `expires_at`. A picture uploads with `purpose=status`. Evidence: `StatusApiTest` 9 tests, `StatusesViewModelTest` 8 tests, `StatusesScreenTest` 2 on a device (run 48963556872, green). «مين شاف» became a real list on 15 December, when the backend added `GET /statuses/{status_id}/viewers` and `SeenBySheet` was drawn from it (60% sheet, شوهد بواسطة header with the count, 60dp rows with a 42dp face, relative time), with `SeenBySheetTest` 3 tests pinning that a refusal never looks like «محدش شاف». The audience grew the two list modes the server now keeps (`AudiencePickerDialog`, `AudiencePickerTest` 4 tests). Still open on this row: no device frame of the sheet yet - the harness step that posts a status and captures it is in 839dfb52 and its first frame is due from run 49497616148. Not yet done by a human with an account. |  واتشغّل على جهاز: تشغيل 15 ديسمبر 2026 (49635623546) خلّص الـ48 اختبار instrumented كلهم لأول مرة - منهم `SeenBySheetTest` و`AudiencePickerTest` و`StatusComposerAudienceTest` و`StatusesScreenTest` - وفشل واحد بس كان في `AudiencePickerTest` وتوقّعه هو الغلط (زر الحفظ مع صفر أصدقاء مفعّل عن حق: قائمة فاضية = «أنا بس»، فاتصلّح الاختبار في a5230e94). وشاشة «اللي شافوا» **اتصوّرت أخيراً**: `screenshot-seen-by.png` من تشغيل 16 ديسمبر 2026 (49678817528) - شاشة «حالتي» بالحالة المنشورة ووقت انتهائها، والتلات عدادات (شافوا/عملوا قلب/ردوا)، و«اخفي اللي شافوا»، ولوحة «شوهد بواسطة» اللي بتقول «محدش شاف الحالة دي لسه» لأن الحالة دي محدش فتحها، وتحتها صف «مين يشوف حالتي» بالتلات أوضاع. الوصول كان محتاج الباب الصح: زر «حالتي» في هيدر الحالات، مش صف التري (اللي بيفتح المحرر دايماً).
| N.3 | تحسين شكل التطبيق | 🟡 | Nine screens read from real frames: identity, the account tab, home, the Quran reader, prayer times (both halves), groups, the adhkar list, the chat list and the email/identity capture. Four had something genuinely wrong and were fixed - identity (three near-empty cards became one, save button above the fold), the account tab (chevrons, tighter rows, the extras named), home (put back in the prompt's order), and the chat list's empty state, which described a door and offered none and now opens the friends screen (proven by `ChatListEmptyStateTest` on a device, because that state's screenshot capture keeps skipping). The Quran reader, prayer times, groups and adhkar were checked and left alone: their chip rows are horizontal scrollers, not clipping, and nothing overlaps. The rewards screens and the email form with the recovery field have no usable frame yet - the capture labelled account-email shows the identity screen. |
| N.4 | الحاجات الصغيرة المدفونة تبقى ظاهرة | 🟡 | الحالات sits at the top of the friends screen, the account tab names the extras hub in its first sentence, and the empty chat list now opens the friends screen instead of only describing it. The unreachable duplicate friend-requests screen is gone (`Routes.FriendRequests`), since the inline «طلبات بانتظارك» list already does the same job. The extras hub itself has not been reorganised. |
| N.5 | الأجزاء اللي في إيد التطبيق من الفجوات الكبيرة | ✅ | All three client halves are built. Pictures: profile and group, upload-then-patch-then-delete, quota refusal in Arabic (`AvatarApiTest`). Second phone: `SecondPhoneRestore` runs as part of signing in on both the email and Google paths and says what came back (`SecondPhoneRestoreTest`, 4 tests), on top of the `GET /sync` reader (`SyncApiTest`, 3 tests). Recovery: the code at signup, «نسيت كلمة السر», and rotation (`RecoveryApiTest`, 4 tests). All three are in 0.7, which came from a green device run. What is still unproven is a human doing any of it with a real account. |
---

## What this file says about the whole

Counted from the table above, not estimated: **132 rows — 95 ✅, 36 🟡, 1 ❌**. This line is the
authoritative count, and it is produced by counting the rows in this file, nothing else: a status is
one of the three marks in the third column, one row per line, and the totals are the number of lines
carrying each mark. If this line and the table ever disagree again, the table wins and this line is
the bug - which is what happened: it said 56 / 33 / 30 while the table already said 61 / 38 / 20,
because nine branches changed rows and nobody recounted. It was wrong again on 2026-12-12, the other
way: it said 126 while the file held 124 numbered rows and 2 X rows, so two rows had gone in a merge
without anybody noticing. The recount that added his five new rows (N.1-N.5) found it.

Two things the number does not say, and both matter:

- **The extras stream's rows were all stale.** Eight rows (radio, notes, the organiser, the daily
  surprise, friend statuses, voice search, and the two Quran-note rows) were red on 2026-12-11 and
  every one of those features exists, is registered in the shell's `extrasGraph`, and has its own
  JVM tests. They are green now with the file and the test count named, and marked as not yet
  photographed on a device.
- **The streams' rows have now been folded in.** The groups, Quran and friends rows that were left
  yellow or red by the merge were re-read against the code on 2026-12-11 and updated: group
  challenges (11.4), the group khatma (11.5), block and report (10.2), the floating assistant (2.8),
  the four reminder kinds that were never scheduled (16.1), the Laylat al-Qadr reminder (15.3), and
  the two rows that rested on instrumented tests that had never run (5.9, 6.5) now rest on a device
  run that passed.
- **The instrumented suite runs now.** Until 16 December 2026 the whole instrumented suite had never
  finished on a device: it died at test 16 with an ANR, so every row that rested on an instrumented
  test rested on a test that had compiled and never completed. Run 49650685661 (16 December 2026)
  finished all 20 classes, 48 tests, 0 failures, one class per process, and its own summary line says
  so. The caveats below that were written before that run are kept as history; a row that still says
  "instrumented but never run" is stale and should say which run proves it.
- **✅ is not one thing.** A row with a named test is stronger than a row with a named file and no
  test. The audit checked every ✅ row and confirmed each named file and test class exists; where a
  row rests on an instrumented test that has compiled and never run, the row now says so in words
  (5.9, 6.5). The remaining rows that name a file but no test are marked as such in their evidence.

That is 47% of the prompt fully present and 72% present in some form. The audit scored the app 55
out of 100 with 87 of its 111 items missing outright; the difference is not a disagreement about the
code, it is a difference in how the rows are grouped and weighted, and it is why this file follows
the prompt's own phases.

The three largest blocks, in the order I will close them:

1. **Phase 16 notifications** (it also unblocks 15.3, 5.5 and 13.11) — one engine, per-type control,
   and the Laylat al-Qadr reminders that are already waiting for it.
2. **Phase 12 chat media** (12.5, 12.7, 12.8, 12.9) — the server already supports it; the app is the
   half that is missing.
3. **Phase 13 extras** (12 of the 14 are ❌) — the longest list and the cheapest items, mostly
   device-local.
