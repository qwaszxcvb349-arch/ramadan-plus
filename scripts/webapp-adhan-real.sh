#!/usr/bin/env bash
# A real prayer ringing, not the test trigger.
#
# The adhan that matters is the one the app arms from its own calculation. So: read the five times the
# app computed, move the emulator's clock to ninety seconds before the next one, let the app re-arm on
# that clock, and wait. What rings is the alarm the schedule placed, with the prayer's own name.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-adhan-real.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

adb root >/dev/null 2>&1 || true
sleep 3
adb shell settings put global auto_time 0 >/dev/null 2>&1 || true

adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez seedPlace true --ez dumpTimes true >/dev/null 2>&1 || true
sleep 12
TIMES=$(adb logcat -d 2>/dev/null | grep -F "times: " | tail -1 | sed 's/.*times: //')
echo "times: $TIMES" >> "$OUT"
if [ -z "$TIMES" ]; then
  say "real adhan: the app printed no times"
  exit 1
fi

NEXT=$(python3 - "$TIMES" <<'PY'
import sys, time
now = time.time() * 1000
best = None
for item in sys.argv[1].split():
    if "@" not in item:
        continue
    name, at = item.split("@", 1)
    try:
        at = int(at)
    except ValueError:
        continue
    if at > now and (best is None or at < best[1]):
        best = (name, at)
print(f"{best[0]} {best[1]}" if best else "")
PY
)
if [ -z "$NEXT" ]; then
  say "real adhan: no prayer is still ahead today"
  exit 1
fi
NAME=$(echo "$NEXT" | cut -d' ' -f1)
AT=$(echo "$NEXT" | cut -d' ' -f2)
TARGET=$((AT / 1000 - 90))
say "real adhan: the next prayer is $NAME at $AT; moving the clock to ninety seconds before it"

adb shell date "@$TARGET" >/dev/null 2>&1 || adb shell "date $(date -u -d "@$TARGET" +%m%d%H%M%Y.%S)" >/dev/null 2>&1
sleep 2
adb shell date >> "$OUT" 2>&1 || true

# Re-arm on the new clock: the app computes from the clock it now sees.
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 15
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
say "real adhan: armed, app sent home, screen off; waiting for the real time"
sleep 120
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true

adb shell dumpsys notification --noredact > /tmp/notif-real.txt 2>/dev/null || true
adb shell dumpsys audio > /tmp/audio-real.txt 2>/dev/null || true
adb logcat -d 2>/dev/null | grep -F "RamadanPlusAdhan" | tail -6 >> "$OUT" || true
if grep -qF "adhan for $NAME posted" "$OUT"; then
  say "real adhan: the $NAME alarm rang from the schedule"
else
  say "real adhan: the $NAME alarm did not ring"
fi
if grep -qi "channel=adhan" /tmp/notif-real.txt; then
  say "real adhan: its notification is live on the adhan channel"
fi
if grep -qiE "state:started|state=started" /tmp/audio-real.txt; then
  say "real adhan: the system was playing a stream at the moment it rang"
fi
adb exec-out screencap -p > screenshot-adhan-real.png

# The clock is the phone's again.
adb shell settings put global auto_time 1 >/dev/null 2>&1 || true
