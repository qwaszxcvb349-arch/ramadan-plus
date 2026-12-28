#!/usr/bin/env bash
# The JS stack behind the kids hang.
#
# Needs the debug build: it turns on WebView debugging, which the release build keeps closed. This
# attaches to the WebView's own DevTools socket, taps the kids card like a person, then asks V8
# where it is. Nothing here injects JavaScript into the page: the taps are real, and the debugger
# looks at whatever is already running.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-kids-stack.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30

SIZE=$(adb shell wm size | sed -n 's/.*: \([0-9]*x[0-9]*\).*/\1/p' | head -1)
W=${SIZE%x*}; H=${SIZE#*x}
say "  screen: ${W}x${H}"

# The debug socket exists only because this is a debug build.
SOCK=$(adb shell cat /proc/net/unix 2>/dev/null | grep -o 'webview_devtools_remote_[0-9]*' | head -1 | tr -d '\r')
say "  devtools socket: ${SOCK:-NONE}"
if [ -z "$SOCK" ]; then
  say "  مفيش socket للتصحيح — يبقى البناء اللي متثبت مش debug، أو التصحيح مقفول."
  exit 0
fi
adb forward --remove-all >/dev/null 2>&1 || true
adb forward tcp:9222 localabstract:"$SOCK" >/dev/null 2>&1 || true

# Close the name sheet and open the Quran screen with real taps.
adb shell input keyevent 4 >/dev/null 2>&1 || true
sleep 3
adb shell input tap $((W*695/1000)) $((H*926/1000)) >/dev/null 2>&1 || true
sleep 4
adb exec-out screencap -p > stack-0-quran.png 2>/dev/null || true

say ""
say "--- attach, then tap the kids card ---"
( python3 scripts/cdp-stack.py 9222 12 > cdp-out.txt 2>&1 ) &
CDP=$!
sleep 3
adb shell input tap $((W*274/1000)) $((H*413/1000)) >/dev/null 2>&1 || true
say "  tapped the kids card"
sleep 5
adb exec-out screencap -p > stack-1-after-tap.png 2>/dev/null || true
wait $CDP || true

say ""
say "=== مخرجات الـDevTools ==="
cat cdp-out.txt | tee -a "$OUT" || true

say ""
say "=== الصور ==="
say "  md5: $(md5sum stack-0-quran.png 2>/dev/null | cut -d' ' -f1) vs $(md5sum stack-1-after-tap.png 2>/dev/null | cut -d' ' -f1)"
say "=== خلاص ==="
