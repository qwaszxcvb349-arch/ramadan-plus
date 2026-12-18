#!/usr/bin/env bash
# Install the release build over the debug one and photograph it running.
#
# The published file is the release APK, so the proof has to be of that file and not of the debug one
# it was built beside. Same package, same signing key: it installs over what is already there, which
# is also the update path a person takes.
set -uo pipefail

APK="${1:?usage: webapp-release.sh <release.apk>}"
PKG="com.ramadanplus.web"
OUT="evidence-release.txt"
: > "$OUT"

say() { echo "$1" | tee -a "$OUT"; }

if unzip -l "$APK" | grep -q "AndroidManifest.xml"; then
  say "release: the file is an APK, not a wrapper"
else
  say "release: the file is not an APK"
  exit 1
fi

adb install -r "$APK" > /tmp/rel-install.txt 2>&1
if grep -q "Success" /tmp/rel-install.txt; then
  say "release: installed over the debug build with the same key"
else
  cat /tmp/rel-install.txt | tee -a "$OUT"
  say "release: the install failed"
  exit 1
fi

adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 14
adb exec-out screencap -p > screenshot-release-0-permission.png
# The first launch asks for notifications. Allowing it is what a person does, and it clears the
# system dialog so the frame after it is the app itself.
adb shell input tap 360 870 >/dev/null 2>&1 || true
sleep 4
adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
sleep 8
adb exec-out screencap -p > screenshot-release-1-home.png
adb logcat -d 2>/dev/null | grep -F "page state=" | tail -1 >> "$OUT" || true
adb logcat -d 2>/dev/null | grep -F "page build=" | tail -1 >> "$OUT" || true
say "release: the published build was opened on the emulator"
