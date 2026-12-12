#!/usr/bin/env python3
"""Print the APK's signing certificate and refuse a build whose key is not the pinned one.

The debug keystore is cached between runs so every build is signed with the same key; without that,
an update cannot install over the one before it. The cache is a mitigation, not custody: a cache
eviction would hand every build a new key and nothing would say so. This prints the certificate's
SHA-256 on every build and compares it with the value in docs/SIGNING.md.

Usage: check-signing.py app/build/outputs/apk/debug/app-debug.apk
"""
import os
import re
import subprocess
import sys
from pathlib import Path

PINNED = Path(__file__).resolve().parent.parent / "docs" / "SIGNING.md"


def apksigner() -> str:
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or "/usr/local/lib/android/sdk"
    build_tools = Path(sdk) / "build-tools"
    candidates = sorted(build_tools.glob("*/apksigner"), reverse=True) if build_tools.is_dir() else []
    if not candidates:
        raise SystemExit(f"apksigner not found under {build_tools}")
    return str(candidates[0])


def digests(apk: str) -> dict[str, str]:
    """Both fingerprints of the signing certificate, as apksigner reports them.

    The SHA-256 is what this file pins. The SHA-1 is what Google Cloud asks for when an Android
    OAuth client is registered for the app - an API key tied to the package name and the signing
    certificate - so it is printed on every build as well, and it changes exactly when the SHA-256
    does.
    """
    out = subprocess.run(
        [apksigner(), "verify", "--print-certs", apk],
        capture_output=True, text=True, check=False,
    )
    text = out.stdout + out.stderr
    found = {}
    for label, pattern in (
        ("sha256", r"certificate SHA-256 digest:\s*([0-9a-f]+)"),
        ("sha1", r"certificate SHA-1 digest:\s*([0-9a-f]+)"),
    ):
        match = re.search(pattern, text)
        if not match:
            print(text)
            raise SystemExit(f"no certificate {label.upper()} in apksigner's output")
        found[label] = match.group(1).lower()
    return found


def pinned() -> str | None:
    if not PINNED.is_file():
        return None
    match = re.search(r"certificate SHA-256\*\*:\s*`?([0-9a-f]{64})`?", PINNED.read_text(encoding="utf-8"))
    return match.group(1).lower() if match else None


def main() -> int:
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    digests_found = digests(sys.argv[1])
    digest = digests_found["sha256"]
    print(f"signing certificate SHA-256: {digest}")
    print(f"signing certificate SHA-1:   {digests_found['sha1']}")
    expected = pinned()
    if expected is None:
        print("docs/SIGNING.md has no pinned fingerprint yet; recording this one is the next step.")
        return 0
    if digest != expected:
        print(f"FAIL: this build is signed with a different key than the pinned one ({expected}).")
        print("An update will not install over the previous build. Check the keystore cache.")
        return 1
    print("the build is signed with the pinned key")
    return 0


if __name__ == "__main__":
    sys.exit(main())
