#!/usr/bin/env python3
"""Read a `dumpsys gfxinfo <pkg> framestats` dump and say how the frames went.

The device records one line per frame the app's UI thread finished: the timestamp the frame was
meant to appear at, and the timestamp it was completed at. The difference is that frame's own
duration, and it is what a person means when they say a screen stutters - frames that took longer
than the display's 16.7 ms.

usage: python3 scripts/frame-stats.py <framestats-file> [summary-file]

exit: 0  measured, inside the tripwire
      1  measured, over the tripwire
      2  the dump held no frames at all
      3  too few frames to judge

The tripwire is a gross-regression tripwire, not a performance target. The device job runs on an
emulator with software rendering (swiftshader), so its absolute numbers are several times a real
phone's. What it can still catch is the failure that matters: a screen that stopped drawing while
it scrolled, or one that went five times slower than it was.

Row 19.5 of the checklist asks for three numbers - opening the app, scrolling the mushaf, and the
chat. The cold start is measured by `am start -W` in the script; the two scrolls are this file.
"""
import sys

# 16.7 ms is one frame at 60 Hz; 32 ms is two, the point where a scroll visibly steps.
FRAME_MS = 1000.0 / 60.0
OVER_MS = 32.0

# The tripwire. Deliberately loose: it fires on a screen that stopped drawing, not on a slow one.
P90_LIMIT_MS = 200.0
OVER_SHARE_LIMIT = 0.5

MIN_FRAMES = 30


def percentiles(values):
    ordered = sorted(values)
    out = {}
    for name, share in (("p50", 0.50), ("p90", 0.90), ("p99", 0.99)):
        if not ordered:
            out[name] = 0.0
            continue
        index = min(len(ordered) - 1, max(0, int(round(share * len(ordered) + 0.5)) - 1))
        out[name] = ordered[index]
    return out


def frames_from(text):
    """The frame durations, in milliseconds, from the PROFILEDATA blocks."""
    durations = []
    columns = None
    intended = completed = None
    for line in text.split("\n"):
        stripped = line.strip()
        if stripped.startswith("---PROFILEDATA---"):
            columns = None
            continue
        if not stripped:
            continue
        if stripped.startswith("Flags"):
            columns = [part.strip() for part in stripped.split(",")]
            try:
                intended = columns.index("IntendedVsync")
                completed = columns.index("FrameCompleted")
            except ValueError:
                intended = completed = None
            continue
        if columns is None or intended is None or completed is None:
            continue
        parts = stripped.split(",")
        if len(parts) <= max(intended, completed):
            continue
        try:
            start = int(parts[intended])
            end = int(parts[completed])
        except ValueError:
            continue
        # A frame still in flight has no completion time; a negative or absurd span is a counter
        # that wrapped or a frame the device never finished. Neither is a duration.
        if start <= 0 or end <= 0 or end <= start:
            continue
        duration = (end - start) / 1_000_000.0
        if duration > 2_000.0:
            continue
        durations.append(duration)
    return durations


def janky_line(text):
    for line in text.split("\n"):
        if line.strip().startswith("Janky frames"):
            return line.strip()
    return ""


def main():
    if len(sys.argv) < 2:
        print("usage: frame-stats.py <framestats-file> [summary-file]", file=sys.stderr)
        return 2
    path = sys.argv[1]
    summary_path = sys.argv[2] if len(sys.argv) > 2 else ""

    try:
        text = open(path, encoding="utf-8", errors="replace").read()
    except OSError as error:
        lines = [f"frame timing: could not read {path}: {error}"]
        write(summary_path, lines)
        return 2

    durations = frames_from(text)
    lines = [f"frames measured: {len(durations)}"]
    device_jank = janky_line(text)
    if device_jank:
        lines.append(f"the device's own line: {device_jank}")

    if not durations:
        lines.append("the device recorded no completed frames for this scroll")
        write(summary_path, lines)
        print("\n".join(lines))
        return 2

    stats = percentiles(durations)
    over_frame = sum(1 for value in durations if value > FRAME_MS) / len(durations)
    over_two = sum(1 for value in durations if value > OVER_MS) / len(durations)
    lines += [
        f"p50 ms: {stats['p50']:.1f}",
        f"p90 ms: {stats['p90']:.1f}",
        f"p99 ms: {stats['p99']:.1f}",
        f"max ms: {max(durations):.1f}",
        f"over 16.7 ms: {over_frame * 100:.1f}%",
        f"over 32 ms: {over_two * 100:.1f}%",
    ]

    if len(durations) < MIN_FRAMES:
        lines.append(f"too few frames to judge (under {MIN_FRAMES}); no verdict")
        write(summary_path, lines)
        print("\n".join(lines))
        return 3

    over = stats["p90"] > P90_LIMIT_MS or over_two > OVER_SHARE_LIMIT
    if over:
        lines.append(
            f"OVER THE TRIPWIRE: p90 {stats['p90']:.1f} ms (limit {P90_LIMIT_MS:.0f}) "
            f"or {over_two * 100:.1f}% of frames over {OVER_MS:.0f} ms "
            f"(limit {OVER_SHARE_LIMIT * 100:.0f}%)"
        )
    else:
        lines.append("inside the tripwire")
    write(summary_path, lines)
    print("\n".join(lines))
    return 1 if over else 0


def write(path, lines):
    if not path:
        return
    try:
        with open(path, "w", encoding="utf-8") as handle:
            handle.write("\n".join(lines) + "\n")
    except OSError as error:
        print(f"frame timing: could not write {path}: {error}", file=sys.stderr)


if __name__ == "__main__":
    sys.exit(main())
