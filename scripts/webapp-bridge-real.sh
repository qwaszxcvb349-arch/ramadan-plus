#!/usr/bin/env bash
# The adhan armed by the page, with nothing planted - in both of the ways a person starts the app.
#
# Every other check in this repository plants a place with a shell hook, and that is exactly how a dead
# bridge went unnoticed for a day: the alarms were armed by the hook, not by the page. This one plants
# nothing in the app. It runs the two first launches that matter:
#
#   A. the position allowed: the page takes the phone's position, computes for it, sends the schedule;
#   B. the position refused: the page falls back to its own city and still sends that schedule.
#
# In both: the app has to answer with the times it computed and the alarms it armed ("scheduled=N" with
# N above zero), the system has to hold AdhanReceiver alarms, and a restart has to put them back
# without the app being opened.
#
# Each case starts from `pm clear`, because a place left behind by an earlier script would make the
# restart check pass for the wrong reason.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-bridge-real.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

W=1080; H=2400
UI=/tmp/ui_bridge.xml

dump_ui() {
  local i
  for i in 1 2 3 4 5; do
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > "$UI" || true
    if grep -q 'text="[^"]' "$UI" 2>/dev/null; then return 0; fi
    sleep 2
  done
  return 1
}

tap_words() {
  local words="$1" bounds
  bounds=$(tr '<' '\n' < "$UI" | grep -F "text=\"$words\"" \
    | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  [ -n "$bounds" ] || return 1
  set -- $(echo "$bounds" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

# One case: <label> <allowed|denied>
run_case() {
  local label="$1" mode="$2"
  say ""
  say "=== $label ==="
  adb shell pm clear "$PKG" >/dev/null 2>&1 || true
  sleep 2
  adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
  adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
  adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
  if [ "$mode" = "allowed" ]; then
    adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
    adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
    # The emulator's own position, which a phone would have. Nothing is planted inside the app.
    adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true
  else
    adb shell pm revoke "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
    adb shell pm revoke "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
  fi
  sleep 2

  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
  sleep 30

  if [ "$mode" = "denied" ] && dump_ui && grep -q "Don.t allow" "$UI" 2>/dev/null; then
    if tap_words "Don’t allow"; then
      say "  answered the position dialog with «Don't allow»"
    else
      say "  the position dialog was there and the answer could not be tapped"
    fi
    sleep 6
  fi

  # A first launch with a fresh cache has more to fetch than a warm one; the page is given a second
  # window before the schedule is called missing.
  local waited=30
  while [ "$waited" -lt 100 ]; do
    if adb logcat -d 2>/dev/null | grep -qF "adhan: angles"; then break; fi
    sleep 10
    waited=$((waited + 10))
  done

  say "  the build the page is on: $(adb logcat -d 2>/dev/null | grep -F 'page state=' | tail -1 | sed 's/.*page state=//')"
  say "  whether the page called the bridge at all:"
  adb logcat -d 2>/dev/null | grep -F "bridge: setSchedule called" | tail -3 | sed 's/^/    /' >> "$OUT" || true
  say "  the page talking to the app:"
  adb logcat -d 2>/dev/null | grep -E "adhan: the page sent|adhan: angles|adhan: the schedule has no place" | tail -3 | sed 's/^/    /' >> "$OUT" || true
  say "  the app's own lines:"
  adb logcat -d 2>/dev/null | grep -E "RamadanPlusApp|RamadanPlusAdhan" | tail -40 | sed 's/^/    /' >> "$OUT" || true
  say "  the times the app computed:"
  adb logcat -d 2>/dev/null | grep -F "times: " | tail -1 | sed 's/^/    /' >> "$OUT" || true

  local scheduled alarms
  scheduled=$(adb logcat -d 2>/dev/null | grep -oE "scheduled=[0-9]+" | tail -1 | cut -d= -f2)
  alarms=$(adb shell dumpsys alarm 2>/dev/null | grep -c "com.ramadanplus.web/.AdhanReceiver")
  say "  the app armed (scheduled=${scheduled:-none}); the system holds $alarms adhan alarms"
  adb exec-out screencap -p > "screenshot-bridge-${mode}-1-armed.png" 2>/dev/null || true

  say "  restarting the phone"
  adb reboot >/dev/null 2>&1 || true
  adb wait-for-device >/dev/null 2>&1 || true
  sleep 55
  local boot boot_n after
  boot=$(adb logcat -d 2>/dev/null | grep -F "boot: rescheduled" | tail -1)
  echo "  boot: ${boot:-no line}" >> "$OUT"
  boot_n=$(echo "${boot:-}" | grep -oE "rescheduled [0-9]+" | grep -oE "[0-9]+")
  after=$(adb shell dumpsys alarm 2>/dev/null | grep -c "com.ramadanplus.web/.AdhanReceiver")
  say "  after the restart: rescheduled=${boot_n:-none}, the system holds $after adhan alarms"
  adb exec-out screencap -p > "screenshot-bridge-${mode}-2-after-reboot.png" 2>/dev/null || true

  if [ -n "${scheduled:-}" ] && [ "$scheduled" -gt 0 ] && [ "$alarms" -gt 0 ] && [ -n "${boot_n:-}" ] && [ "$boot_n" -gt 0 ]; then
    say "  RESULT $mode: the page armed the adhan by itself, and the restart put it back"
  else
    say "  RESULT $mode: not proven (scheduled=${scheduled:-none}, alarms before=$alarms, rescheduled after=${boot_n:-none})"
  fi
}

run_case "A. the position allowed" allowed
run_case "B. the position refused" denied

say ""
say "=== the verdict ==="
if grep -q "RESULT allowed: the page armed" "$OUT" && grep -q "RESULT denied: the page armed" "$OUT"; then
  say "  both cases pass"
elif grep -q "RESULT allowed: the page armed" "$OUT"; then
  say "  the allowed case passes; the refused case does not"
elif grep -q "RESULT denied: the page armed" "$OUT"; then
  say "  the refused case passes; the allowed case does not"
else
  say "  neither case is proven"
fi
