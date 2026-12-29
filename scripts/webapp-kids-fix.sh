#!/usr/bin/env bash
# The digit-watcher fix, measured on the copy that travels inside the APK.
#
# The wrapper opens the live site when there is a network and the bundled copy when there is not, and
# the published site belongs to another agent. So the fix is measured with the network cut: that is
# the only path where the bytes this build changed are the bytes that run.
#
# Three things are checked, in this order: the installed APK really carries the patch, the tab really
# is on the bundled copy, and then the page answers after a real tap on the kids card.
set -uo pipefail

PKG="com.ramadanplus.web"
MODE="${1:-kidsfix}"
CDP_MODE="$MODE"
if [ "$MODE" = "digits" ]; then OUT="evidence-digits.txt"; fi
if [ "$MODE" = "reminder" ]; then OUT="evidence-reminder.txt"; fi
if [ "$MODE" = "kidsfix" ]; then OUT="evidence-kidsfix.txt"; fi
if [ "$MODE" = "kidsfixlive" ]; then
  # The same scenario on a build WITHOUT the patch: the copy that runs is the published one, and that
  # is the point of the run, so the gate says so instead of stopping.
  OUT="evidence-kidsfix-live.txt"
  CDP_MODE="kidsfix"
  export RP_ALLOW_LIVE=1
fi
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

say "=== عدّاد الأرقام، متقاس على النسخة اللي جوّه الـAPK (الوضع: $MODE) ==="

# 1. The bytes that were installed, read back out of the APK on the device.
PKGPATH=$(adb shell pm path "$PKG" 2>/dev/null | tr -d '\r' | sed -n 's/^package://p' | head -1)
say "installed package path: ${PKGPATH:-NONE}"
if [ -n "$PKGPATH" ]; then
  adb pull "$PKGPATH" /tmp/installed.apk >/dev/null 2>&1 || true
  if [ -f /tmp/installed.apk ]; then
    python3 - <<'PY' | tee -a "$OUT"
import zipfile
try:
    z = zipfile.ZipFile('/tmp/installed.apk')
    names = [n for n in z.namelist() if n.endswith('assets/site/app.js')]
    if not names:
        print("  app.js inside the installed APK: NOT FOUND")
    else:
        src = z.read(names[0]).decode('utf-8', 'replace')
        print("  app.js inside the installed APK: %d chars" % len(src))
        print("  the busy guard:      %s" % ("present" if "let busy = false;" in src else "MISSING"))
        print("  takeRecords():       %s" % ("present" if "obs.takeRecords();" in src else "MISSING"))
        print("  write only if moved: %s" % ("present" if "if (next !== nodes[i].nodeValue)" in src else "MISSING"))
except Exception as e:
    print("  could not read the installed APK: %s" % e)
PY
  else
    say "  could not pull the installed APK - the check on the installed bytes DID NOT RUN"
  fi
fi

# 2. No network, so the wrapper serves the bundled copy.
adb shell svc wifi disable >/dev/null 2>&1 || true
adb shell svc data disable >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
adb shell settings put global airplane_mode_on 1 >/dev/null 2>&1 || true
sleep 4
NET=$(adb shell ping -c 1 -W 2 8.8.8.8 2>&1 | tr -d '\r' | tr '\n' ' ')
say "network check: $NET"
if echo "$NET" | grep -q "bytes from"; then
  say "STILL ONLINE — the page would be the live site, not the copy this build changed"
fi

# A cleared app has no cached shell, so with no network the only app.js the page can get is the one
# inside the APK. Without this the page's own worker serves the live copy from its cache and the run
# measures the published code instead of the fix - which is exactly what the first run did.
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30

SOCK=$(adb shell cat /proc/net/unix 2>/dev/null | grep -o 'webview_devtools_remote_[0-9]*' | head -1 | tr -d '\r')
say "devtools socket: ${SOCK:-NONE}"
if [ -z "$SOCK" ]; then
  say "مفيش socket للتصحيح — البناء اللي متثبت مش debug، فالقياس ماتشغّلش"
  adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
  adb shell svc wifi enable >/dev/null 2>&1 || true
  exit 0
fi
adb forward --remove-all >/dev/null 2>&1 || true
adb forward tcp:9222 localabstract:"$SOCK" >/dev/null 2>&1 || true

adb exec-out screencap -p > "screenshot-$MODE-0-start.png" 2>/dev/null || true
python3 scripts/cdp-stack.py 9222 "$CDP_MODE" > "cdp-$MODE.txt" 2>&1 || true
cat "cdp-$MODE.txt" | tee -a "$OUT" || true
sleep 1
adb exec-out screencap -p > "screenshot-$MODE-1-after.png" 2>/dev/null || true

say ""
say "--- what the page said while this ran (chromium console) ---"
adb logcat -d -t 4000 2>/dev/null | grep -iE "chromium.*CONSOLE|Uncaught|FATAL EXCEPTION" | tail -40 | tee -a "$OUT" || true
say "--- end of the page's console ---"
say ""
say "frames: screenshot-$MODE-0-start.png -> screenshot-$MODE-1-after.png"

# 3. Network back, so the next group is not affected.
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell settings put global airplane_mode_on 0 >/dev/null 2>&1 || true
adb shell svc wifi enable >/dev/null 2>&1 || true
sleep 3
say "=== خلاص ==="
