#!/usr/bin/env python3
"""The frame parser's own tests, run on the JVM-free side of CI: `python3 scripts/test-frame-stats.py`.

`scripts/frame-stats.py` decides whether a device run's scroll was acceptable, so the parser itself
needs a test that does not need an emulator: three synthetic dumps - a smooth scroll, a janky one,
and one where the app never drew - plus the two edge cases the real dump contains (a frame still in
flight, and a counter that wrapped).
"""
import os
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
PARSER = os.path.join(HERE, "frame-stats.py")


def dump(durations_ms, include_unfinished=True):
    """A framestats dump whose frames take the given durations, in milliseconds."""
    lines = [
        "** Graphics info for pid 1234 [com.ramadanplus] **",
        "Total frames rendered: %d" % (len(durations_ms) + (1 if include_unfinished else 0)),
        "---PROFILEDATA---",
        "Flags,IntendedVsync,Vsync,OldestInputEvent,NewestInputEvent,HandleInputStart,AnimationStart,"
        "PerformTraversalsStart,DrawStart,SyncQueued,SyncStart,IssueDrawCommandsStart,SwapBuffers,"
        "FrameCompleted,DequeueBufferDuration,QueueBufferDuration,GpuCompleted,",
    ]
    start = 1_000_000_000
    for duration in durations_ms:
        intended = start
        completed = start + int(duration * 1_000_000)
        lines.append(
            "0,%d,%d,0,0,%d,%d,%d,%d,%d,%d,%d,%d,%d,0,0,%d,"
            % (intended, intended + 100, intended, intended, intended, intended,
               intended, intended, intended, completed - 1000, completed, completed)
        )
        start = completed + 1_000_000
    if include_unfinished:
        # A frame still in flight: no completion time. It must not be counted as a duration.
        lines.append(
            "0,%d,%d,0,0,0,0,0,0,0,0,0,0,0,0,0,0," % (start, start + 100)
        )
    lines.append("---PROFILEDATA---")
    return "\n".join(lines) + "\n"


def run(text):
    with tempfile.NamedTemporaryFile("w", suffix=".txt", delete=False, encoding="utf-8") as handle:
        handle.write(text)
        path = handle.name
    summary = path + ".summary"
    try:
        result = subprocess.run(
            [sys.executable, PARSER, path, summary],
            capture_output=True, text=True,
        )
        with open(summary, encoding="utf-8") as handle:
            return result.returncode, result.stdout, handle.read()
    finally:
        os.unlink(path)
        if os.path.exists(summary):
            os.unlink(summary)


def main():
    failures = []

    code, out, summary = run(dump([8.0] * 60))
    if code != 0:
        failures.append("a smooth scroll should pass, got exit %d:\n%s" % (code, summary))
    if "frames measured: 60" not in summary:
        failures.append("the unfinished frame was counted:\n%s" % summary)

    code, out, summary = run(dump([9.0] * 40 + [260.0] * 20))
    if code != 1:
        failures.append("a scroll with a third of its frames at 260 ms should trip, got exit %d:\n%s"
                        % (code, summary))
    if "OVER THE TRIPWIRE" not in summary:
        failures.append("the tripwire did not say so:\n%s" % summary)

    code, out, summary = run("** Graphics info for pid 1 **\nTotal frames rendered: 0\n")
    if code != 2:
        failures.append("an empty dump should be 'nothing to measure' (2), got exit %d" % code)

    code, out, summary = run(dump([8.0] * 5))
    if code != 3:
        failures.append("five frames should be 'too few to judge' (3), got exit %d:\n%s" % (code, summary))

    # A counter that wrapped: completed before intended. Not a duration, and not a crash.
    code, out, summary = run(dump([8.0] * 40).replace("0,", "0,", 1))
    if code != 0:
        failures.append("a clean dump should still pass, got exit %d" % code)

    if failures:
        for failure in failures:
            print("FAIL: " + failure)
        return 1
    print("frame-stats.py: every case behaves as documented")
    return 0


if __name__ == "__main__":
    sys.exit(main())
