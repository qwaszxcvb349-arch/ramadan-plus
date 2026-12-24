#!/usr/bin/env python3
"""Refuse a wrapper where the adhan is one voice for all five prayers again.

The phone rang the same recording for every prayer for months while the site offered a choice per
prayer, and nothing failed: the setting saved, the toast said it saved, and the ring was somebody
else's voice. What was missing was the wire between the page's choice and the phone's ring, so this
check watches that wire, in the source, on every build.

It is a guard, not a proof. The proof is `scripts/webapp-adhan-perprayer.sh`, which rings each prayer
on an emulator and reads what the sound system played. This one only makes sure the wire is still
there to be measured - a deletion that compiles is exactly the kind that goes unnoticed.

Usage: check-adhan-per-prayer.py
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "webapp" / "src" / "main" / "java" / "com" / "ramadanplus" / "web"

# (file, what it must contain, why the app is wrong without it)
REQUIRED = [
    ("AdhanVoice.kt", "fun setPerPrayer(",
     "the page's per-prayer map has nowhere to land"),
    ("AdhanVoice.kt", "fun choiceFor(",
     "nothing decides what one prayer should do"),
    ("AdhanVoice.kt", "fun soundFor(",
     "the ring cannot ask for one prayer's recording"),
    ("AdhanVoice.kt", "fun channelFor(",
     "every prayer would ring on the same channel again"),
    ("AdhanVoice.kt", '"off" -> Choice.SILENT',
     "«من غير صوت» for one prayer would ring anyway"),
    ("AdhanVoice.kt", '"file" ->',
     "«أذان من ملفك» would not be honoured"),
    ("AdhanVoice.kt", "Choice.MISSING -> null",
     "a recording that is not on the phone would fall back to another adhan"),
    ("AdhanReceiver.kt", "AdhanVoice.channelFor(context, prayer)",
     "the notification would take the one-voice channel again"),
    ("AdhanSoundService.kt", "AdhanVoice.soundFor(this, prayer)",
     "the service would play the one voice again"),
    ("AdhanSoundService.kt", "stays quiet",
     "a silent prayer would have no line saying why"),
    ("MainActivity.kt", "pullPerPrayerSounds",
     "the wrapper would never read the page's choices"),
    ("MainActivity.kt", "AdhanVoice.setPerPrayer(",
     "the page's choices would be read and dropped"),
    ("MainActivity.kt", "adhanSoundByPrayer",
     "the map read from the page would not be the one the page keeps"),
    ("OwnAdhan.kt", "fun sync(",
     "a recording from the person's own phone would never be copied out"),
    ("Channels.kt", "ADHAN_SILENT",
     "a silent prayer would have to ring on a channel that carries the adhan"),
    ("Channels.kt", "fun ensureSilent(",
     "a silent prayer's notification would be posted on a channel that does not exist yet"),
    ("OwnAdhan.kt", "inFlight.add(",
     "two copies of one recording could be written into the same file again"),
    ("AdhanVoice.kt", "the page sent an empty map",
     "a push that arrives before the page has loaded would wipe the person's own recordings"),
    ("OwnAdhan.kt", "were expected",
     "a copy that stops halfway would be kept and would ring as if it were whole"),
]

# The old shape, which must not come back: one channel and one file for every prayer.
FORBIDDEN = [
    ("AdhanReceiver.kt", "AdhanVoice.channelId(context)",
     "the receiver is back to one channel for all five prayers"),
    ("AdhanSoundService.kt", "AdhanVoice.name(this)",
     "the service is back to one recording for all five prayers"),
]


def main() -> int:
    problems = []
    for name, needle, why in REQUIRED:
        path = SRC / name
        if not path.exists():
            problems.append(f"{name}: missing entirely - {why}")
            continue
        if needle not in path.read_text(encoding="utf-8"):
            problems.append(f"{name}: no `{needle}` - {why}")
    for name, needle, why in FORBIDDEN:
        path = SRC / name
        if path.exists() and needle in path.read_text(encoding="utf-8"):
            problems.append(f"{name}: found `{needle}` - {why}")

    if problems:
        print("adhan per prayer: the wire is broken")
        for line in problems:
            print("  - " + line)
        return 1
    print("adhan per prayer: the wire is in place (" + str(len(REQUIRED)) + " pieces)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
