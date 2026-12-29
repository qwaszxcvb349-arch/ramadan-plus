#!/usr/bin/env bash
# My own two measurements, named as mine (93a and 94 in scripts/verify/manifest.tsv).
#
# They are not the builder's gate: his manifest has 24 rows numbered 9.1/8.4/12.10 and no lettered
# row at all. These two ask the questions his gate asked, on the build that is live now, and the
# answers carry my name.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-gates-mine.txt"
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
  say "  مفيش socket للتصحيح — لازم بناء debug"
  exit 0
fi
adb forward --remove-all >/dev/null 2>&1 || true
adb forward tcp:9222 localabstract:"$SOCK" >/dev/null 2>&1 || true

adb exec-out screencap -p > gates-0-start.png 2>/dev/null || true
python3 scripts/cdp-stack.py 9222 "${CDP_MODE:-gates}" > cdp-gates.txt 2>&1 || true
cat cdp-gates.txt | tee -a "$OUT" || true
adb exec-out screencap -p > gates-1-after.png 2>/dev/null || true
say ""
say "  md5: $(md5sum gates-0-start.png 2>/dev/null | cut -d' ' -f1) vs $(md5sum gates-1-after.png 2>/dev/null | cut -d' ' -f1)"
say "=== خلاص ==="
