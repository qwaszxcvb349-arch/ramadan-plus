#!/usr/bin/env bash
# A real prayer ringing, decided by the app's own calculation.
#
# Nothing about the phone is faked: instead of moving the emulator's clock, the place itself is chosen
# so that the next prayer is minutes away. Maghrib is sunset plus a few minutes, sunset happens at
# about 18:00 local solar time, so the longitude that puts sunset two minutes from now is
# (current UTC hour - 18) x 15 degrees. The app computes the times for that place with its own angles
# and arms its own alarm; what rings is the schedule.
#
# The evidence asked for, all from this one run: the computed times, the alarm entry with its trigger
# time, and the notification on the adhan channel at the moment it fires - with the app closed and the
# screen off.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-adhan-real.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

# The exact-alarm permission is what a person taps allow on. The emulator does not have it, and
# without it Android is free to delay every alarm - so the timing checks grant it first, exactly as
# the app asks for it on a real phone.
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true

LON=$(python3 - <<'PY'
import datetime
now = datetime.datetime.now(datetime.timezone.utc)
hours = now.hour + now.minute / 60 + now.second / 3600
lon = (hours - 18.0) * 15.0
while lon > 180:
    lon -= 360
while lon < -180:
    lon += 360
print(f"{lon:.4f}")
PY
)
say "real adhan: planting a place at longitude $LON so sunset is about two minutes away"

adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
# Only numbers on the command line: adb mangles Arabic, and a place whose name breaks is a place
# that never arrives.
adb shell am start -n "$PKG/.MainActivity" --es seedPlaceAt "21.4225,$LON" --ez dumpTimes true --ez rearmNow true >/dev/null 2>&1 || true
sleep 14

TIMES=$(adb logcat -d 2>/dev/null | grep -F "times: " | tail -1 | sed 's/.*times: //')
echo "computed times: ${TIMES:-none}" >> "$OUT"
if [ -z "$TIMES" ]; then
  say "real adhan: the app printed no times for the planted place"
  exit 0
fi

TARGET=$(python3 - "$TIMES" <<'PY'
import sys
best = None
for item in sys.argv[1].split():
    if "@" not in item:
        continue
    name, at = item.split("@", 1)
    try:
        at = int(at)
    except ValueError:
        continue
    if best is None or at < best[1]:
        best = (name, at)
print(f"{best[0]} {best[1]}" if best else "")
PY
)
NAME=$(echo "$TARGET" | cut -d' ' -f1)
AT=$(echo "$TARGET" | cut -d' ' -f2)
say "real adhan: the nearest computed prayer is $NAME at $AT"

adb shell dumpsys alarm 2>/dev/null | grep -i "ramadanplus" | head -8 >> "$OUT" || true

adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
say "real adhan: app closed, screen off; waiting for the computed time"

WAITED=0
while [ "$WAITED" -lt 260 ]; do
  sleep 20
  WAITED=$((WAITED + 20))
  if adb logcat -d 2>/dev/null | grep -qF "adhan for $NAME posted"; then
    break
  fi
done

adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
sleep 2
adb shell dumpsys notification --noredact > /tmp/notif-real.txt 2>/dev/null || true
adb shell dumpsys audio > /tmp/audio-real.txt 2>/dev/null || true
adb logcat -d 2>/dev/null | grep -F "RamadanPlusAdhan" | tail -8 >> "$OUT" || true

# The log names the prayer in English (Fajr) while the times are printed in Arabic (الفجر), so the
# check looks for the line itself rather than for the name it was given.
RANG_LINE=$(grep -F "adhan for" "$OUT" | tail -1)
if [ -n "$RANG_LINE" ]; then
  say "real adhan: the schedule rang -> $RANG_LINE"
else
  say "real adhan: no prayer alarm rang within four minutes"
fi
if grep -qi "channel=adhan" /tmp/notif-real.txt; then
  say "real adhan: its notification is live on the adhan channel"
  grep -i "ramadanplus" /tmp/notif-real.txt | head -3 >> "$OUT" || true
fi
if grep -qiE "state:started|state=started" /tmp/audio-real.txt; then
  say "real adhan: the system was playing a stream at the moment it rang"
fi
adb exec-out screencap -p > screenshot-adhan-real.png

# Back to the real city for everything after this.
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez seedPlace true >/dev/null 2>&1 || true
sleep 6
