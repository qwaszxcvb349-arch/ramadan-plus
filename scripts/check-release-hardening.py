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

    tree = manifest(apk)
    # The dex files are compressed inside the APK: searching the archive's own bytes finds the
    # manifest (read by aapt, which unpacks it) and nothing else.
    raw = b""
    with zipfile.ZipFile(apk) as archive:
        for name in archive.namelist():
            if name.endswith(".dex"):
                raw += archive.read(name)

    # aapt prints the manifest as one "E: <element>" block per node. Take the block for one
    # element by a string it must contain, so an attribute from a neighbouring node cannot be
    # read as this node's.
    def element_block(needle: str, element: str = "") -> str:
        """The whole "E: <element>" block that contains the needle.

        The needle is often an attribute in the middle of the block (authorities come before
        grantUriPermissions), so the block is finished first and matched after - returning as soon
        as the needle line appears truncates every attribute that follows it.
        """
        blocks: list[list[str]] = []
        current: list[str] = []
        for line in tree.splitlines():
            if line.strip().startswith("E: "):
                if current:
                    blocks.append(current)
                current = [line]
            else:
                current.append(line)
        if current:
            blocks.append(current)
        for block in blocks:
            head = block[0]
            if element and element not in head:
                continue
            if any(needle in line for line in block):
                return "\n".join(block)
        return ""

    sounds_block = element_block("com.ramadanplus.web.sounds", "provider")
    if sounds_block and "com.ramadanplus.web.sounds" not in sounds_block:
        sounds_block = ""
    boot = re.search(r"BootReceiver[\s\S]{0,600}", tree)
    boot_block = boot.group(0) if boot else ""

    # Each entry is (the audit item it covers, what was looked for, did it hold, what was found).
    # Every line prints either way: "found" with what was found, or "not found" with what is missing.
    # A pass that prints nothing is how a broken check looks like a clean file.
    checks = [
        ("1 shell hooks", "release build: ignored  (the guard that strips runJs/runJsB64 in release)",
         b"release build: ignored " in raw,
         "guard string in the dex" if b"release build: ignored " in raw else "the guard is absent"),
        ("4 pinned cert", "the release certificate SHA-256 in the dex",
         b"677c9814b990cb51641c3bb28c6bb5ee2a6dbddbbd566a6e2d0600943b518dfd" in raw,
         "677c9814...18dfd" if b"677c9814b990cb51641c3bb28c6bb5ee2a6dbddbbd566a6e2d0600943b518dfd" in raw else "no pinned certificate"),
        ("4 backup", "allowBackup=false", bool(re.search(r'allowBackup\(0x[0-9a-f]+\)=\(type 0x12\)0x0', tree)),
         "allowBackup=false" if re.search(r'allowBackup\(0x[0-9a-f]+\)=\(type 0x12\)0x0', tree) else "allowBackup is not false"),
        ("4 backup", "dataExtractionRules", "dataExtractionRules" in tree,
         "dataExtractionRules present" if "dataExtractionRules" in tree else "no dataExtractionRules"),
        ("7 BootReceiver", "exported=false", bool(boot_block) and bool(re.search(r'exported\(0x[0-9a-f]+\)=\(type 0x12\)0x0', boot_block)),
         "BootReceiver exported=false" if boot_block and re.search(r'exported\(0x[0-9a-f]+\)=\(type 0x12\)0x0', boot_block) else "BootReceiver exported or missing"),
        ("3 SoundsProvider", "the provider is in the merged manifest", bool(sounds_block),
         "provider present" if sounds_block else "provider missing"),
        ("3 SoundsProvider", "exported=false", bool(sounds_block) and bool(re.search(r'exported\(0x[0-9a-f]+\)=\(type 0x12\)0x0', sounds_block)),
         "exported=false" if sounds_block and re.search(r'exported\(0x[0-9a-f]+\)=\(type 0x12\)0x0', sounds_block) else "still exported"),
        ("3 SoundsProvider", "grantUriPermissions=true", bool(sounds_block) and bool(re.search(r'grantUriPermissions\(0x[0-9a-f]+\)=\(type 0x12\)(?:0x1|0xffffffff)', sounds_block)),
         "grantUriPermissions=true" if sounds_block and re.search(r'grantUriPermissions\(0x[0-9a-f]+\)=\(type 0x12\)(?:0x1|0xffffffff)', sounds_block) else "cannot hand its sound out"),
        ("8 chat", "no chat component in the manifest", "social" not in tree,
         "no social in the manifest" if "social" not in tree else "a chat component is declared"),
        ("8 chat / 5 tokens", "no chat classes in the dex", b"Lcom/ramadanplus/web/social/" not in raw,
         "no social classes in the dex" if b"Lcom/ramadanplus/web/social/" not in raw else "chat classes are in the dex"),
        ("6 location log", "the city-name rearm log instead of coordinates",
         "the chosen place".encode() in raw,
         "city-name log present" if "the chosen place".encode() in raw else "the coordinate log is still there"),
        ("8 downloads", "the download allow-list", b"download refused: " in raw,
         "allow-list present" if b"download refused: " in raw else "no download rule"),
    ]

    missing = 0
    for item, what, ok, found in checks:
        mark = "found    " if ok else "NOT FOUND"
        print(f"  [{mark}] {item:16s} {what} -> {found}")
        if not ok:
            missing += 1

    if missing:
        print(f"release hardening: {missing} of {len(checks)} checks did not hold")
        return 1
    print(f"release hardening: all {len(checks)} checks hold on this APK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
