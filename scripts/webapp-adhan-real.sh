#!/usr/bin/env bash
# A real prayer ringing, decided by the app's own calculation.
#
# Nothing about the phone is faked: instead of moving the emulator's clock, the place itself is moved
# until one of the app's own computed prayers is a couple of minutes away. The app computes the times
# for that place with its own angles and arms its own alarm; what rings is the schedule.
#
# The place is found by the app's answers, not by arithmetic on the wall clock. The first version of
# this script assumed sunset is at 18:00 solar time and that the emulator's clock was Cairo time; on
# a December evening in UTC both were wrong by five hours, so it waited for a prayer that had already
# passed. Here the app prints its five times, the script compares them against the device's own clock
# (same clock the app used), picks the next one that is still ahead, and moves the longitude east by
# four minutes of clock per degree until that prayer is two minutes out.
#
# The evidence asked for, all from this one run: the computed times, the alarm entry with its trigger
# time, and the notification on the adhan channel at the moment it fires - with the app closed and
# the screen off.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-adhan-real.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

LAT="21.4225"

# The exact-alarm permission is what a person taps allow on. The emulator does not have it, and
# without it Android is free to delay every alarm - so the timing checks grant it first, exactly as
# the app asks for it on a real phone.
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true

# The device's own clock, in milliseconds. The app computes with this same clock, so a prayer is
# "next" only against this number.
device_now_ms() {
  adb shell date +%s 2>/dev/null | tr -d '\r' | awk 'NF { print $1 * 1000; exit }'
}

# Plant a place and hand back the app's own five times for it.
plant() {
  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  # Only numbers on the command line: adb mangles Arabic, and a place whose name breaks is a place
  # that never arrives.
  adb shell am start -n "$PKG/.MainActivity" --es seedPlaceAt "$LAT,$1" --ez dumpTimes true --ez rearmNow true >/dev/null 2>&1 || true
  sleep 14
  adb logcat -d 2>/dev/null | grep -F "times: " | tail -1 | sed 's/.*times: //'
}

LON="34.3708"
NAME=""
AT=""
DELTA=""

for attempt in 1 2 3; do
  TIMES=$(plant "$LON")
  echo "computed times (attempt $attempt, longitude $LON): ${TIMES:-none}" >> "$OUT"
  if [ -z "$TIMES" ]; then
    say "real adhan: the app printed no times for the planted place"
    exit 0
  fi
  NOW=$(device_now_ms)
  read -r NAME AT DELTA < <(python3 - "$TIMES" "$NOW" <<'PY'
import sys
times = sys.argv[1].split()
now = int(sys.argv[2])
DAY = 86400000
best = None
for item in times:
    if "@" not in item:
        continue
    name, at = item.split("@", 1)
    try:
        at = int(at)
    except ValueError:
        continue
    # A time the app printed that is already behind us is today's; the next one like it is tomorrow's.
    while at <= now:
        at += DAY
    if best is None or at < best[1]:
        best = (name, at)
if best:
    print(best[0], best[1], (best[1] - now) // 1000)
PY
)
  say "real adhan: the next computed prayer is ${NAME:-none} at ${AT:-0}, ${DELTA:-0}s from now on the device clock"
  if [ -z "${AT:-}" ]; then
    say "real adhan: the app printed no prayer ahead of the device clock"
    exit 0
  fi
  if [ "$DELTA" -le 240 ]; then
    break
  fi
  # The sun crosses a degree of longitude in four minutes, so moving east by (delta - 120)/240
  # degrees brings this prayer to about two minutes from now.
  LON=$(python3 - "$LON" "$DELTA" <<'PY'
import sys
lon = float(sys.argv[1]) + (int(sys.argv[2]) - 120) / 240.0
while lon > 180:
    lon -= 360
while lon < -180:
    lon += 360
print(f"{lon:.4f}")
PY
)
  say "real adhan: moving the place east to longitude $LON and asking the app again"
done

say "real adhan: planting the place for good at longitude $LON"
TIMES=$(plant "$LON")
echo "computed times: ${TIMES:-none}" >> "$OUT"
NOW=$(device_now_ms)
read -r NAME AT DELTA < <(python3 - "$TIMES" "$NOW" <<'PY'
import sys
times = sys.argv[1].split()
now = int(sys.argv[2])
DAY = 86400000
best = None
for item in times:
    if "@" not in item:
        continue
    name, at = item.split("@", 1)
    try:
        at = int(at)
    except ValueError:
        continue
    while at <= now:
        at += DAY
    if best is None or at < best[1]:
        best = (name, at)
if best:
    print(best[0], best[1], (best[1] - now) // 1000)
PY
)
say "real adhan: the next computed prayer is ${NAME:-none} at ${AT:-0}, ${DELTA:-0}s from now"

adb shell dumpsys alarm 2>/dev/null | grep -i "ramadanplus" | head -8 >> "$OUT" || true

adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
say "real adhan: app closed, screen off; waiting for the computed time"

# The log names the prayer in English (Fajr) while the times are printed in Arabic (الفجر), so the
# check looks for the line itself rather than for the name it was given.
WAITED=0
RANG=""
while [ "$WAITED" -lt 420 ]; do
  sleep 20
  WAITED=$((WAITED + 20))
  RANG=$(adb logcat -d 2>/dev/null | grep -E "adhan for [A-Za-z]+ posted" | tail -1)
  if [ -n "$RANG" ]; then
    break
  fi
done

adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
sleep 2
adb shell dumpsys notification --noredact > /tmp/notif-real.txt 2>/dev/null || true
adb shell dumpsys audio > /tmp/audio-real.txt 2>/dev/null || true
adb logcat -d 2>/dev/null | grep -F "RamadanPlusAdhan" | tail -8 >> "$OUT" || true

if [ -n "$RANG" ]; then
  say "real adhan: the schedule rang -> $RANG"
else
  say "real adhan: no prayer alarm rang within seven minutes of the computed time"
  adb shell dumpsys alarm 2>/dev/null | grep -i "ramadanplus" | head -8 >> "$OUT" || true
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
