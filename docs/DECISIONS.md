# Decisions

The choices that shaped the app, and the reasoning behind them. Newest reasoning is not necessarily the newest decision; each entry says what it settles.

## Recitation audio comes from two sources, and one of them publishes no terms

Recitations are served from `cdn.islamic.network`, whose terms were read and allow personal and educational use, and from `everyayah.com`. That second site publishes no terms of use at all: no terms page, and the licence link its own timing files point to returns 404.

The reciters that exist only on `everyayah.com` are in the catalogue. This is a recorded risk, not a licence, and it must not be described as one. If the app is ever sold, or carries ads, or takes donations, the audio layer is revisited first, starting with those reciters.

## The audio file's location is fixed, not looked up

The recitations that publish word timings used to have their ayah file resolved by asking `api.quran.com` on every ayah. That put a network round trip in front of every tap and made playback depend on an endpoint that could move. The location turned out to be fixed: a per-recitation folder plus the surah and ayah zero-padded to three digits each, checked against three ayahs for all twelve recitations and fetched directly.

Those folders now live in `TIMING_AUDIO_BASE` and are resolved locally, so playback never waits on that endpoint and a timing outage cannot swap in a different recording than the timings belong to. The API is still called for one thing: the word segments themselves, which are per-ayah data that cannot reasonably be bundled. When that call fails, the same recording plays with the whole ayah highlighted instead of the current word.

## The printed mushaf page is a second renderer, not a rewrite

The page view is built on Tanzil's 604-page division, which needs no account and works offline. The printed 15-line layout is a separate renderer over the same text, with the King Fahd Complex font, so a page that has not been fetched yet still has the plain text to fall back to.

## Prayer angles are the Egyptian authority's own pair

The calculation library's Egypt preset uses 20 and 18 degrees. The Egyptian General Authority uses 19.5 and 17.5, and the app uses those. The difference is a couple of minutes at Fajr and Isha, which is the difference people notice.

## No adhan recording is bundled

Every candidate recording belongs to a broadcaster or a muezzin's estate. Rather than ship one on an unclear basis, the adhan notification uses the phone's own alarm sound and the screen says in Arabic that no recording is bundled. A file the person supplies from their own phone can be used instead.

## Tomorrow's times are a calendar day, not 24 hours

Reaching tomorrow by adding 24 hours is wrong on Egypt's two daylight-saving days. It is `Calendar.add(DAY_OF_MONTH, 1)`.

## Points levels come from the backend's table

The first version stepped a level every 500 points, which disagreed with the server: at 400 points the app said level 1 where the server says 3. Two screens telling one person different levels reads as the app lying. The app now uses the threshold table the backend publishes, and the local engine exists only to show an immediate number.

## Offline first

The Quran text is bundled, prayer times are computed on the device, and adhkar and deeds are stored locally. What needs the network is streamed: recitation audio and the assistant. Everything that can work offline does.

## Tokens are redacted at the type level

`Tokens.toString()` prints `<redacted>` for both tokens, so an accidental interpolation into a log line or a crash report cannot leak a live session. Tokens are never written to a file and never put in an error.

## A session is not idempotent per device

Signing in anonymously on the same device twice does not return the same account. Session startup therefore stores the refresh token and restores it rather than signing in again on every launch.
