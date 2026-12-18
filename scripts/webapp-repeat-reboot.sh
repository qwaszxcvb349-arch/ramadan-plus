#!/usr/bin/env bash
# The repeating dhikr after a reboot.
#
# A reminder that dies when the phone restarts is worse than no reminder: it teaches the person they
# can trust it and then stops. So: set the interval, reboot, and check the alarm was put back at boot
# and that the next ring happens with the app never opened.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-repeat-reboot.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

# The exact-alarm permission is what a person taps allow on. The emulator does not have it, and
# without it Android is free to delay every alarm - so the timing checks grant it first, exactly as
# the app asks for it on a real phone.
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true

adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei repeatInSeconds 300 >/dev/null 2>&1 || true
sleep 8
if adb logcat -d 2>/dev/null | grep -qF "test repeating dhikr in 300s placed=true"; then
  say "reboot: the interval was armed before the restart"
else
  say "reboot: the interval was never armed"
  exit 1
fi

say "reboot: restarting the emulator"
adb reboot >/dev/null 2>&1 || true
adb wait-for-device >/dev/null 2>&1 || true
sleep 45

BOOT=$(adb logcat -d 2>/dev/null | grep -F "boot: repeating dhikr re-armed" | tail -1)
echo "boot: ${BOOT:-no line}" >> "$OUT"
if [ -n "$BOOT" ] && echo "$BOOT" | grep -qF "re-armed=true"; then
  say "reboot: the interval was put back at boot"
else
  say "reboot: the interval was not put back at boot"
fi

say "reboot: waiting eight minutes for the next ring without opening the app"
sleep 480
if adb logcat -d 2>/dev/null | grep -qF "repeating dhikr rang"; then
  say "reboot: it rang after the restart with the app closed"
  adb logcat -d 2>/dev/null | grep -F "repeating dhikr rang" | tail -2 >> "$OUT" || true
else
  say "reboot: it did not ring after the restart"
fi
