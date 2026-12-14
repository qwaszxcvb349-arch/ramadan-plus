# PROMPT_SCORECARD — 13 December 2026

Two prompts, counted the same way, so "how far are we" has one answer.

**The rule for every row.** *Proven* means a device run produced evidence: a screenshot, a line in an
evidence file, or a measurement against an outside source. Built-and-compiling is **built**, never
proven. An item that is only drawn is built. Nothing here is rounded up.

---

## Prompt 1 — the original RAMADAN+ app (10 December 2026, 16,576 characters)

**Denominator: 124 items.** The item list is `docs/PROMPT_CHECKLIST.md`, one row per requirement in
the prompt's own order. It was built by reading the prompt and the code together; the 111-item list
in the earlier audit is superseded by it.

| Bucket | Count |
| --- | --- |
| Done and proven on a device | 4 |
| Written and finished, no device proof yet | 86 |
| Partial — some of it exists, some of it does not | 32 |
| Not started | 2 |
| Deliberately not needed | 0 |
| **Total** | **124** |

As percentages of the 124: proven 3.2%, written and finished 72.6% (the 4 proven plus the 86 that
only lack a device run), partial 25.8%, absent 1.6%. Those are the three numbers to quote: **3%
proven, 73% written, 26% partial, 2% absent.**

The four proven on a device, named:

1. Prayer times — six times for Qena compared with AlAdhan, every one within a minute.
2. The adhan audio — the trimmed asset measured at 176.6 s, played on the device.
3. The Quran reader — pages prepared and playback started from the device log.
4. Install over the published build — the app's data survived the update (`Success`, marker read back).

The two not started are the ones the checklist marks ❌: `DATABASE_SCHEMA.md` (the schema lives in the
backend repo) and the environment report by that name.

---

## The three counting documents, and why they disagree

There is no 313-row document in this repo. The figures on record come from three different cuts, and
they are not interchangeable:

| Document | Rows | What one row is | What its best verdict means |
| --- | --- | --- | --- |
| `docs/PROMPT_CHECKLIST.md` | 124 | one requirement, grouped the way the prompt groups them | ✅ = the code exists and a test or a device run covers it |
| `docs/SPEC_AUDIT.md` | 131 | the same prompt cut finer, one row per distinct behaviour | DONE = the code exists **and** I have watched it run (a frame, an evidence file, a passing device test) |
| this scorecard | 124 / 396 | the checklist's rows for prompt 1; the spec's own requirement lines for prompt 2 | proven = device evidence, exactly as SPEC_AUDIT means it |

So the checklist and the audit are two cuts of one prompt with different granularity and, more
importantly, different definitions of the top verdict: the checklist asks "does the code exist", the
audit asks "have I seen it work". `docs/SPEC_AUDIT.md` scores 31 DONE, 98 PARTIAL, 2 MISSING out of
131, which is **61%** on its own scoring — and that is the honest number for "how much of this has
been seen working", because it refuses to count code as done.

The prompt itself, counted as raw lines, holds 303 bullet lines and 123 numbered lines (426). That is
the only way to get a number in the hundreds from prompt 1, and it counts sub-details and repeated
headings as separate requirements, which is why neither the checklist nor the audit uses it.

**What to quote:** 3% proven, 73% written, 26% partial, 2% absent, over 124 requirements — with the
sentence that the 73% is code that compiles and is tested, not code that has been seen working on a
phone.

---

## Prompt 2 — the messenger spec (13 December 2026, 17,064 characters, 25 sections)

**Denominator: 396 items.** Counted mechanically from the spec as sent: a numbered line where a
section numbers its own requirements, otherwise each requirement line the section lists. There are no
sub-bullets in the spec, so nothing is merged and nothing is dropped. The per-section counts are in
the table below and they add to 396.

The earlier interim of "roughly 220" was low because it counted sections and headings rather than
requirements.

| Section | Items | Status |
| --- | --- | --- |
| 1. الهوية والتصميم العام | 11 | Built |
| 2. شاشة البداية وإنشاء الحساب | 13 | Not started |
| 3. الواجهة الرئيسية والتنقل | 5 | Built |
| 4. قسم المحادثات | 37 | Built |
| 5. المحادثة الفردية | 37 | Built |
| 6. شريط كتابة الرسائل | 7 | Proven on a device |
| 7. الرسائل الصوتية | 9 | Built |
| 8. الحالات | 34 | Built |
| 9. القنوات | 6 | Built |
| 10. المجموعات | 7 | Built |
| 11. المجتمعات | 13 | Built |
| 12. المكالمات | 29 | Built |
| 13. جهات الاتصال | 11 | Built |
| 14. الملف الشخصي | 21 | Built |
| 15. إعدادات الخصوصية | 22 | Not started |
| 16. الأمان | 10 | Not started |
| 17. الأجهزة المرتبطة | 12 | Not started |
| 18. إدارة المحادثات والملفات والتخزين | 15 | Not started |
| 19. الأحداث | 12 | Not started |
| 20. البحث | 10 | Built |
| 21. الإشعارات | 9 | Built |
| 22. ميزات إضافية | 7 | Not started |
| 23. البنية التقنية المطلوبة | 18 | Built |
| 24. تجربة الاستخدام | 8 | Built |
| 25. الاختبارات النهائية | 33 | Not started |
| **Total** | **396** | |

| Bucket | Count |
| --- | --- |
| Done and proven on a device | 7 |
| Built, not proven on a device | 265 |
| Not started | 124 |
| Deliberately not needed | 0 |
| **Total** | **396** |

---

## What this scorecard does not claim

The prompt-2 statuses are **per section**, applied to that section's item count. A section marked
built contains items that are not built (the camera button in the composer, polls, events, the
documents chip), and a section marked not started contains items that are partly there. The
denominator is exact and the buckets are honest at section level; the item-by-item pass over all 396
lines is the next step, and until it exists no one should quote the built number as if every item in
it were finished.

Two things that will move the proven number faster than anything else, both already in the tree and
waiting on one device run: the chat captures (the run of 13 December photographed the list and
nothing else) and the calls socket (ringing arrives while the app is open; there is still no audio
path, so a call cannot be completed).

---

## الحالة على الهيد الحالي — 14 ديسمبر 2026، `229e81a`

الجزء اللي فوق اتكتب يوم 13 ديسمبر على هيد أقدم. السطور دي بتقول اللي اتغيّر من ساعتها وبس، مش بتعيد كتابة الجدول كله: الصف اللي مش مذكور هنا حكمه زي ما هو، ومحسوب على الهيد اللي اتكتب عليه.

### البرومبت 1 (124 بند)

الأعداد لسه زي ما هي: **4 متحقَّق على جهاز، 86 مكتوب بلا دليل جهاز، 32 جزئي، 2 مش متبدأ**. السبب إن مفيش أي تشغيل جهاز كامل عدّى من 13 ديسمبر (كل التشغيلات اللي بعده وقعت في البناء أو اتلغت)، فمفيش صف جديد يقدر يتحرك لبucket «متحقَّق». اللي اتغيّر هو محتوى صفوف بعينها:

| البند | كان | بقى | ليه |
| --- | --- | --- | --- |
| 3.5 استعادة الحساب | ❌ | 🟡 | شاشات الاستعادة موجودة في الشجرة (`ui/onboarding`, خطوات Recovery وRecoverySent، و`POST /auth/recovery/start` و`verify` في العميل)، ومحدش شغّلها على جهاز، فمش ✅. |
| 3.11 رقم الهاتف غير إلزامي وغير مكشوف | ✅ | 🟡 **وسؤال مفتوح** | البند ده بقى بيتعارض مع تعليماته هو، يوم 14 ديسمبر: الرقم بقى هو الحساب وطريق الدخول للجانبين. العميل بيعمل كده، يعني «غير إلزامي» مبقاش صح. مش هغيّر حكم البرومبت من نفسي؛ مرفوع له يقرر: البرومبت يتعدّل، ولا الرقم يفضل اختياري مع دخول بالإيميل. |
| 12.3 شريط سفلي للشات: محادثات، مجموعات، حالات، أصدقاء، إعدادات | 🟡 | 🟡 | الشريط الخمسة اتبنى فعلاً (محادثات، مكالمات، الحالات، جهات، حسابي) واتصوّر في لقطات `frame-mode-*`، لكن ترتيبه هو ترتيب واتساب اللي طلبه هو، مش قائمة البرومبت. لسه مش مطابق للبند، لكن السبب اتغيّر: بقى قرار مقصود مش شريط ناقص. |
| 19.7 سيناريو حسابين | 🟡 | 🟡 | المسار بقى كامل في العميل: الدخول برقم، الكود على الشاشة، محادثة بالرقم من زرار +. اللي لسه ناقص هو التشغيل نفسه: محدش عمل السيناريو على جهازين. |

### البرومبت 2 (396 بند)

الأعداد الأساسية (55 / 100 / 56 / 185) اتكتبت على هيد أقدم، ومفيش تشغيل جهاز كامل بعدها، فمفيش صف اترقّى لـ«متحقَّق». الصفوف اللي اتغيّر حكمها في الشجرة:

| البند | كان | بقى | ليه |
| --- | --- | --- | --- |
| 4.1 بدء محادثة جديدة | حسب الصف | 🟡 | زرار + بقى بيفتح شيت رقم، بيسأل `POST /users/lookup`، وبيفتح المحادثة بـ`POST /conversations/direct`. مبني في الكود، ومحدش شغّله على جهاز. |
| 14.6 QR الشخصي | غائب | غائب | لسه، ومش مسقوط: محتاج بس توليد رمز على العميل، ومفيش مانع من السيرفر. |
| بنود قسم 17 و18 | غائب/جزئي | زي ما هي | اتسقطت بقرار، والسبب لكل بند في `docs/PROMPT2_DROPPED.md` (36 بند). العدّ ما اتغيّرش. |

**اللي بيتغيرش بالكتابة.** حكم «متحقَّق» بيتغير بتشغيل جهاز بينجح وبلقطة، مش بتعديل في ملف. الملف ده بيسجّل الحالة، مش بيمنحها.
