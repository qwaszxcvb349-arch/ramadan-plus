# RAMADAN+ | رمضان بلس

An Arabic-first Ramadan companion for Android: a Quran reader with three modes, offline prayer times and adhan, adhkar with counters, 45 daily deeds, and a points and badges engine. The whole interface is RTL Arabic.

| Quran reader | Prayer times |
|---|---|
| ![Quran reader](docs/screenshots/quran-reader.png) | ![Prayer times](docs/screenshots/prayer-times.png) |

## What works today

**Prayer times and adhan.** Calculated on the device with the Egyptian General Authority angles, so they work with no network at all. 27 governorate capitals, a city taken from the phone's coarse position when permission is granted, a Hijri date, per-prayer iqama offsets, and a live countdown to the next prayer. The adhan is one exact `AlarmManager` alarm chained from a receiver and rebuilt on boot and on every app start, with an inexact fallback when the system refuses exact alarms. Each prayer can ring, notify silently, or stay off. Sunrise is computed but never rings. No adhan recording is bundled; see Licensing.

**Quran.** The full text is bundled and reads offline on Tanzil's 604-page division. A printed-Mushaf page view renders the page in the King Fahd Complex Uthmanic Hafs font with ayah medallions, and follows the recitation word by word for the recitations that publish timings. Three modes: reading, kids (repeat-after-me, holding quiet for as long as the ayah took), and audio only with a foreground media service, a media session, a sleep timer and shuffle. 45 reciters with country and search by Arabic name. Khatma progress across 604 pages and 30 juz'.

**Adhkar and deeds.** Morning and evening adhkar with a counter on each and the source attached. 45 daily deeds, a Fajr record, and a points engine with levels and badges that lives in its own Kotlin module with its own tests.

**Backend client.** The app talks to a Cloudflare Worker that is deployed and answering. The accounts, friends, groups, chat, gifts, points and assistant clients are written against that API, and their wire format is tested against response bodies captured from the deployed service. On this branch the assistant screen is the one screen that uses it; the social screens are on a working branch, see below.

## Branch status

`main` is the line these docs describe. The preview APKs linked in the releases are built from `nav/screens`, which is ahead of `main`: it adds accounts, friends, groups, chat, gifts, statuses, calls and a WhatsApp-styled mode, and it carries 1,379 tests to this branch's 408 (counted 14 December 2026). The two lines need merging. If you are reading the code to judge it, read `main` for the Quran, prayer, adhan, adhkar, deeds and points work, which is complete and tested here.

## What is not done

- The social screens (accounts, friends, groups, chat, gifts) are not on `main` yet.
- No adhan recording is bundled, because the recordings that would be used need a licence (see below).
- Preview APKs are debug-signed; there is no release keystore.

## Stack

Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01) with Material 3, AGP 8.7.3, Gradle 8.13, JDK 17, `minSdk 24`, `compileSdk 35`. Coroutines and `StateFlow` for state, `AlarmManager` plus a `BOOT_COMPLETED` receiver for the adhan, a foreground `mediaPlayback` service with a media session for recitation, `HttpURLConnection` for the backend client.

## Modules

| Module | What is in it |
|---|---|
| `:app` | Activity, navigation, every screen, the data layer, the adhan engine, playback |
| `:core:design` | Navy and gold theme for light and dark, Arabic type scale, player bar, ornaments |
| `:core:model` | The top destinations and app info |
| `:core:prayer` | Offline prayer time calculation and the calculation conventions |
| `:core:quran` | Quran text, the 604-page division, juz' starts, the printed-page parser |
| `:core:points` | Points table, levels, Fajr badges, the deed plan |
| `:core:recitation` | Reciter catalogue and the timing and audio sources |

The pure logic (prayer calculation, points, Quran pagination) has no Android dependency, so it is tested on the JVM.

## Tests and CI

408 tests across 61 files on `main`: 391 JVM unit tests and 17 instrumented Compose tests that click through the app on an emulator.

Prayer times are asserted against published civil times for Cairo, Alexandria and Makkah within two minutes. The page division is checked for page count and boundaries, the points engine for its level thresholds and duplicate awards, and the JSON layer against bodies captured from the live service.

`.github/workflows/ci.yml` runs on every push: it builds the debug APK, runs the unit tests in every module, boots an Android emulator, runs the instrumented tests and uploads screenshots.

## Build and run

Requirements: JDK 17, Android SDK platform 35 and build-tools 35.0.0.

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew :app:assembleDebug              # APK at app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest          # unit tests
./gradlew :app:connectedDebugAndroidTest  # instrumented tests, needs a device or emulator
```

To install: copy the debug APK to the phone, allow installing unknown apps for the browser when Android asks, and open it. It installs over an earlier debug build.

## How this was built

This is visible in the commit history, so it is worth saying plainly. The project was built with heavy AI assistance. I wrote the specification, made the product and design decisions, and reviewed each build; an AI agent wrote most of the code to that specification. I can explain the design of every feature here and why the code is shaped the way it is. I am not going to claim I typed it line by line.

## Licensing notes

- **Quran text:** Tanzil, bundled unmodified.
- **Font:** KFGQPC Uthmanic Hafs, free to use, copy and distribute, not to be sold or modified. Bundled unmodified with its licence file beside it.
- **Recitations:** served from `cdn.islamic.network`, whose terms allow personal and educational use, and from `everyayah.com`, which publishes no terms of use. If this ever ships commercially, the audio layer needs a licensing pass first.

## Docs

- `docs/ARCHITECTURE.md`: how the code is put together.
- `docs/USER_GUIDE_AR.md`: a guide to the app in Arabic.
- `docs/DECISIONS.md`: the decisions that shaped it, and why.
- `docs/STATUS.md`: what is done and what is left.
