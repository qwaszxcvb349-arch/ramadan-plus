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

**What "الصورة" means**, settled by him on 2026-12-10 at 16:00 through the main agent: the written
mushaf page, in full, with the reciter playing and the recited ayah marked yellow and advancing. Not
a picture of the reciter. The page view is built once and the modes differ only in what is switched
on around it.

## Repeat and continuous play

Settled by the main agent on 2026-12-10 at 17:17: **repeat N means that ayah N times, then the next
ayah.** It is not a loop that holds one ayah forever, and the counter in the reader shows N. The
shuffle and repeat controls of the audio-only mode are a separate control for that mode, not this
one.

When an ayah finishes and its repeats are done, the recitation moves to the next ayah on its own,
and stops cleanly at the end of the surah rather than rolling into the next surah. Advancing does
not switch the text follow back on: a hand scroll holds until he taps an ayah or presses play.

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
