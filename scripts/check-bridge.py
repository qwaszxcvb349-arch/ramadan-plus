#!/usr/bin/env python3
"""Check the JavaScript the app injects into the page.

The page's bridge (`window.RamadanApp`) is a JavaScript string assembled in MainActivity, and a syntax
error in it fails silently: `evaluateJavascript` reports nothing, `window.RamadanApp` never exists, and
the page falls back to behaving like a browser - no schedule reaches the app, so no adhan is armed -
while the app itself looks healthy in every log line it writes.

That is not hypothetical: an IIFE added between two properties of the object literal on 18 Dec 2026
broke the string, and the build carried it. This script extracts the string and hands it to node, so
the next one fails in CI instead of on a phone.
"""
import re
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN = ROOT / "webapp/src/main/java/com/ramadanplus/web/MainActivity.kt"


def shim_source() -> str:
    """The string bridgeShim() builds: every literal in the function, in order."""
    lines = MAIN.read_text(encoding="utf-8").splitlines()
    begin = next(i for i, line in enumerate(lines) if "private fun bridgeShim(): String" in line)
    declaration = re.compile(r"^\s+(private |internal |public |override |)(fun|val|var|const val)\b")
    stop = len(lines)
    for i in range(begin + 1, len(lines)):
        if declaration.match(lines[i]):
            stop = i
            break
    body = "\n".join(lines[begin:stop])
    literals = re.findall(r'"((?:[^"\\]|\\.)*)"', body)
    return "".join(l.encode().decode("unicode_escape") for l in literals)


def main() -> int:
    js = shim_source().replace("VERSION_SCRIPT", 'var RAMADAN_APP_VERSION = "check";')
    if not js.strip():
        print("check-bridge: the shim is empty", file=sys.stderr)
        return 1
    with tempfile.NamedTemporaryFile("w", suffix=".js", delete=False) as handle:
        handle.write(js)
        path = handle.name
    result = subprocess.run(["node", "--check", path], capture_output=True, text=True)
    if result.returncode != 0:
        print("check-bridge: the page's bridge is not valid JavaScript", file=sys.stderr)
        print(result.stderr.strip(), file=sys.stderr)
        print("\n--- the string that was checked ---", file=sys.stderr)
        print(js, file=sys.stderr)
        return 1
    print("check-bridge: the page's bridge is valid JavaScript (" + str(len(js)) + " bytes)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
