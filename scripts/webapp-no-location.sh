#!/usr/bin/env bash
# The app when the person says no to the position.
#
# Ahmed refuses permissions often, and the spec says the app has to work anyway: the prayer times come
# from a city the person picks (or a default), the adhan still rings, and the app says in Arabic that it
# needs a city. What must not happen: the app keeps hunting for the position, or sits there with empty
# numbers and no explanation.
#
# The check, in order: take the permission away, open the app, answer «Don't allow» on the dialog, then
# look at what the screen says, whether any prayer time is shown, and whether an adhan is armed.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-no-location.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

W=1080; H=2400
UI=/tmp/ui_noloc.xml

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

say "--- taking the position away, as a person who taps «Don't allow» ---"
adb shell pm revoke "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm revoke "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
say "  the app's location permission now: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -E "ACCESS_(FINE|COARSE)_LOCATION" | head -2 | tr -d '\r' | tr '\n' ' ')"

adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 22

if dump_ui && grep -q "Don.t allow" "$UI" 2>/dev/null; then
  if tap_words "Don’t allow"; then
    say "  the dialog was answered with «Don't allow»"
  else
    say "  the dialog was on the screen and the answer could not be tapped"
  fi
  sleep 6
else
  say "  no location dialog appeared at all"
fi

say ""
say "--- what the app shows with no position ---"
adb exec-out screencap -p > screenshot-noloc-1-home.png 2>/dev/null || true
if dump_ui; then
  say "  the words on the screen:"
  grep -oE 'text="[^"]{2,80}"' "$UI" 2>/dev/null | head -18 | sed 's/^/    /' >> "$OUT" || true
else
  say "  the screen's hierarchy could not be read (the page keeps a countdown running)"
fi

say ""
say "--- the app's own answer: the times it computed, and what it says about a city ---"
adb shell am start -n "$PKG/.MainActivity" --ez dumpTimes true >/dev/null 2>&1 || true
sleep 12
adb logcat -d 2>/dev/null | grep -E "times: |rearm: |no place|no city" | tail -4 >> "$OUT" || true
say "  the alarms the system holds for the app:"
adb shell dumpsys alarm 2>/dev/null | grep -c "com.ramadanplus.web/.AdhanReceiver" | sed 's/^/    adhan alarms: /' >> "$OUT" || true

say ""
say "--- does it say, in Arabic, that it needs a city? ---"
if dump_ui; then
  if grep -qE "اختار|مدينتك|المدينة|موقعك" "$UI" 2>/dev/null; then
    say "  yes: one of the screen's lines asks for the city"
    grep -oE 'text="[^"]{2,80}"' "$UI" 2>/dev/null | grep -E "اختار|مدينتك|المدينة|موقعك" | head -4 | sed 's/^/    /' >> "$OUT" || true
  else
    say "  no line on the screen asks for the city"
  fi
fi

say ""
say "--- the prayer times card, in a frame ---"
adb exec-out screencap -p > screenshot-noloc-2-times.png 2>/dev/null || true
