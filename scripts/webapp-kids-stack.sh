#!/usr/bin/env bash
# The JS stack behind the kids hang, with the taps aimed by the page itself.
#
# The first attempt tapped guessed pixels and landed on the home screen, so the samples showed a
# healthy page. Now the debugger reads the button's own rectangle and the taps use those pixels.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-kids-stack.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 32

SOCK=$(adb shell cat /proc/net/unix 2>/dev/null | grep -o 'webview_devtools_remote_[0-9]*' | head -1 | tr -d '\r')
say "  devtools socket: ${SOCK:-NONE}"
if [ -z "$SOCK" ]; then
  say "  مفيش socket للتصحيح — البناء اللي متثبت مش debug"
  exit 0
fi
adb forward --remove-all >/dev/null 2>&1 || true
adb forward tcp:9222 localabstract:"$SOCK" >/dev/null 2>&1 || true

adb exec-out screencap -p > stack-0-start.png 2>/dev/null || true
say ""
say "--- الـdebugger بيقرا مكان الزرار، واللمس حقيقي ---"
python3 scripts/cdp-stack.py 9222 > cdp-out.txt 2>&1 || true
cat cdp-out.txt | tee -a "$OUT" || true

adb exec-out screencap -p > stack-1-after.png 2>/dev/null || true
say ""
say "  md5: $(md5sum stack-0-start.png 2>/dev/null | cut -d' ' -f1) vs $(md5sum stack-1-after.png 2>/dev/null | cut -d' ' -f1)"
say "=== خلاص ==="
