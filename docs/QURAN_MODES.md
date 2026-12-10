# The Quran section: three modes

Recorded 2026-12-10 from the product owner, through the main agent. This supersedes the
single-screen plan: the Quran tab is not one reader, it is three modes.

## The three modes

1. **وضع القراءة** - reading only. Continuous text, no audio at all. The khatma flow: he picks
   what he wants to read the way any Quran app works.
2. **وضع الأطفال** - audio and image together, for children. Repetition and everything a child
   needs, including repeat-after-me recitation. Husary Muallim is the obvious fit and is one of the
   twelve recitations that publish word timings.
3. **وضع الصوت فقط** - audio only, for playing at home or at work. Needs ayah repeat, shuffle
   playback, and a sleep timer with presets of 5, 10, 15, 25, 30 and 35 minutes that he can set
   freely.

## Entry flow

He enters the Quran section, picks the reciter first, then picks the visual he wants, then chooses
audio only or audio and image.

Resolved by the main agent on 2026-12-10: the first screen of the Quran tab offers the three modes.
Choosing either audio mode then asks for the reciter and then the visual, in that order. Reading
mode has no reciter and no audio, so it skips both. That is the only reading of his flow that is
consistent with three modes being chosen first.

Still open, and nobody is building on it until it comes back: **what "الصورة" means** - the page or
layout style he reads in, or the reciter's own picture. If it is a page layout, children's mode
depends on the mushaf work; if it is a picture, it does not.

## What audio-only has to get right

Named here because these are the places Quran apps cut corners:

- The sleep timer stops playback. It does not mute it.
- It survives the screen turning off: a foreground service with a media session.
- It is controllable from the notification.
- Shuffle stays inside the current selection, and the screen says what is being shuffled. A Quran
  app that jumps between unrelated ayahs with no explanation reads as broken.

## Reciter count

He said 42 reciters; the catalogue has 44, all verified on 2026-12-10. No action: the number he
remembers is not a reason to drop verified entries.
