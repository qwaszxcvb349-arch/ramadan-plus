#!/usr/bin/env bash
# The adhan armed by the page, with nothing planted.
#
# Every other check in this repository plants a place with a shell hook, and that is exactly how a dead
# bridge went unnoticed for a day: the alarms were armed by the hook, not by the page. This one refuses
# every hook. The app is opened the way a person opens it, the page picks its own city from the phone's
# position, sends its schedule over the bridge, and the app answers with the times it computed and the
# alarms it armed. Then the phone is restarted and the same alarms have to come back without the app
# being opened.
#
# What counts as passing, in order:
#   1. "adhan: the page sent a schedule" and "adhan: angles ... scheduled=N" with N above zero, from a
#      launch that carried no extras at all.
#   2. dumpsys alarm holds AdhanReceiver alarms for the next days.
#   3. after a restart: "boot: rescheduled N adhan alarms" with N above zero.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-bridge-real.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

# A clean app, because every other script in this run plants a place with a shell hook, and a place
# left in the app's own storage makes "the alarms came back after the restart" true for the wrong
# reason. The clear also takes the page's cache, so the launch below is a first launch in every sense.
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
sleep 2

# The two permissions a person would tap allow on, so the run tests the bridge and not the dialogs.
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true

# A real phone has a position. The emulator does not unless it is told, and a page with no fix has no
# city to compute for - which would look like a dead bridge while the bridge is fine. This sets the
# emulator's own GPS, not the app's place: nothing is planted inside the app.
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true
sleep 2

say "--- a plain launch: no extras, no planted place, no test hook ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 40
# A first launch with a fresh cache has more to fetch than a warm one; give the page a second window
# before calling it a miss.
if ! adb logcat -d 2>/dev/null | grep -qF "adhan: angles"; then
  say "  no schedule in the first forty seconds; giving the page another forty"
  sleep 40
fi

say "  the page talking to the app:"
adb logcat -d 2>/dev/null | grep -E "adhan: the page sent|adhan: angles|adhan: the schedule has no place|adhan: no place" | tail -4 >> "$OUT" || true

SCHEDULED=$(adb logcat -d 2>/dev/null | grep -oE "adhan: angles .*scheduled=[0-9]+" | tail -1 | grep -oE "scheduled=[0-9]+" | cut -d= -f2)
if [ -n "${SCHEDULED:-}" ] && [ "$SCHEDULED" -gt 0 ]; then
  say "  the page's schedule reached the app and it armed $SCHEDULED alarms"
else
  say "  no schedule from the page reached the app (scheduled=${SCHEDULED:-none})"
fi

say "  the times the app computed for the city the page picked:"
adb logcat -d 2>/dev/null | grep -F "times: " | tail -1 >> "$OUT" || true

ALARMS=$(adb shell dumpsys alarm 2>/dev/null | grep -c "com.ramadanplus.web/.AdhanReceiver")
say "  alarms the system holds for the app now: $ALARMS"

say "  what the bridge looks like from the page's side:"
adb logcat -d 2>/dev/null | grep -F "page state=" | tail -1 >> "$OUT" || true
adb exec-out screencap -p > screenshot-bridge-1-armed.png 2>/dev/null || true

say ""
say "--- a restart: the alarms have to come back without the app being opened ---"
adb reboot >/dev/null 2>&1 || true
adb wait-for-device >/dev/null 2>&1 || true
sleep 50
BOOT=$(adb logcat -d 2>/dev/null | grep -F "boot: rescheduled" | tail -1)
echo "boot: ${BOOT:-no line}" >> "$OUT"
BOOT_N=$(echo "${BOOT:-}" | grep -oE "rescheduled [0-9]+" | grep -oE "[0-9]+")
if [ -n "${BOOT_N:-}" ] && [ "$BOOT_N" -gt 0 ]; then
  say "  after the restart the app put $BOOT_N adhan alarms back, without being opened"
else
  say "  after the restart no adhan alarm came back (rescheduled=${BOOT_N:-none})"
fi
AFTER=$(adb shell dumpsys alarm 2>/dev/null | grep -c "com.ramadanplus.web/.AdhanReceiver")
say "  alarms the system holds after the restart: $AFTER"
adb exec-out screencap -p > screenshot-bridge-2-after-reboot.png 2>/dev/null || true

say ""
say "--- the verdict ---"
if [ -n "${SCHEDULED:-}" ] && [ "$SCHEDULED" -gt 0 ] && [ -n "${BOOT_N:-}" ] && [ "$BOOT_N" -gt 0 ]; then
  say "  the page armed the adhan by itself, and the restart put it back"
else
  say "  not proven: the page's schedule did not reach the app, or the restart did not put it back"
fi
