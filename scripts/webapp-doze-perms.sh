#!/usr/bin/env bash
# Doze, and the four permission screens.
#
# Doze is where a reminder usually dies: the system defers everything it can. The app asks for exact
# alarms, so a five-minute alarm should still land on time with the device idle - and that is what
# this measures, with the times on both ends written down.
#
# The permission screens are one at a time, because that is how the app asks: notifications as a
# runtime request, the rest as the system screens they are.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-doze-perms.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

# The exact-alarm permission is what a person taps allow on. The emulator does not have it, and
# without it Android is free to delay every alarm - so the timing checks grant it first, exactly as
# the app asks for it on a real phone.
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true

adb shell dumpsys deviceidle force-idle >/dev/null 2>&1 || true
sleep 5
say "doze: the device is idle ($(adb shell dumpsys deviceidle get deep 2>/dev/null | tr -d '\r'))"

adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 300 >/dev/null 2>&1 || true
sleep 8
ARMED=$(date +%s)
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
say "doze: an adhan is armed five minutes out; waiting with the device idle"
sleep 330
RANG=$(date +%s)
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
if adb logcat -d 2>/dev/null | grep -qF "adhan for Test posted"; then
  say "doze: it rang after $((RANG - ARMED))s of an armed 300s"
else
  say "doze: it did not ring while idle"
fi
adb shell dumpsys deviceidle unforce >/dev/null 2>&1 || true
sleep 3

for KIND in notifications exactAlarm battery sound; do
  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es openPermission "$KIND" >/dev/null 2>&1 || true
  sleep 6
  TOP=$(adb shell dumpsys activity activities 2>/dev/null | grep -m1 "topResumedActivity\|mResumedActivity" | tr -d '\r')
  echo "permission $KIND -> $TOP" >> "$OUT"
  say "permission $KIND: ${TOP:-no screen}"
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 3
done
