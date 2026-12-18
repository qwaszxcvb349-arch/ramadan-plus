#!/usr/bin/env bash
# The repeating dhikr after a reboot.
#
# A reminder that dies when the phone restarts is worse than no reminder: it teaches the person they
# can trust it and then stops. So: set the interval, reboot, and check the alarm was put back at boot
# and that the next ring happens with the app never opened.
#
# Two things this script now says out loud instead of assuming, because a silent assumption here is
# what made the last two runs look like a product bug:
#   - whether the exact-alarm grant is still there after the restart, which decides whether the alarm
#     the boot receiver armed is exact or one Android may push back by a quarter of an hour;
#   - what the system was holding for the app at the moment the ring was due, so a miss points at the
#     alarm rather than at the log line being grepped for.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-repeat-reboot.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

# The exact-alarm permission is what a person taps allow on. The emulator does not have it, and
# without it Android is free to delay every alarm - so the timing checks grant it first, exactly as
# the app asks for it on a real phone.
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
say "reboot: exact-alarm grant before the restart: $(adb shell appops get "$PKG" SCHEDULE_EXACT_ALARM 2>/dev/null | tr -d '\r' | tr '\n' ' ')"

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

# A restart clears the app-op for some builds, and an alarm armed without it is inexact - which is
# exactly the kind of delay that looks like "it never rang". Say what it is, then put it back.
AFTER=$(adb shell appops get "$PKG" SCHEDULE_EXACT_ALARM 2>/dev/null | tr -d '\r' | tr '\n' ' ')
say "reboot: exact-alarm grant after the restart: ${AFTER:-none}"
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
say "reboot: exact-alarm grant re-applied: $(adb shell appops get "$PKG" SCHEDULE_EXACT_ALARM 2>/dev/null | tr -d '\r' | tr '\n' ' ')"

say "reboot: what the system is holding for the app now"
adb shell dumpsys alarm 2>/dev/null | grep -A2 "DhikrVoiceReceiver" | head -12 >> "$OUT" || true

say "reboot: waiting nine minutes for the next ring without opening the app"
RANG=""
WAITED=0
while [ "$WAITED" -lt 540 ]; do
  sleep 30
  WAITED=$((WAITED + 30))
  RANG=$(adb logcat -d 2>/dev/null | grep -F "repeating dhikr rang" | tail -1)
  if [ -n "$RANG" ]; then
    break
  fi
done

if [ -n "$RANG" ]; then
  say "reboot: it rang after the restart with the app closed"
  echo "$RANG" >> "$OUT"
else
  say "reboot: it did not ring after the restart"
  say "reboot: what the system was holding for the app when the ring was due"
  adb shell dumpsys alarm 2>/dev/null | grep -B1 -A2 "DhikrVoiceReceiver" | head -20 >> "$OUT" || true
  say "reboot: anything the app or the system said about starting the voice"
  adb logcat -d 2>/dev/null | grep -E "RamadanPlusDhikr|DhikrVoiceService|ForegroundService|Background start|BackgroundService" | tail -12 >> "$OUT" || true
fi
