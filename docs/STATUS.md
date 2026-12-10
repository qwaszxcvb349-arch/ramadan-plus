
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
- Still missing for the three modes: the mode chooser screen, the khatma flow and a way in to the page view from the UI, the kids mode, and the foreground service plus media session with the sleep timer and shuffle for audio-only.
