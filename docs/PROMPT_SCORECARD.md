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
| Built, not proven on a device | 118 |
| Not started | 2 |
| Deliberately not needed | 0 |
| **Total** | **124** |

The four proven on a device, named:

1. Prayer times — six times for Qena compared with AlAdhan, every one within a minute.
2. The adhan audio — the trimmed asset measured at 176.6 s, played on the device.
3. The Quran reader — pages prepared and playback started from the device log.
4. Install over the published build — the app's data survived the update (`Success`, marker read back).

The two not started are the ones the checklist marks ❌: `DATABASE_SCHEMA.md` (the schema lives in the
backend repo) and the environment report by that name.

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
