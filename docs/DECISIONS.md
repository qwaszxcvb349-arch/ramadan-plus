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
