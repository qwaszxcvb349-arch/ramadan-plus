#!/usr/bin/env python3
"""Refuse a release APK that carries the chat, the shell hooks or a backup.

Everything checked here was found in the published 2.1.70 by a static pass over the
APK: the chat screens and their network client were still compiled in, the launcher
activity still read the emulator's extras in a release build, and the app's storage was
still being backed up. None of it failed a build, because nothing was watching.

The check reads the APK itself - the merged manifest and the dex strings - so a source
change that does not reach the shipped file cannot pass it by accident.

Usage: check-release-hardening.py webapp/build/outputs/apk/release/webapp-release.apk
"""
import os
import re
import subprocess
import sys
import zipfile
from pathlib import Path


def aapt() -> str:
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or "/usr/local/lib/android/sdk"
    build_tools = Path(sdk) / "build-tools"
    candidates = sorted(build_tools.glob("*/aapt"), reverse=True) if build_tools.is_dir() else []
    if not candidates:
        raise SystemExit(f"aapt not found under {build_tools}")
    return str(candidates[0])


def manifest(apk: str) -> str:
    return subprocess.run(
        [aapt(), "dump", "xmltree", apk, "AndroidManifest.xml"],
        capture_output=True, text=True, check=False,
    ).stdout


def main() -> int:
    if len(sys.argv) < 2:
        raise SystemExit("usage: check-release-hardening.py <release apk>")
    apk = sys.argv[1]
    if not Path(apk).is_file():
        raise SystemExit(f"no such file: {apk}")

    problems = []
    tree = manifest(apk)
    # The dex files are compressed inside the APK: searching the archive's own bytes finds the
    # manifest (read by aapt, which unpacks it) and nothing else.
    raw = b""
    with zipfile.ZipFile(apk) as archive:
        for name in archive.namelist():
            if name.endswith(".dex"):
                raw += archive.read(name)

    # 1) The chat is not in the published app.
    if "social" in tree:
        problems.append("the manifest still declares a chat component")
    if b"Lcom/ramadanplus/web/social/" in raw:
        problems.append("the chat classes are still in the dex")

    # 2) Nothing is backed up.
    if not re.search(r'allowBackup\(0x[0-9a-f]+\)=\(type 0x12\)0x0', tree):
        problems.append("allowBackup is not false")
    if "dataExtractionRules" not in tree:
        problems.append("no dataExtractionRules")

    # 3) The boot receiver is not a door.
    boot = re.search(r"BootReceiver[\s\S]{0,600}", tree)
    if boot and not re.search(r'exported\(0x[0-9a-f]+\)=\(type 0x12\)0x0', boot.group(0)):
        problems.append("BootReceiver is exported")

    # The adhan provider: closed to other apps, and only the one file the channel needs is handed out.
    sounds = re.search(r'Provider\{[^}]*com\.ramadanplus\.web\.sounds[^}]*\}', dump)
    if not sounds:
        problems.append("SoundsProvider is missing from the merged manifest")
    else:
        block = sounds.group(0)
        if not re.search(r'exported\(0x[0-9a-f]+\)=\(type 0x12\)0x0', block):
            problems.append("SoundsProvider is still exported")
        if not re.search(r'grantUriPermissions\(0x[0-9a-f]+\)=\(type 0x12\)0x1', block):
            problems.append("SoundsProvider cannot hand its sound to the system")

    # 4) The shell hooks are debug-only: their names must not be readable off the intent path
    #    in a release build, which is what the guard logs when it strips one.
    if b"release build: ignored " not in raw:
        problems.append("the shell-hook guard is not in the release dex")

    # 5) The startup signature check is present.
    if b"677c9814b990cb51641c3bb28c6bb5ee2a6dbddbbd566a6e2d0600943b518dfd" not in raw:
        problems.append("no pinned release certificate in the dex")

    # 6) The download listener has a rule, not just a URL.
    if b"download refused: " not in raw:
        problems.append("the download allow-list is not in the release dex")

    if problems:
        print("release hardening: the shipped file is not clean")
        for line in problems:
            print("  - " + line)
        return 1
    print("release hardening: no chat, no shell hooks, no backup, a pinned certificate and a download rule")
    return 0


if __name__ == "__main__":
    sys.exit(main())
