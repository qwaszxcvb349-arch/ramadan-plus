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

say "=== a phone that has never opened the app ==="
adb shell settings put global hide_error_dialogs 0 >/dev/null 2>&1 || true
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM deny >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true
say "  the exact-alarm permission: $(adb shell appops get "$PKG" SCHEDULE_EXACT_ALARM 2>/dev/null | tr -d '\r')"

adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30
adb exec-out screencap -p > screenshot-onboard-1-first-open.png 2>/dev/null || true
dump_ui || true
say "  the dialog's own title on screen: $(grep -cF 'الأذان محتاج إذن المنبهات الدقيقة' "$UI" 2>/dev/null) node(s)"
say "  the onboarding card's title on screen: $(grep -cF 'نناديك إيه' "$UI" 2>/dev/null) node(s)"
say "  the name field on screen: $(grep -cE 'text="اسمك"|resource-id="ob-name"' "$UI" 2>/dev/null) node(s)"
say "  the buttons on screen: $(tr '<' '\n' < "$UI" 2>/dev/null | grep -oE 'text="(مش دلوقتي|افتح الإعدادات|تخطي|التالي)"' | tr '\n' ' ')"
say "  the words on screen: $(grep -oE 'text="[^"]{1,26}"' "$UI" 2>/dev/null | head -14 | tr '\n' ' ')"

say ""
say "=== «مش دلوقتي» ==="
if tap_word "مش دلوقتي"; then say "  tapped «مش دلوقتي»"; else say "  «مش دلوقتي» was not on screen"; fi
sleep 4
adb exec-out screencap -p > screenshot-onboard-2-after-dismiss.png 2>/dev/null || true
dump_ui || true
say "  after it: the name field on screen: $(grep -cE 'text="اسمك"|resourceId="ob-name"|resource-id="ob-name"' "$UI" 2>/dev/null) node(s)"
say "  after it: the buttons on screen: $(tr '<' '\n' < "$UI" 2>/dev/null | grep -oE 'text="(تخطي|التالي|اسمك)"' | tr '\n' ' ')"
say "  after it: the words on screen: $(grep -oE 'text="[^"]{1,26}"' "$UI" 2>/dev/null | head -12 | tr '\n' ' ')"

say ""
say "=== the next open: does the dialog come back ==="
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25
adb exec-out screencap -p > screenshot-onboard-3-second-open.png 2>/dev/null || true
dump_ui || true
say "  the dialog on the second open: $(grep -cF 'الأذان محتاج إذن المنبهات الدقيقة' "$UI" 2>/dev/null) node(s)"
say "  the onboarding title on the second open: $(grep -cF 'نناديك إيه' "$UI" 2>/dev/null) node(s)"

say ""
say "=== the verdict ==="
say "  the three photographs and the node counts above answer whether the name field is reachable"
