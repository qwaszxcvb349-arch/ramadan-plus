# STATUS

Where the app stands, and what is left. This describes `main`.

## Done and tested

- **Prayer times:** offline calculation with the Egyptian General Authority angles, 27 governorate capitals, a city from the coarse position, Hijri date, iqama offsets, countdown. Checked against published civil times for Cairo, Alexandria and Makkah.
- **Adhan:** one exact alarm chained from a receiver, rebuilt on boot and on every app start, inexact fallback when the system refuses exact alarms, a per-prayer choice of ring, silent notification or off.
- **Quran:** bundled text, the 604-page division, 30 juz', a printed-Mushaf page view in the King Fahd Complex font, ayah medallions, word-level following where timings exist, three modes (reading, kids with repeat-after-me, audio only), 45 reciters, sleep timer, shuffle, khatma progress.
- **Adhkar:** morning and evening, with a counter and the source on each.
- **Deeds and points:** 45 daily deeds, the Fajr record, levels and badges in a module of its own.
- **Design:** navy and gold for light and dark, Arabic type scale, player bar, ornaments.
- **Data layer:** eight backend interfaces, the HTTP implementation, an in-memory implementation of the same contract, a token store, and the wire format covered against bodies captured from the deployed service.
- **CI:** debug APK, unit tests in every module, an emulator running the instrumented tests, screenshots uploaded.

## Left to do

- **Merge `nav/screens` into `main`.** That branch adds accounts, friends, groups, chat, gifts, statuses, calls and a WhatsApp-styled mode, and it carries most of the current test suite. Until it lands, `main` is behind the preview APKs.
- **Adhan recording.** No audio is bundled. The recordings that would be used need a licence checked first, the way the font was.
- **Release build.** The preview APKs are debug-signed. A release keystore and a signing setup come before any store listing.
- **Real-device pass** on notifications and the adhan firing with the phone locked.

## Known limitations

- Without exact-alarm permission the adhan can land a few minutes off, and the screen says so rather than pretending.
- The printed page is cached per week; a page that has never been fetched falls back to plain text until it can be downloaded.
- The assistant needs the backend to answer. Without it the screen says there is no server and does not invent an answer.
- Some recitation audio comes from a source that publishes no terms of use. That is recorded in `docs/DECISIONS.md` and has to be settled before the app is sold.

## Recent changes

- Egyptian prayer angles set to 19.5 and 17.5, which is the authority's own pair, not the library preset.
- Reciter catalogue rebuilt around sources whose terms and audio files were checked one by one.
- Printed-page renderer: whole 48sp lines, no half line at the bottom, one highlight band behind a run instead of a box per word.
- Prayer times no longer reach tomorrow by adding 24 hours, which was wrong on Egypt's two daylight-saving days.
- Points levels follow the backend's threshold table instead of a 500-point step.
