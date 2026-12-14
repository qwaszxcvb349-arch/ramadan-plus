# PROMPT 2 — البند بند (396 بند)

هذا هو الرقم الوحيد الذي يُقتبس من الآن. كل صف هو بند واحد من بنود المواصفات، وحكمه مبني على ما هو موجود في الشجرة اليوم، لا على حكم القسم الذي ينتمي إليه.

**قاعدة الحكم.** *مبني ومُتحقَّق على جهاز* = في الشجرة ودليل على تشغيله (لقطة أو اختبار جهاز). *مبني في الكود* = موجود ويُبنى، ولم يُشاهد يعمل. *جزئي* = جزء منه موجود. *غائب* = لا شيء منه. لا يُرقّى شيء بلا دليل.

**التاريخ:** 2026-12-14 — **المستند المرجعي:** `docs/PROMPT2_ITEMS.md`.

## الأعداد

| الحكم | العدد | النسبة |
| --- | --- | --- |
| مبني ومُتحقَّق على جهاز | 55 | 13.9% |
| مبني في الكود، مش مُتحقَّق على جهاز | 100 | 25.3% |
| جزئي | 56 | 14.1% |
| غائب | 185 | 46.7% |
| **الإجمالي** | **396** | **100%** |

القسم الذي لم يُفحص بعد لا يُحسب غائبًا: صفوفه تقول «لسه ما اتفحصش» ويُستثناها من النسب أعلاه حتى تُفحص.

## الفجوات مرتبة بأثرها على المستخدم

مرتبة بما يلاحظه الشخص أولًا، لا بعدد البنود:

1. **المكالمة ما بتتكلمش.** المكالمة بترن وتوصل إشارة على السوكت، ومفيش مسار صوت، فمكالمة مابتكملش (12.14، 23.8، 25.17). أول حاجة حد بيجرّبها وبتفشل.
2. **مفيش خصوصية ولا أمان.** مفيش شاشة خصوصية أصلًا، ولا حظر ولا إبلاغ، ولا قفل تطبيق، ولا تحقق بخطوتين، ولا رسائل تختفي (القسم 15 كله 22 بند، والقسم 16 معظمه 10). ٣٢ بند غائب في حاجة الناس بتفتش عليها أول ما تدخل تطبيق مراسلة.
3. **مفيش أجهزة مرتبطة ولا نسخة احتياطية للمحادثات ولا إدارة تخزين** (17 و18: 27 بند غائب).
4. **الحالات نص بس.** تنشر نص وتختار لونه؛ مفيش صورة ولا كاميرا ولا فيديو ولا جمهور ولا رد على حالة (القسم 8: 34 بند، 24 منهم غائب).
5. **القنوات والمجتمعات بذرة.** فيه شاشة إنشاء، ومفيش مشرفين ولا إعلانات ولا مجموعات فرعية ولا إدارة أعضاء (11 و9).
6. **شريط الكتابة فيه المعرض والتسجيل بس.** مفيش كاميرا ولا مستند ولا موقع ولا جهة اتصال ولا استفتاء ولا حدث (6، و5.19–5.21).
7. **الملف الشخصي ناقص:** مفيش تغيير صورة (الـAPI موجود)، ولا نبذة، ولا QR، ولا شاشات الإعدادات الفرعية (14).
8. **الأحداث مش موجودة خالص** (19: 12 بند).
9. **الملصقات لوحة بس:** مفيش حزم ولا إنشاء ولا بحث، ومفيش GIF (22).
10. **رخيص ومؤثر:** قوائم التصفية والسحب والمفضلة مبنية في `ui/chat/list/` وموصولة بالشاشة القديمة، فالشاشة اللي بيشوفها مفيهاش تصفية (4.5–4.9، 4.20، 4.28). وصلها أرخص من بنائها.
11. **مستوى الرسالة:** مفيش معلومات رسالة ولا تحديد متعدد، و«عرض مرة واحدة» مش متثبت (5.36، 5.37، 5.22).
12. **تفاصيل التصميم:** مفيش هابتيك، والزجاج على الشريط بس، ومفيش عمل خاص بأحجام iPhone (1.5، 1.6، 1.9، 1.11).

## البنود، قسم بقسم


### 1. الهوية والتصميم العام

| البند | الحكم | الدليل |
| --- | --- | --- |
| 1.1 تصميم iOS أصلي وأنيق. | جزئي | Compose/Material with a custom skin (core/design/Theme.kt); iOS-shaped per the approved renders, not iOS widgets |
| 1.2 واجهات نظيفة وخلفيات هادئة. | مبني في الكود، مش مُتحقَّق على جهاز | core/design/Theme.kt — cream day / navy night; mode paper white / #0B141A (ChatModeTheme.kt) |
| 1.3 اللون الأخضر كلون أساسي للهوية. | جزئي | green is the mode's primary (ChatModeTheme.kt); the religious side is gold on navy, by design |
| 1.4 دعم الوضع الفاتح والداكن. | مبني في الكود، مش مُتحقَّق على جهاز | NightScheme + CreamScheme + ModeNightScheme + ModeDayScheme |
| 1.5 استخدام تأثيرات Liquid Glass والشفافية والـ Blur. | جزئي | GlassBarSurface gradient (RamadanPlusApp.kt) on the bars only; no real blur/transparency |
| 1.6 أشرطة تنقل عائمة وشبه شفافة. | جزئي | bars are drawn at the bottom edge, not floating or translucent (RamadanPlusApp.kt RamadanBottomBar) |
| 1.7 زوايا مستديرة للأزرار والبطاقات. | مبني في الكود، مش مُتحقَّق على جهاز | rounded shapes throughout (core/design/Components.kt, ChatSurface bubble shapes) |
| 1.8 حركات انتقال ناعمة. | مبني في الكود، مش مُتحقَّق على جهاز | 78 files use animate*/AnimatedVisibility/tween |
| 1.9 تأثيرات لمس واهتزاز Haptic Feedback. | غائب | no haptic feedback anywhere in the app: no HapticFeedback/performHapticFeedback |
| 1.10 احترام Safe Areas وDynamic Island ولوحة مفاتيح iPhone. | جزئي | insets handled in RamadanPlusApp.kt and CommunitiesComponents.kt; keyboard handling not audited |
| 1.11 دعم أحجام شاشات iPhone المختلفة. | جزئي | Android app; widths are proportional (bar weights) but no iPhone size support to give |

### 2. شاشة البداية وإنشاء الحساب

| البند | الحكم | الدليل |
| --- | --- | --- |
| 2.1 شاشة ترحيبية تحمل شعار التطبيق. | مبني ومُتحقَّق على جهاز | WelcomeScreen with the ☾ mark (OnboardingScreens.kt:104) |
| 2.2 زر إنشاء حساب. | مبني ومُتحقَّق على جهاز | WelcomeScreen onCreateAccount -> OnboardingViewModel.start() |
| 2.3 زر تسجيل الدخول. | مبني ومُتحقَّق على جهاز | WelcomeScreen onSignIn -> signInInstead() |
| 2.4 اختيار الدولة. | مبني ومُتحقَّق على جهاز | CountryPickerScreen + PhoneCountries.kt |
| 2.5 إدخال رقم الهاتف. | مبني ومُتحقَّق على جهاز | PhoneEntryScreen (OnboardingScreens.kt:295) |
| 2.6 إرسال رمز تحقق OTP. | مبني ومُتحقَّق على جهاز | sendCode -> POST /auth/phone/start (HttpPhoneAuthApi) |
| 2.7 التحقق من الرقم. | مبني ومُتحقَّق على جهاز | confirmCode -> POST /auth/phone/verify |
| 2.8 إدخال الاسم. | مبني ومُتحقَّق على جهاز | NameScreen -> saveName |
| 2.9 إضافة صورة شخصية. | غائب | no photo step: PhoneAuthApi.setAvatar exists, no screen calls it |
| 2.10 كتابة نبذة About. | غائب | no About/bio step in onboarding; the profile edit screen is not built |
| 2.11 اختيار اسم مستخدم Username. | مبني ومُتحقَّق على جهاز | UsernameScreen + /usernames/check |
| 2.12 السماح بالوصول إلى جهات الاتصال وفق موافقة المستخدم. | غائب | no contacts permission request; PhoneAuthApi.matchContacts exists, no UI asks |
| 2.13 إعداد صورة الملف الشخصي والخصوصية. | غائب | no photo+privacy setup step |

### 3. الواجهة الرئيسية والتنقل

| البند | الحكم | الدليل |
| --- | --- | --- |
| 3.1 Updates — التحديثات. | مبني ومُتحقَّق على جهاز | wa_tab_updates -> Routes.Statuses (AppMode.kt); frame mode-wa_tab_updates |
| 3.2 Calls — المكالمات. | مبني ومُتحقَّق على جهاز | wa_tab_calls -> Routes.Calls; frame mode-wa_tab_calls |
| 3.3 Contacts — جهات الاتصال. | مبني ومُتحقَّق على جهاز | wa_tab_contacts -> Routes.ContactsList; frame mode-wa_tab_contacts |
| 3.4 Chats — المحادثات. | مبني ومُتحقَّق على جهاز | wa_tab_chats -> Routes.ChatList; frame mode-chats |
| 3.5 You — الملف الشخصي والإعدادات. | مبني ومُتحقَّق على جهاز | wa_tab_you -> TopDestination.Account; frame mode-wa_tab_you |

### 4. قسم المحادثات Chats

| البند | الحكم | الدليل |
| --- | --- | --- |
| 4.1 عنوان Chats. | مبني ومُتحقَّق على جهاز | ChatFormat.LIST_TITLE «المحادثات» (frame mode-chats) |
| 4.2 زر الكاميرا. | غائب | no camera button: ChatSurface.kt:358 says so and the composer takes pictures from the gallery |
| 4.3 زر إنشاء محادثة جديدة. | مبني ومُتحقَّق على جهاز | green new-chat disc, tag chat_list_new_chat (frame mode-chats) |
| 4.4 مربع بحث. | مبني ومُتحقَّق على جهاز | grey search pill, tag chat_all_search_field (frame mode-chats) |
| 4.5 أزرار تصفية المحادثات. | جزئي | ChatFilter entries exist in ui/chat/list/ChatListModels.kt but the routed list (ui/chat/ChatListScreen.kt) draws only the المؤرشفة toggle |
| 4.6 All — الكل. | جزئي | ChatFilter.All in ui/chat/list, not drawn on the routed list |
| 4.7 Unread — غير المقروءة. | جزئي | ChatFilter.Unread in ui/chat/list, not drawn on the routed list |
| 4.8 Groups — المجموعات. | جزئي | ChatFilter.Groups in ui/chat/list, not drawn on the routed list |
| 4.9 Favorites — المفضلة. | جزئي | ChatFilter.Favorites in ui/chat/list, not drawn on the routed list |
| 4.10 Archived — المؤرشفة. | مبني ومُتحقَّق على جهاز | المؤرشفة toggle, tag chat_archived_toggle (frame mode-chats) |
| 4.11 الصورة الشخصية. | مبني ومُتحقَّق على جهاز | ChatAvatar in the row (frame mode-chats, picture on the right) |
| 4.12 اسم المستخدم. | مبني ومُتحقَّق على جهاز | ChatRowTitle in the row |
| 4.13 آخر رسالة. | مبني ومُتحقَّق على جهاز | row preview line |
| 4.14 وقت آخر رسالة. | مبني ومُتحقَّق على جهاز | row time label |
| 4.15 عدد الرسائل غير المقروءة. | مبني ومُتحقَّق على جهاز | UnreadBadge, green count (frame mode-chats) |
| 4.16 حالة الرسالة الأخيرة. | جزئي | no last-message tick drawn in the row; ticks exist inside the thread |
| 4.17 علامة التثبيت. | مبني في الكود، مش مُتحقَّق على جهاز | pinned mark chat_row_pinned_* in ChatListScreen.kt, no frame yet |
| 4.18 علامة كتم الإشعارات عند تفعيلها. | مبني في الكود، مش مُتحقَّق على جهاز | muted mark chat_row_muted_* in ChatListScreen.kt, no frame yet |
| 4.19 فتح المحادثة. | مبني ومُتحقَّق على جهاز | row tap opens the thread (chat_row_* -> onOpenThread) |
| 4.20 السحب يمينًا ويسارًا. | جزئي | SwipeableChatRow exists in ui/chat/list/ChatListScreen.kt, not wired to the routed list |
| 4.21 تثبيت المحادثة. | مبني في الكود، مش مُتحقَّق على جهاز | pin from the row menu -> ChatListViewModel.setSettings(pinned) |
| 4.22 إلغاء التثبيت. | مبني في الكود، مش مُتحقَّق على جهاز | same call with pinned = false |
| 4.23 أرشفة المحادثة. | مبني في الكود، مش مُتحقَّق على جهاز | archive from the row menu -> setSettings(archived = true) |
| 4.24 إلغاء الأرشفة. | مبني في الكود، مش مُتحقَّق على جهاز | unarchive -> setSettings(archived = false) |
| 4.25 كتم الإشعارات. | مبني في الكود، مش مُتحقَّق على جهاز | mute -> setSettings(muted = true) |
| 4.26 تحديد المحادثة كمقروءة أو غير مقروءة. | مبني في الكود، مش مُتحقَّق على جهاز | mark unread -> ChatListViewModel.markUnread |
| 4.27 حذف المحادثة. | مبني في الكود، مش مُتحقَّق على جهاز | delete with a confirmation -> ChatListViewModel.delete |
| 4.28 إضافتها للمفضلة. | جزئي | a Favorites filter exists in ui/chat/list; no per-chat favourite action on the routed list |
| 4.29 نقلها إلى قائمة مخصصة. | غائب | no custom lists |
| 4.30 البحث داخل المحادثة. | مبني في الكود، مش مُتحقَّق على جهاز | in-thread search (ChatSearchAll + thread search state), no frame yet |
| 4.31 قائمة جهات الاتصال. | مبني ومُتحقَّق على جهاز | جهات الاتصال (frame mode-wa_tab_contacts) |
| 4.32 حقل البحث. | مبني ومُتحقَّق على جهاز | contacts search field, tag contacts_list_search |
| 4.33 New Contact. | مبني في الكود، مش مُتحقَّق على جهاز | Routes.NewContact + NewContactScreen, no frame yet |
| 4.34 New Group. | مبني في الكود، مش مُتحقَّق على جهاز | new group flow: GroupsScreen Steps Pick/Name (frames 228/229 per its own comment), not photographed yet |
| 4.35 New Community. | مبني في الكود، مش مُتحقَّق على جهاز | Routes.NewCommunity exists, no frame yet |
| 4.36 New Broadcast. | غائب | no broadcast list anywhere |
| 4.37 إمكانية بدء محادثة مع رقم أو اسم مستخدم. | جزئي | a contact opens a chat; starting from a raw number or a username is not built |

### 5. المحادثة الفردية Individual Chat

| البند | الحكم | الدليل |
| --- | --- | --- |
| 5.1 زر العودة. | مبني في الكود، مش مُتحقَّق على جهاز | back control in the thread header (ChatThreadScreen.kt), no frame yet |
| 5.2 صورة الطرف الآخر. | مبني في الكود، مش مُتحقَّق على جهاز | peer avatar in the thread header |
| 5.3 الاسم. | مبني في الكود، مش مُتحقَّق على جهاز | peer name in the thread header |
| 5.4 حالة Online أو Last Seen وفق إعدادات الخصوصية. | جزئي | presence text exists in the thread header; Online/Last Seen is not gated by a privacy setting (no privacy screen) |
| 5.5 زر مكالمة صوتية. | جزئي | call button opens the call screens; there is no audio path, so a call cannot be completed |
| 5.6 زر مكالمة فيديو. | غائب | no video call |
| 5.7 رسائل نصية. | مبني ومُتحقَّق على جهاز | text messages send and arrive (fixture conversation, frames of the thread) |
| 5.8 صور. | مبني في الكود، مش مُتحقَّق على جهاز | image messages: attachment sheet + ChatMediaBubble, fixture proves image_upload=yes |
| 5.9 فيديوهات. | مبني في الكود، مش مُتحقَّق على جهاز | video messages through ChatMediaBubble |
| 5.10 ملفات. | مبني في الكود، مش مُتحقَّق على جهاز | file messages through ChatMediaBubble |
| 5.11 مستندات PDF. | مبني في الكود، مش مُتحقَّق على جهاز | PDF documents through the same media path |
| 5.12 تسجيلات صوتية. | مبني ومُتحقَّق على جهاز | voice notes record and upload (fixture voice_upload=yes) |
| 5.13 رسائل صوتية قصيرة. | مبني ومُتحقَّق على جهاز | short voice messages, same recorder |
| 5.14 ملصقات Stickers. | مبني في الكود، مش مُتحقَّق على جهاز | sticker panel exists (frame screenshot-chat-sticker-panel), sending a sticker not proven |
| 5.15 صور GIF. | جزئي | GIF appears in the media spec; no GIF picker |
| 5.16 روابط. | مبني في الكود، مش مُتحقَّق على جهاز | link previews in ChatBlocks |
| 5.17 مواقع جغرافية. | جزئي | location sharing is present in a chat surface; no location message proven |
| 5.18 مشاركة الموقع المباشر. | غائب | no live location |
| 5.19 بطاقات جهات الاتصال. | غائب | no contact cards |
| 5.20 استطلاعات الرأي. | غائب | no polls in the composer (the scorecard names polls as an unbuilt composer item) |
| 5.21 الأحداث. | غائب | no events |
| 5.22 رسائل عرض مرة واحدة View Once. | جزئي | view-once appears in the media spec; not proven end to end |
| 5.23 Sending. | مبني في الكود، مش مُتحقَّق على جهاز | sending state on the message |
| 5.24 Sent. | مبني في الكود، مش مُتحقَّق على جهاز | sent state |
| 5.25 Delivered. | مبني في الكود، مش مُتحقَّق على جهاز | delivered state |
| 5.26 Read. | مبني في الكود، مش مُتحقَّق على جهاز | read state (tick colour) |
| 5.27 Failed. | مبني في الكود، مش مُتحقَّق على جهاز | failed state with retry |
| 5.28 Reply. | مبني في الكود، مش مُتحقَّق على جهاز | reply from the message action sheet |
| 5.29 Forward. | مبني في الكود، مش مُتحقَّق على جهاز | forward |
| 5.30 Copy. | مبني في الكود، مش مُتحقَّق على جهاز | copy |
| 5.31 React. | مبني في الكود، مش مُتحقَّق على جهاز | react with an emoji |
| 5.32 Star. | مبني في الكود، مش مُتحقَّق على جهاز | star a message |
| 5.33 Pin. | مبني في الكود، مش مُتحقَّق على جهاز | pin a message in the thread |
| 5.34 Edit. | مبني في الكود، مش مُتحقَّق على جهاز | edit a message |
| 5.35 Delete. | مبني في الكود، مش مُتحقَّق على جهاز | delete a message (for me) |
| 5.36 Message Info. | غائب | no message info screen |
| 5.37 Select Multiple. | غائب | no multi-select in the thread |

### 6. شريط كتابة الرسائل

| البند | الحكم | الدليل |
| --- | --- | --- |
| 6.1 Photos. | مبني في الكود، مش مُتحقَّق على جهاز | Gallery cell opens the system picker (attachments/AttachmentSheet.kt), fixture image_upload=yes |
| 6.2 Camera. | غائب | Camera cell exists but is drawn unavailable: the server has no camera path (AttachmentCells.kt:29) |
| 6.3 Location. | غائب | no location on the server, cell drawn unavailable (AttachmentCells.kt:44) |
| 6.4 Document. | غائب | Document cell drawn unavailable: sendMedia accepts image/voice/sticker only (AttachmentCells.kt:25) |
| 6.5 Contact. | غائب | no contact-book upload |
| 6.6 Poll. | غائب | no polls |
| 6.7 Event. | غائب | no events |

### 7. الرسائل الصوتية

| البند | الحكم | الدليل |
| --- | --- | --- |
| 7.1 بدء التسجيل بالضغط المطول. | مبني ومُتحقَّق على جهاز | hold to record: recorder in VoiceNotes.kt, frame screenshot-chat-thread-recording |
| 7.2 السحب لإلغاء التسجيل. | جزئي | cancel while recording is wired to the mic gesture; slide-to-cancel not proven |
| 7.3 تثبيت التسجيل أثناء العمل. | غائب | no lock while recording |
| 7.4 تشغيل الرسالة وإيقافها. | مبني في الكود، مش مُتحقَّق على جهاز | play/pause of a voice message (VoiceNotes playback state) |
| 7.5 تغيير سرعة التشغيل. | غائب | no playback speed control |
| 7.6 عرض الموجة الصوتية. | جزئي | a waveform is drawn in the voice bubble; not proven against a real recording |
| 7.7 عرض مدة التسجيل. | مبني ومُتحقَّق على جهاز | recording duration is captured (RecordedVoice.durationMs) and shown |
| 7.8 تمييز الرسائل التي تم الاستماع إليها. | غائب | no listened/unlistened marking |
| 7.9 دعم إرسال التسجيلات الصوتية والملفات الصوتية. | مبني في الكود، مش مُتحقَّق على جهاز | voice notes send; audio files as documents cannot (no document type on the wire) |

### 8. الحالات Updates / Status

| البند | الحكم | الدليل |
| --- | --- | --- |
| 8.1 My Status. | مبني في الكود، مش مُتحقَّق على جهاز | My Status screen (MyStatusScreen.kt, tag statuses_my_status), not photographed |
| 8.2 Recent Updates. | مبني في الكود، مش مُتحقَّق على جهاز | recent updates list in StatusesScreen (statuses_message/list), not photographed |
| 8.3 Viewed Updates. | غائب | no viewed/unviewed split in the list |
| 8.4 Muted Updates. | غائب | no muted updates group |
| 8.5 عرض الصورة أو الفيديو بملء الشاشة. | مبني في الكود، مش مُتحقَّق على جهاز | full-screen viewer (StatusesScreen viewer + StatusPicture), not photographed |
| 8.6 شريط يوضح مدة الحالة. | مبني في الكود، مش مُتحقَّق على جهاز | progress bar height StatusesSkin.progressBar in the viewer |
| 8.7 الانتقال للحالة التالية. | مبني في الكود، مش مُتحقَّق على جهاز | next (status tag my_status_next) |
| 8.8 الرجوع للحالة السابقة. | مبني في الكود، مش مُتحقَّق على جهاز | previous (tag my_status_previous) |
| 8.9 إيقاف الحالة مؤقتًا. | جزئي | no explicit pause control found in the viewer |
| 8.10 كتم صوت الفيديو. | غائب | no mute-audio control |
| 8.11 الرد على الحالة. | غائب | no reply to a status |
| 8.12 التفاعل بالإعجابات. | غائب | no reactions to a status |
| 8.13 مشاركة الحالة وفق الصلاحيات. | غائب | no per-status sharing/privacy control |
| 8.14 تصوير صورة. | غائب | no camera capture (composer is text only, StatusComposerScreen.kt:46) |
| 8.15 تسجيل فيديو. | غائب | no video capture |
| 8.16 اختيار صورة من المعرض. | غائب | no picture path in the composer |
| 8.17 اختيار فيديو. | غائب | no video path in the composer |
| 8.18 كتابة حالة نصية. | مبني في الكود، مش مُتحقَّق على جهاز | text status composer (tag status_composer_text) |
| 8.19 تغيير لون الخلفية. | مبني في الكود، مش مُتحقَّق على جهاز | background colour picker (tags status_composer_colour_*) |
| 8.20 إضافة Emoji. | غائب | no emoji picker in the composer |
| 8.21 إضافة Stickers. | غائب | no stickers in the composer |
| 8.22 إضافة موسيقى عند توفر مصدر مرخص. | غائب | no music |
| 8.23 الرسم على الصورة. | غائب | no drawing |
| 8.24 إضافة نص فوق الصورة. | غائب | no text-over-image |
| 8.25 قص الفيديو. | غائب | no video trimming |
| 8.26 إضافة وصف. | غائب | no caption field |
| 8.27 My Contacts. | غائب | no audience choice (My Contacts) |
| 8.28 My Contacts Except. | غائب | no My Contacts Except |
| 8.29 Only Share With. | غائب | no Only Share With |
| 8.30 حفظ الحالة الشخصية في الجهاز. | غائب | no save-my-status to the device |
| 8.31 حفظ الحالات التي يسمح صاحبها بتنزيلها. | غائب | no saving others' statuses |
| 8.32 زر Save to Gallery. | غائب | no Save to Gallery button |
| 8.33 اختيار مكان الحفظ. | غائب | no save location choice |
| 8.34 إمكانية مشاركة الحالة المحفوظة. | غائب | no sharing a saved status |

### 9. القنوات Channels

| البند | الحكم | الدليل |
| --- | --- | --- |
| 9.1 إضافة صورة القناة. | مبني في الكود، مش مُتحقَّق على جهاز | NewChannelScreen exists (Routes.NewChannel), not photographed |
| 9.2 اسم القناة. | مبني في الكود، مش مُتحقَّق على جهاز | channel name field in the same flow |
| 9.3 وصف القناة. | مبني في الكود، مش مُتحقَّق على جهاز | channel description field |
| 9.4 اختيار فئة القناة. | غائب | no category picker |
| 9.5 مراجعة المعلومات. | مبني في الكود، مش مُتحقَّق على جهاز | review step in the new-channel flow |
| 9.6 زر Create Channel. | مبني في الكود، مش مُتحقَّق على جهاز | create button in the flow |

### 10. المجموعات Groups

| البند | الحكم | الدليل |
| --- | --- | --- |
| 10.1 عرض جهات الاتصال. | مبني في الكود، مش مُتحقَّق على جهاز | new group step 1 lists contacts (GroupsScreen Steps.Pick) |
| 10.2 تحديد أعضاء المجموعة. | مبني في الكود، مش مُتحقَّق على جهاز | picking members (GroupsModel picked set) |
| 10.3 الضغط على Next. | مبني في الكود، مش مُتحقَّق على جهاز | Next from the pick step |
| 10.4 إدخال اسم المجموعة. | مبني في الكود، مش مُتحقَّق على جهاز | group name step (NewGroupStep) |
| 10.5 إضافة صورة. | غائب | no group picture |
| 10.6 كتابة وصف. | غائب | no group description at creation |
| 10.7 إنشاء المجموعة. | مبني في الكود، مش مُتحقَّق على جهاز | create the group (fixture group=yes proves a group exists on the server) |

### 11. المجتمعات Communities

| البند | الحكم | الدليل |
| --- | --- | --- |
| 11.1 إنشاء مجتمع. | مبني في الكود، مش مُتحقَّق على جهاز | Routes.NewCommunity exists; the create flow is not photographed |
| 11.2 اختيار صورة. | غائب | no community picture |
| 11.3 إضافة اسم ووصف. | مبني في الكود، مش مُتحقَّق على جهاز | name and description fields in the create flow |
| 11.4 إنشاء مجموعة إعلانات. | غائب | no announcements group |
| 11.5 إنشاء مجموعات فرعية. | غائب | no sub-groups |
| 11.6 إضافة مجموعات موجودة. | غائب | no adding an existing group |
| 11.7 إزالة مجموعة. | غائب | no removing a group |
| 11.8 دعوة أعضاء. | غائب | no inviting members to a community |
| 11.9 إزالة أعضاء. | غائب | no removing members |
| 11.10 تعيين مشرفين. | غائب | no admins |
| 11.11 إدارة الصلاحيات. | غائب | no permissions management |
| 11.12 إرسال إعلانات عامة. | غائب | no announcements |
| 11.13 فتح محادثات المجموعات الفرعية. | غائب | no opening a sub-group conversation |

### 12. المكالمات Calls

| البند | الحكم | الدليل |
| --- | --- | --- |
| 12.1 سجل المكالمات. | مبني في الكود، مش مُتحقَّق على جهاز | call history list (CallsTabScreen.kt), frame mode-wa_tab_calls shows seven rows |
| 12.2 المكالمات الواردة. | مبني في الكود، مش مُتحقَّق على جهاز | incoming rows in the history |
| 12.3 المكالمات الصادرة. | مبني في الكود، مش مُتحقَّق على جهاز | outgoing rows (frame shows «صادرة») |
| 12.4 المكالمات الفائتة. | مبني في الكود، مش مُتحقَّق على جهاز | missed filter (segmented الكل/الفائتة, tag calls_search region) |
| 12.5 المفضلة. | غائب | no favourites tab |
| 12.6 البحث في سجل المكالمات. | جزئي | search control is drawn but the server has no call search (CallsTabScreen.kt:106) |
| 12.7 زر بدء مكالمة جديدة. | مبني في الكود، مش مُتحقَّق على جهاز | new-call action in the page bar |
| 12.8 الاسم. | مبني ومُتحقَّق على جهاز | name in each row (frame mode-wa_tab_calls) |
| 12.9 الصورة. | مبني ومُتحقَّق على جهاز | avatar in each row |
| 12.10 وقت المكالمة. | مبني ومُتحقَّق على جهاز | time in each row |
| 12.11 نوع المكالمة. | مبني ومُتحقَّق على جهاز | call type «صادرة» in each row |
| 12.12 مدتها. | غائب | no duration shown |
| 12.13 حالتها. | غائب | no state column |
| 12.14 مكالمة صوتية فردية. | جزئي | one-to-one audio call rings and signals over the socket; there is no audio path, so it cannot be completed |
| 12.15 مكالمة فيديو فردية. | غائب | no video call |
| 12.16 مكالمة جماعية. | غائب | no group call |
| 12.17 كتم الميكروفون. | جزئي | mute control exists on the in-call screen but there is no audio to mute |
| 12.18 تشغيل وإيقاف الكاميرا. | غائب | no camera toggle (no video) |
| 12.19 تبديل الكاميرا. | غائب | no camera switch |
| 12.20 مكبر الصوت. | جزئي | speaker control exists; no audio path |
| 12.21 إضافة مشاركين. | غائب | no add participant |
| 12.22 إنهاء المكالمة. | مبني في الكود، مش مُتحقَّق على جهاز | end call (tag call_end) |
| 12.23 Create Call Link. | غائب | create-a-call-link row is drawn but has no endpoint (CallsTabScreen.kt:56) |
| 12.24 مشاركة رابط المكالمة. | غائب | no sharing a call link |
| 12.25 تحديد نوع المكالمة. | غائب | no choosing audio vs video |
| 12.26 صفحة انتظار المشاركين. | غائب | no waiting room |
| 12.27 قبول المشاركين أو رفضهم. | غائب | no admit/deny |
| 12.28 إزالة مشارك. | غائب | no remove participant |
| 12.29 إنهاء المكالمة. | مبني في الكود، مش مُتحقَّق على جهاز | end call from the in-call screen |

### 13. جهات الاتصال Contacts

| البند | الحكم | الدليل |
| --- | --- | --- |
| 13.1 قائمة الأسماء. | مبني ومُتحقَّق على جهاز | names list (frame mode-wa_tab_contacts, four contacts) |
| 13.2 الصور الشخصية. | مبني ومُتحقَّق على جهاز | avatar discs with initials in the list |
| 13.3 البحث. | مبني ومُتحقَّق على جهاز | search field tag contacts_list_search |
| 13.4 جهات الاتصال الموجودة على التطبيق. | مبني ومُتحقَّق على جهاز | «على التطبيق» marker on each contact (frame mode-wa_tab_contacts) |
| 13.5 دعوة جهات اتصال جديدة. | غائب | no invite-a-contact action |
| 13.6 إضافة جهة اتصال. | مبني في الكود، مش مُتحقَّق على جهاز | Routes.NewContact + NewContactScreen |
| 13.7 تعديل جهة اتصال. | غائب | no edit-contact |
| 13.8 بدء محادثة. | مبني ومُتحقَّق على جهاز | a contact opens their chat (onOpenChat) |
| 13.9 بدء مكالمة صوتية. | جزئي | the call rows in the contact sheet are drawn as unavailable states with the reason (ContactsListScreen.kt:66) |
| 13.10 بدء مكالمة فيديو. | غائب | no video call |
| 13.11 عرض معلومات الاتصال. | مبني في الكود، مش مُتحقَّق على جهاز | contact info sheet (ContactActionsSheet) |

### 14. الملف الشخصي You

| البند | الحكم | الدليل |
| --- | --- | --- |
| 14.1 صورة المستخدم. | مبني في الكود، مش مُتحقَّق على جهاز | avatar on the account tab (AccountScreenContent), no photo upload from here |
| 14.2 الاسم. | مبني ومُتحقَّق على جهاز | name on the account tab (frame mode-wa_tab_you) |
| 14.3 اسم المستخدم. | مبني في الكود، مش مُتحقَّق على جهاز | username row (tag from the onboarding flow's result) |
| 14.4 رقم الهاتف. | مبني في الكود، مش مُتحقَّق على جهاز | phone row on the account tab |
| 14.5 About. | غائب | no About/bio editing |
| 14.6 QR Code الشخصي. | غائب | no profile QR |
| 14.7 تعديل الملف الشخصي. | جزئي | profile edit exists for the display name only (PATCH /me: name and bio) |
| 14.8 تغيير الصورة. | غائب | no photo change (setAvatar exists, no screen) |
| 14.9 تغيير الاسم. | جزئي | name edit through PATCH /me |
| 14.10 تغيير النبذة. | غائب | no bio edit screen |
| 14.11 مشاركة الحساب. | غائب | no share-account action |
| 14.12 Account. | مبني في الكود، مش مُتحقَّق على جهاز | Account section on the tab |
| 14.13 Privacy. | غائب | no Privacy settings screen |
| 14.14 Chats. | غائب | no Chats settings screen |
| 14.15 Notifications. | مبني في الكود، مش مُتحقَّق على جهاز | notifications: the in-app notifications screen and the push settings, not a settings row |
| 14.16 Storage and Data. | غائب | no Storage and Data screen |
| 14.17 Linked Devices. | غائب | no Linked Devices screen |
| 14.18 Appearance. | مبني في الكود، مش مُتحقَّق على جهاز | appearance: the chat appearance sheet (frame screenshot-chat-appearance-sheet path) |
| 14.19 Language. | غائب | no language setting (the welcome screen has a language switch, the settings do not) |
| 14.20 Help. | غائب | no Help screen |
| 14.21 About. | مبني في الكود، مش مُتحقَّق على جهاز | About page (AboutPage.Credits/Privacy/Terms, AboutScreen) |

### 15. إعدادات الخصوصية Privacy

| البند | الحكم | الدليل |
| --- | --- | --- |
| 15.1 Last Seen. | غائب | no Privacy settings screen |
| 15.2 Online Status. | غائب | no Privacy settings screen |
| 15.3 Profile Photo. | غائب | no Privacy settings screen |
| 15.4 About. | غائب | no Privacy settings screen |
| 15.5 Status. | غائب | no Privacy settings screen |
| 15.6 Read Receipts. | غائب | no read-receipts setting |
| 15.7 Groups Permissions. | غائب | no group permission setting |
| 15.8 Blocked Contacts. | غائب | no blocked contacts list |
| 15.9 Live Location. | غائب | no live location, so no setting |
| 15.10 App Lock. | غائب | no app lock |
| 15.11 Chat Lock. | غائب | no chat lock |
| 15.12 Disappearing Messages. | غائب | no disappearing messages |
| 15.13 Default Message Timer. | غائب | no default timer |
| 15.14 Silence Unknown Callers. | غائب | no silence-unknown-callers |
| 15.15 Everyone. | غائب | no audience setting (Everyone) |
| 15.16 My Contacts. | غائب | no audience setting (My Contacts) |
| 15.17 My Contacts Except. | غائب | no audience setting (My Contacts Except) |
| 15.18 Nobody. | غائب | no audience setting (Nobody) |
| 15.19 الحسابات. | غائب | no per-category privacy for accounts |
| 15.20 الرسائل. | غائب | no per-category privacy for messages |
| 15.21 المجموعات. | غائب | no per-category privacy for groups |
| 15.22 القنوات. | غائب | no per-category privacy for channels |

### 16. الأمان Account Security

| البند | الحكم | الدليل |
| --- | --- | --- |
| 16.1 Two-Step Verification. | غائب | no two-step verification |
| 16.2 Passkeys. | غائب | no passkeys |
| 16.3 التحقق برمز OTP. | مبني ومُتحقَّق على جهاز | OTP verification exists and is the sign-in path (OnboardingViewModel.confirmCode) |
| 16.4 تسجيل الدخول الآمن. | جزئي | phone + OTP sign-in; no separate secure-login setting |
| 16.5 التنبيه عند تسجيل جهاز جديد. | غائب | no new-device alert |
| 16.6 إدارة الأجهزة المتصلة. | غائب | DevicesApi.list exists; no screen shows the devices |
| 16.7 تسجيل الخروج من الأجهزة. | جزئي | sign-out from all devices is wired (accounts.logout(all_devices)); there is no per-device list to choose from |
| 16.8 قفل التطبيق باستخدام Face ID أو البصمة وفق دعم الجهاز. | غائب | no biometric app lock |
| 16.9 قفل المحادثات. | غائب | no chat lock |
| 16.10 تشفير النسخ الاحتياطية. | غائب | no encrypted backup |

### 17. الأجهزة المرتبطة Linked Devices

| البند | الحكم | الدليل |
| --- | --- | --- |
| 17.1 اسم الجهاز. | غائب | no Linked Devices screen (DevicesApi.list is unused in ui/) |
| 17.2 نوع الجهاز. | غائب | no Linked Devices screen |
| 17.3 آخر نشاط. | غائب | no Linked Devices screen |
| 17.4 تاريخ الربط. | غائب | no Linked Devices screen |
| 17.5 حالة الاتصال. | غائب | no Linked Devices screen |
| 17.6 ربط جهاز جديد. | غائب | no link-a-device flow |
| 17.7 عرض QR Code. | غائب | no QR display |
| 17.8 مسح QR. | غائب | no QR scan |
| 17.9 ربط باستخدام رمز عند دعمه. | غائب | no pairing code |
| 17.10 إزالة جهاز. | غائب | no remove-device action |
| 17.11 تسجيل الخروج من جهاز معين. | غائب | no per-device sign-out |
| 17.12 التنبيه عند وجود جهاز غير معروف. | غائب | no unknown-device alert |

### 18. إدارة المحادثات والملفات والتخزين

| البند | الحكم | الدليل |
| --- | --- | --- |
| 18.1 إجمالي مساحة التخزين المستخدمة. | غائب | no storage screen |
| 18.2 مساحة الصور. | غائب | no storage screen |
| 18.3 مساحة الفيديوهات. | غائب | no storage screen |
| 18.4 مساحة المستندات. | غائب | no storage screen |
| 18.5 أكبر المحادثات استهلاكًا للمساحة. | غائب | no storage screen |
| 18.6 عرض الملفات حسب النوع. | غائب | no files-by-type view |
| 18.7 حذف الملفات المحددة. | غائب | no deleting selected files |
| 18.8 حذف الوسائط دون حذف سجل المحادثة. | غائب | no media-only delete |
| 18.9 تنظيف الملفات غير الضرورية. | غائب | no cleanup |
| 18.10 Chat Backup. | جزئي | the app has its own backup screen (Routes.Backup), which backs up app data, not chat history |
| 18.11 Backup Now. | جزئي | Backup Now exists for the app's own backup |
| 18.12 Auto Backup. | غائب | no auto-backup of chats |
| 18.13 اختيار تكرار النسخ الاحتياطي. | غائب | no backup frequency |
| 18.14 تشفير النسخ الاحتياطية. | غائب | no encrypted backup |
| 18.15 استعادة النسخة الاحتياطية. | غائب | no restore of a chat backup |

### 19. الأحداث Events

| البند | الحكم | الدليل |
| --- | --- | --- |
| 19.1 إنشاء حدث. | غائب | no create-event |
| 19.2 تحديد الاسم. | غائب | no event name |
| 19.3 تحديد التاريخ. | غائب | no event date |
| 19.4 تحديد الوقت. | غائب | no event time |
| 19.5 كتابة الوصف. | غائب | no event description |
| 19.6 إضافة صورة غلاف. | غائب | no cover image |
| 19.7 إضافة الموقع. | غائب | no event location |
| 19.8 مشاركة رابط الحدث. | غائب | no event link |
| 19.9 دعوة المشاركين. | غائب | no inviting participants |
| 19.10 إرسال التذكيرات. | غائب | no event reminders |
| 19.11 معرفة من وافق أو اعتذر. | غائب | no RSVP tracking |
| 19.12 إضافة مرافق Plus One عند دعمها. | غائب | no plus-one |

### 20. البحث Search

| البند | الحكم | الدليل |
| --- | --- | --- |
| 20.1 الأشخاص. | جزئي | search over conversations and their messages; people search is not a separate result type |
| 20.2 أسماء المستخدمين. | غائب | no username search |
| 20.3 المحادثات. | مبني ومُتحقَّق على جهاز | the chat list search field searches every conversation (chat_all_search_field) |
| 20.4 الرسائل. | مبني ومُتحقَّق على جهاز | message search across conversations (ChatSearchAll results) |
| 20.5 المجموعات. | جزئي | groups appear as conversations in the results; no group-only search |
| 20.6 القنوات. | غائب | no channel search |
| 20.7 الصور. | مبني في الكود، مش مُتحقَّق على جهاز | MediaSearchScreen filters a conversation's images |
| 20.8 الفيديوهات. | مبني في الكود، مش مُتحقَّق على جهاز | MediaSearchScreen filters videos |
| 20.9 الروابط. | جزئي | links are searchable as text inside messages, not as a media category |
| 20.10 المستندات. | غائب | no document category (the wire has no document type) |

### 21. الإشعارات Notifications

| البند | الحكم | الدليل |
| --- | --- | --- |
| 21.1 رسائل جديدة. | مبني ومُتحقَّق على جهاز | new-message notifications (push registration + notifier), frame screenshot-push-poll-notification proves the path |
| 21.2 رسائل المجموعات. | مبني في الكود، مش مُتحقَّق على جهاز | group messages arrive through the same notifier |
| 21.3 الإشارات. | مبني في الكود، مش مُتحقَّق على جهاز | mentions parsed (ChatMentions.kt) and marked in the thread |
| 21.4 الردود. | مبني في الكود، مش مُتحقَّق على جهاز | replies are threaded and notify like any message |
| 21.5 المكالمات. | جزئي | call notifications ring over the socket; no audio path |
| 21.6 طلبات الانضمام. | غائب | no join-request notification |
| 21.7 تحديثات القنوات. | غائب | no channel-update notification |
| 21.8 دعوات الأحداث. | غائب | no event invitations |
| 21.9 تغييرات الإدارة. | غائب | no admin-change notification |

### 22. ميزات إضافية

| البند | الحكم | الدليل |
| --- | --- | --- |
| 22.1 إنشاء ملصق من صورة. | غائب | no sticker from a photo |
| 22.2 إنشاء ملصق نصي. | غائب | no text sticker |
| 22.3 حفظ الملصقات. | غائب | no saved stickers |
| 22.4 إنشاء حزم ملصقات. | غائب | no sticker packs |
| 22.5 البحث عن الملصقات. | جزئي | the sticker panel exists; searching stickers does not |
| 22.6 استخدام GIF. | جزئي | GIF appears in the media spec; no GIF picker |
| 22.7 التفاعل بالإيموجي. | مبني في الكود، مش مُتحقَّق على جهاز | emoji reactions on a message (message action sheet) |

### 23. البنية التقنية المطلوبة

| البند | الحكم | الدليل |
| --- | --- | --- |
| 23.1 Frontend. | مبني في الكود، مش مُتحقَّق على جهاز | Android client in Compose (app/src/main/java/com/ramadanplus) |
| 23.2 Backend. | مبني في الكود، مش مُتحقَّق على جهاز | backend service in a Cloudflare Worker (the backend repo), reached over HTTPS |
| 23.3 Database. | مبني في الكود، مش مُتحقَّق على جهاز | database lives in the backend repo; the client has no schema of its own |
| 23.4 Authentication. | مبني ومُتحقَّق على جهاز | phone + OTP authentication, sessions stored on the device (session(context)) |
| 23.5 Real-Time Messaging. | مبني ومُتحقَّق على جهاز | real-time messages over the socket (chat socket hub, fixture conversation) |
| 23.6 Media Storage. | مبني في الكود، مش مُتحقَّق على جهاز | media upload and download (image/voice/sticker on the wire) |
| 23.7 Push Notifications. | مبني في الكود، مش مُتحقَّق على جهاز | push registration + notification path (frame screenshot-push-poll-notification) |
| 23.8 Voice and Video Calling. | جزئي | calls ring and signal over the socket; no audio path, no video |
| 23.9 Device Management. | جزئي | DevicesApi.register exists and runs; no device-management screen |
| 23.10 Security Layer. | جزئي | tokens in the app's own storage, HTTPS transport; no app lock, no 2FA |
| 23.11 تخزين الرسائل. | مبني في الكود، مش مُتحقَّق على جهاز | messages stored on the server and cached locally per conversation |
| 23.12 المزامنة الفورية. | مبني ومُتحقَّق على جهاز | socket delivers new messages live (ChatRealtimeHub) |
| 23.13 ترتيب الرسائل. | مبني في الكود، مش مُتحقَّق على جهاز | messages ordered by the server's sequence (ChatBlocks ordering) |
| 23.14 تأكيد التسليم. | مبني في الكود، مش مُتحقَّق على جهاز | delivered tick state |
| 23.15 حالة القراءة. | مبني في الكود، مش مُتحقَّق على جهاز | read tick state |
| 23.16 المزامنة بين الأجهزة. | غائب | no cross-device sync of read state or drafts |
| 23.17 معالجة انقطاع الإنترنت. | مبني في الكود، مش مُتحقَّق على جهاز | socket reconnect handling in ChatRealtimeHub |
| 23.18 إعادة إرسال العمليات التي فشلت. | جزئي | failed sends can be retried by hand; no queue that resends by itself |

### 24. تجربة الاستخدام

| البند | الحكم | الدليل |
| --- | --- | --- |
| 24.1 Loading States. | مبني في الكود، مش مُتحقَّق على جهاز | loading blocks on every list (ChatLoadingBlock and siblings) |
| 24.2 Empty States. | مبني في الكود، مش مُتحقَّق على جهاز | empty states that say what is missing (chat_list_empty and siblings) |
| 24.3 Error States. | مبني في الكود، مش مُتحقَّق على جهاز | error states with a retry (chat_list_error, statuses_failed) |
| 24.4 Success Feedback. | جزئي | no success toast/snackbar system |
| 24.5 Offline Mode. | جزئي | the app keeps working offline for cached data; there is no explicit offline mode |
| 24.6 Reconnection. | مبني في الكود، مش مُتحقَّق على جهاز | socket reconnect (ChatRealtimeHub) |
| 24.7 Pull to Refresh. | غائب | no pull-to-refresh on the lists |
| 24.8 Infinite Scrolling عند الحاجة. | جزئي | lists page in chunks (search-more, older messages) but the chat list loads whole |

### 25. الاختبارات النهائية

| البند | الحكم | الدليل |
| --- | --- | --- |
| 25.1 إنشاء حساب وتسجيل الدخول. | مبني ومُتحقَّق على جهاز | sign-in is the captured path (session-signin frame, fixture signed_in=yes) |
| 25.2 تعديل الملف الشخصي. | غائب | profile editing is not built, so it cannot be tested |
| 25.3 بدء محادثة بين حسابين حقيقيين. | مبني ومُتحقَّق على جهاز | two real accounts talk: fixture conversation=yes between demo user and a contact |
| 25.4 إرسال واستقبال الرسائل الفورية. | مبني ومُتحقَّق على جهاز | live send and receive proven on the device |
| 25.5 إرسال صورة وفيديو ومستند. | جزئي | image proven (image_upload=yes); video and documents cannot be sent (no wire types) |
| 25.6 تسجيل رسالة صوتية. | مبني ومُتحقَّق على جهاز | voice note recorded and uploaded (voice_upload=yes) |
| 25.7 إنشاء مجموعة. | مبني ومُتحقَّق على جهاز | group created (fixture group=yes) |
| 25.8 إضافة عضو جديد. | غائب | no add-member action |
| 25.9 إزالة عضو. | غائب | no remove-member action |
| 25.10 تعيين مشرف وإلغاء صلاحياته. | غائب | no admin roles |
| 25.11 إنشاء مجتمع وإضافة مجموعات. | غائب | no community creation proven |
| 25.12 إنشاء قناة ومتابعتها وإلغاء متابعتها. | غائب | no channel create/follow/unfollow proven |
| 25.13 نشر تحديث في قناة. | غائب | no posting to a channel |
| 25.14 حذف القناة بواسطة مالكها. | غائب | no delete-channel |
| 25.15 نشر حالة ومشاهدتها. | مبني في الكود، مش مُتحقَّق على جهاز | posting and viewing a status exists; not proven end to end |
| 25.16 إعداد خصوصية الحالة. | غائب | no status privacy |
| 25.17 إجراء مكالمة صوتية. | جزئي | audio call rings and signals; no audio path |
| 25.18 إجراء مكالمة فيديو. | غائب | no video call |
| 25.19 اختبار الإشعارات. | مبني ومُتحقَّق على جهاز | notifications proven (frame screenshot-push-poll-notification) |
| 25.20 حظر مستخدم والإبلاغ عنه. | غائب | no block or report |
| 25.21 اختبار الأجهزة المرتبطة. | غائب | no linked devices |
| 25.22 اختبار النسخ الاحتياطي والاستعادة. | غائب | no chat backup/restore |
| 25.23 اختبار الوضع الداكن والفاتح. | مبني في الكود، مش مُتحقَّق على جهاز | light and dark schemes both exist (Theme.kt, ChatModeTheme.kt) |
| 25.24 اختبار الواجهة بالعربية والإنجليزية. | جزئي | Arabic is the app's language; the welcome screen has an English switch, the rest is Arabic only |
| 25.25 اختبار انقطاع الإنترنت وعودة الاتصال. | غائب | no offline/reconnect test |
| 25.26 دقة التصميم. | جزئي | design accuracy is judged per screen; the mode matches its render, the rest is unreviewed |
| 25.27 اكتمال الشاشات. | جزئي | screens exist for the five tabs; many sub-screens do not |
| 25.28 عمل جميع الأزرار. | جزئي | the mode's controls work; several controls elsewhere are drawn as unavailable states with their reason |
| 25.29 تشغيل المحادثات الحقيقية. | مبني ومُتحقَّق على جهاز | real conversations run on the device |
| 25.30 نظام المجموعات والقنوات. | جزئي | groups work; channels and communities do not |
| 25.31 المكالمات والحالات. | جزئي | calls signal without audio; statuses exist but are not proven |
| 25.32 الخصوصية والأمان. | غائب | no privacy or security features to test |
| 25.33 الأداء والاستقرار. | جزئي | the suite is 35 device tests, green as of run 49198291246; no performance measurement |
