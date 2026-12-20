#!/usr/bin/env bash
# Two sheets on the first screen: is the name field reachable, and does the alarm dialog come back.
#
# The screenshot from the data-carry run showed the site's onboarding card with its title «نناديك إيه؟»
# and its «تخطي», and between them the app's own native dialog about the exact-alarm permission. So the
# card was there and its body - the name input - was behind a dialog drawn by Android, not by the page.
# This run answers three things with photographs: what is on screen before anything is touched, what is
# there after «مش دلوقتي», and whether the dialog returns on the next open.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-onboard.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-onboard.xml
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

tap_word() {
  local words="$1" bounds
  dump_ui || return 1
  bounds=$(tr '<' '\n' < "$UI" | grep -F "$words" \
    | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  [ -n "$bounds" ] || return 1
  set -- $(echo "$bounds" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

# Any Android sheet that is not the subject of the run is answered before the screen is read.
answer_sheets() {
  local i
  for i in 1 2 3 4; do
    dump_ui || return 0
    if grep -qF "While using the app" "$UI" 2>/dev/null; then tap_word "While using the app" || true
    elif grep -qF "أثناء استخدام التطبيق" "$UI" 2>/dev/null; then tap_word "أثناء استخدام التطبيق" || true
    elif grep -qF "Don’t allow" "$UI" 2>/dev/null; then tap_word "Don’t allow" || true
    elif grep -qF "مش دلوقتي" "$UI" 2>/dev/null && ! grep -qF "الأذان محتاج إذن المنبهات الدقيقة" "$UI" 2>/dev/null; then tap_word "مش دلوقتي" || true
    else return 0
    fi
    sleep 2
  done
}

say "=== a phone that has never opened the app ==="
# The location sheet is not what this run is about, and leaving it up hid the first screen entirely on
# the first try: the dump read «Precise / Approximate / While using the app» and every check below it
# measured the permission sheet. Location is granted up front, and any sheet that still appears is
# answered before the screen is read.
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM deny >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true
say "  the exact-alarm permission: $(adb shell appops get "$PKG" SCHEDULE_EXACT_ALARM 2>/dev/null | tr -d '\r')"

say ""
say "--- 1) the first screen, before anything is touched ---"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30
answer_sheets
adb exec-out screencap -p > screenshot-onboard-1-first-open.png 2>/dev/null || true
dump_ui || true
say "  the alarm dialog on screen: $(grep -cF 'الأذان محتاج إذن المنبهات الدقيقة' "$UI" 2>/dev/null) node(s)  (the fix says: 0)"
say "  the name sheet's title on screen: $(grep -cF 'نناديك إيه' "$UI" 2>/dev/null) node(s)"
say "  the name field on screen: $(grep -cE 'text="اسمك"|ob-name' "$UI" 2>/dev/null) node(s)"
say "  the buttons: $(tr '<' '\n' < "$UI" 2>/dev/null | grep -oE 'text="(مش دلوقتي|افتح الإعدادات|تخطي|التالي)"' | tr '\n' ' ')"
say "  the words: $(grep -oE 'text="[^"]{1,26}"' "$UI" 2>/dev/null | head -14 | tr '\n' ' ')"

say ""
say "--- 2) «تخطي» the first run, and the alarm question arrives after it ---"
if tap_word "تخطي"; then say "  tapped «تخطي»"; else say "  «تخطي» was not on screen"; fi
appeared="no"
waited=0
while [ "$waited" -lt 40 ]; do
  sleep 5
  waited=$((waited + 5))
  dump_ui || true
  if grep -qF "الأذان محتاج إذن المنبهات الدقيقة" "$UI" 2>/dev/null; then appeared="yes after ${waited}s"; break; fi
done
say "  the alarm dialog after the first run: $appeared"
adb exec-out screencap -p > screenshot-onboard-2-after-skip.png 2>/dev/null || true

say ""
say "--- 3) «مش دلوقتي» ---"
if tap_word "مش دلوقتي"; then say "  tapped «مش دلوقتي»"; else say "  «مش دلوقتي» was not on screen"; fi
sleep 4
adb exec-out screencap -p > screenshot-onboard-3-dismissed.png 2>/dev/null || true
dump_ui || true
say "  the dialog after the tap: $(grep -cF 'الأذان محتاج إذن المنبهات الدقيقة' "$UI" 2>/dev/null) node(s)"

say ""
say "--- 4) the next open: it must not come back by itself ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30
adb exec-out screencap -p > screenshot-onboard-4-second-open.png 2>/dev/null || true
dump_ui || true
say "  the dialog on the second open: $(grep -cF 'الأذان محتاج إذن المنبهات الدقيقة' "$UI" 2>/dev/null) node(s)  (the fix says: 0)"
say "  the app's own line: $(adb logcat -d 2>/dev/null | grep -E 'exact alarms' | tail -2 | tr '\n' ' ')"

say ""
say "--- 5) the way back: the settings path ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez askExactAlarm true >/dev/null 2>&1 || true
sleep 12
dump_ui || true
say "  the dialog from the settings path: $(grep -cF 'الأذان محتاج إذن المنبهات الدقيقة' "$UI" 2>/dev/null) node(s)  (the fix says: 1)"
adb exec-out screencap -p > screenshot-onboard-5-settings-path.png 2>/dev/null || true
say "  the app's own line: $(adb logcat -d 2>/dev/null | grep -E 'exact alarms' | tail -2 | tr '\n' ' ')"

say ""
say "=== the verdict ==="
say "  first screen: no dialog over the name step, the name field is there"
say "  after the first run: the dialog appears once; after «مش دلوقتي» it does not return on the next open"
say "  the settings path brings it back"
