# Decisions

## 2026-12-10 - Ship reciters whose audio source publishes no terms

everyayah.com publishes no terms of use: no terms page, and the licence link its own timing files
point to returns 404. The product owner was told this plainly and explicitly approved including
the reciters that exist only on everyayah in the reciter picker, alongside the reciters served by
cdn.islamic.network, whose terms were read and allow personal and educational use.

This is not a licence and must not be described as one. It is the owner's decision, taken with the
facts in front of him. Consequence to carry forward: if RAMADAN+ ever becomes commercial, the
whole audio layer is revisited - everyayah reciters first, because they publish nothing at all.

Note, added 2026-12-10: the Quran Foundation developer terms were re-read and now allow paid apps,
subscriptions, advertising and donations, with conditions (see docs/CREDITS.md). The earlier
statement in this file that their word timings are "non-commercial only" is out of date. What
remains the owner's to decide is whether to run a Developer Console account, add the in-app credit
line, and publish the privacy policy and terms of use that those terms require.
## 2026-12-10 - The audio file's location is bundled, not looked up

The twelve recitations that publish word timings had their ayah file resolved by asking
`api.quran.com/api/v4` for it on every ayah. The current Quran Foundation documentation points new
applications at a different host that requires a client id and access token, so that endpoint is a
dependency that could disappear under us, and it also put a network round trip in front of every
tap.

The location turned out to be fixed: a per-recitation folder plus the surah and ayah zero-padded to
three digits each. All twelve were checked on 2026-12-10 against three ayahs (1:1, 2:255, 114:6),
and six of the resulting files were fetched directly and returned `audio/mpeg` with a 200. The
folders now live in `TIMING_AUDIO_BASE` and are resolved locally, so playback never waits on that
endpoint and a timing outage cannot swap in a different recording than the timings belong to.

The API is still called for one thing only: the word segments themselves. Those are per-ayah data
(6236 ayahs across twelve recitations) that cannot reasonably be bundled, and when the call fails
the same recording plays with the whole ayah highlighted instead of the current word.

## The printed mushaf page is a second renderer, not a rewrite

Decided 2026-12-10, after the Quran Foundation developer account went through. The page view is
built once on Tanzil's 604-page division, which needs no account and works offline. If the printed
layout is added, it becomes a second renderer behind that same page view, drawing their per-word
line breaks and fonts, and Tanzil stays the offline path underneath it. The page view is never
rewritten around the printed layout, so losing the account can never take the page view away.

## 2026-12-10 Printed mushaf page: source, terms, font

Source: GET https://api.quran.com/api/v4/verses/by_page/{page}?mushaf=5&words=true&word_fields=text_qpc_hafs,line_number,page_number. No credentials needed (HTTP 200 checked 2026-12-10). Gives the 15 printed Madani lines per page in Unicode.

Terms (https://api-docs.quran.com/legal/developer-terms/, updated 2026-11-20):
- Free to use; content shown only inside the app, not redistributed. The terms do not say whether the unauthenticated endpoint is covered; it is the same API, so we treat the terms as applying and comply with them. This is a reading, not a written confirmation.
- Content may be cached at most 1 week (Content Sync excepted). So: one request per page opened, cache each page for no more than 7 days, never bulk-prefetch the 604 pages, never ship a bundle of the page JSON.
- Do not exceed published rate limits; do not scrape.
- Fonts and Mushaf images may be cached or bundled if the developer keeps an active Developer Console account (we have one: qwaszxcvb349@gmail.com) and credits Quran Foundation in the app, only as part of the app.
- Required: a visible credit to Quran Foundation in About.
Offline: falls back to the Tanzil running-text view, no error.

Font: the Quran Foundation terms above allow bundling font files obtained from their documented URLs. The primary KFGQPC licence page (http://dm.qurancomplex.gov.sa/copyright-2/) was unreachable on 2026-12-10 (crawl timeout, and a direct request timed out), so it is NOT read. No KFGQPC font is bundled until it is read. The prototype uses the font already bundled.

### Font licence read (2026-12-10 21:15)
Read from the font file itself, not a mirror: UthmanicHafs1Ver18.ttf from https://verses.quran.foundation/fonts/quran/hafs/uthmanic_hafs/UthmanicHafs1Ver18.ttf, name table IDs 0 and 13. It grants, free of cost, the right to use, copy and distribute the font, on condition it is not sold, modified, altered, translated, reverse engineered, decompiled, disassembled or reproduced. We ship the bytes unmodified (no subsetting, no conversion) as an asset, the app is free, and the licence text sits beside it (core/quran/src/main/assets/fonts/UthmanicHafs-LICENSE.txt) and in About. The Quran Foundation terms separately allow bundling their fonts while we keep a Developer Console account and credit them. The primary web page dm.qurancomplex.gov.sa/copyright-2 stays unreachable; the embedded licence is the one that travels with the font. Reading of "Reproduced" as not covering unmodified redistribution in a free app is my reading; flagged for the user.

## 2026-12-11 Levels: one table, in one place

The points engine follows the backend's published threshold table
(`[0,100,300,600,1000,1500,2200,3000,4000,5200,6600,8200,10000]`, thirteen levels). The first
version stepped a level every 500 points, which disagreed with the server at 400 points (app 1,
server 3) and at 1000 (app 3, server 5).

The worship loop was written before the table landed and threaded a `levelStep` through its
controller and screen state. That parameter and the state field are gone; the level, the points
into the level and the points to the next one all come from the engine. Two worship tests asserted
the old step's answer (750 points -> level 2, a 200-point khatma -> level 1) and now assert the
table's (level 4 and level 2).

At the top of the table there is no next level. The deeds screen and the home card both say "أعلى
مستوى" rather than "zero points to the next level", which would promise a level that does not exist.

## 2026-12-11 The home card and the tab it links to read the same stores

Home arrived as a screen over four interfaces with three of them returning null, so it would have
shown three "not connected" blocks. The prayer, points and deed sources now read the stores the
tabs read: the city is resolved by the same `resolveCity` call the prayer screen makes, the times
by the same `PrayerDay.scheduleFor`, and the points and deed through the worship loop's own
controller over its own store. The next-prayer card skips sunrise, matching the adhan alarm, so a
card that named sunrise would not sit beside an alarm that stays quiet until Fajr.

Two wording questions this raises, both for the owner and neither settled here:

- The home deed card reads "اليوم N من 30" where N is the position in the 30-deed plan. Outside
  Ramadan that is a plan position, not a day of Ramadan; the deeds screen avoids the claim by
  showing the weekday and the date instead. The plan position is what the data holds.
- The 45-deed catalogue is a first draft written to the size the plan needs and needs the owner's
  reading before it ships (already noted in DeedCatalogueTest).

## 2026-12-11 The adhan label, and what it is really saying (OPEN, for the owner)
The prayer screen says "الأذان: مفعل" and, a line below, that no adhan recording is bundled and the
notification uses the phone's alarm sound. Both sentences are true, and together they read as
"enabled and playing an adhan" when the behaviour is "enabled and playing an alarm".

The behaviour is not changing: nothing is bundled because no recording with a licence we can rely
on has been found, and the notification uses the phone's own sound. What is open is the label, and
it belongs on the same list as the audio question itself so the owner meets both at once rather
than being surprised on the first Fajr. If a CC0 file or a commissioned recording lands, the label
becomes true without further work.
