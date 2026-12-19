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


def script_constants() -> list[tuple[str, str]]:
    """Every `private const val ..._SCRIPT = "..."` in MainActivity, name and body.

    These are the other strings the app hands to `evaluateJavascript`. The cache-counting one shipped
    a syntax error on 19 Dec 2026 and the run reported "no cache line at all" - a silent failure that
    read like a fact about the phone. They are checked the same way the shim is.
    """
    lines = MAIN.read_text(encoding="utf-8").splitlines()
    declaration = re.compile(r"^\s+(private |internal |public |override |)(fun|val|var|const val)\b")
    found = []
    for index, line in enumerate(lines):
        match = re.search(r"private const val (\w*_SCRIPT) =", line)
        if not match:
            continue
        name = match.group(1)
        # The value runs until the next declaration. Comments inside it are part of the source and
        # not part of the string, so the literals are picked out in order rather than the block being
        # read whole - the first version of this check stopped at the first comment and reported a
        # string that was cut in half.
        block = [line]
        for following in lines[index + 1:]:
            if declaration.match(following):
                break
            block.append(following)
        literals = re.findall(r'"((?:[^"\\]|\\.)*)"', "\n".join(block))
        body = "".join(l.encode().decode("unicode_escape") for l in literals)
        found.append((name, body))
    return found


def check_one(label: str, js: str) -> bool:
    with tempfile.NamedTemporaryFile("w", suffix=".js", delete=False) as handle:
        handle.write(js)
        path = handle.name
    result = subprocess.run(["node", "--check", path], capture_output=True, text=True)
    if result.returncode != 0:
        print("check-bridge: " + label + " is not valid JavaScript", file=sys.stderr)
        print(result.stderr.strip(), file=sys.stderr)
        print("\n--- the string that was checked ---", file=sys.stderr)
        print(js, file=sys.stderr)
        return False
    print("check-bridge: " + label + " is valid JavaScript (" + str(len(js)) + " bytes)")
    return True


def main() -> int:
    js = shim_source().replace("VERSION_SCRIPT", 'var RAMADAN_APP_VERSION = "check";')
    if not js.strip():
        print("check-bridge: the shim is empty", file=sys.stderr)
        return 1
    if not check_one("the page's bridge", js):
        return 1
    failed = False
    for name, body in script_constants():
        if not body.strip():
            print("check-bridge: " + name + " is empty", file=sys.stderr)
            failed = True
            continue
        if not check_one(name, body):
            failed = True
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
