#!/usr/bin/env python3
"""Read the built APK's own metadata with aapt and fail when it disagrees with version.properties.

Every APK from 0.6 through 0.13 reported itself as 0.6.0-preview in its own manifest, because the
numbers were typed into build.gradle.kts and never moved. A git tag is not a version: this reads what
the file a person installs says about itself.

Usage: check-version.py <apk>
Reads version.properties beside the repository root for the expected values.
"""
import glob
import os
import re
import subprocess
import sys


def find_aapt() -> str | None:
    for name in ("aapt", "aapt2"):
        found = subprocess.run(["which", name], capture_output=True, text=True).stdout.strip()
        if found:
            return found
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if sdk:
        for pattern in ("build-tools/*/aapt", "build-tools/*/aapt2"):
            matches = sorted(glob.glob(os.path.join(sdk, pattern)))
            if matches:
                return matches[-1]
    return None


def expected(repo_root: str) -> dict[str, str]:
    values: dict[str, str] = {}
    with open(os.path.join(repo_root, "version.properties"), encoding="utf-8") as handle:
        for line in handle:
            line = line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            key, value = line.split("=", 1)
            values[key.strip()] = value.strip()
    return values


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: check-version.py <apk>")
        return 2
    apk = sys.argv[1]
    repo_root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    want = expected(repo_root)

    aapt = find_aapt()
    if not aapt:
        print("FAIL: no aapt or aapt2 on PATH or under ANDROID_HOME, so the APK's version cannot be read")
        return 1
    dump = subprocess.run([aapt, "dump", "badging", apk], capture_output=True, text=True)
    if dump.returncode != 0:
        print(f"FAIL: aapt could not read {apk}: {dump.stderr.strip()[:200]}")
        return 1
    line = next((l for l in dump.stdout.splitlines() if l.startswith("package:")), "")
    code = re.search(r"versionCode='([^']+)'", line)
    name = re.search(r"versionName='([^']+)'", line)
    got_code = code.group(1) if code else None
    got_name = name.group(1) if name else None
    print(f"apk={apk}")
    print(f"versionCode={got_code} versionName={got_name}")
    print(f"version.properties says code={want.get('code')} name={want.get('name')}")

    failures = []
    if got_code != want.get("code"):
        failures.append(f"APK versionCode {got_code!r} != version.properties code {want.get('code')!r}")
    if got_name != want.get("name"):
        failures.append(f"APK versionName {got_name!r} != version.properties name {want.get('name')!r}")
    for failure in failures:
        print(f"FAIL: {failure}")
    if failures:
        return 1
    print("version: the APK agrees with version.properties")
    return 0


if __name__ == "__main__":
    sys.exit(main())
