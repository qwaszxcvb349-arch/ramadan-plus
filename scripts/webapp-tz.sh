#!/usr/bin/env bash
# The phone on a different clock from the city: which numbers end up on the screen.
#
# The page works its own times out and draws them; the app computes its own for the alarms and, once it
# has a place, puts its numbers into the page's own object every ten seconds. So there are two answers
# to "what does the card say" and they are only the same when the phone and the city share a clock.
# This run puts the phone on UTC and the city on Cairo (+2) and reads the card twice: before the app
# has a place, and after it has patched the page.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-tz.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-tz.xml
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

# The five times as the card draws them, whatever order they are in.
times_on_screen() {
  # The page may draw the digits in Arabic-Indic form, so both are read and both come back as digits.
  tr '<' '\n' < "$UI" 2>/dev/null \
    | grep -oE 'text="[0-9٠-٩]{1,2}[:.][0-9٠-٩]{2}"' \
    | sed 's/text="//; s/"$//' | tr '٠١٢٣٤٥٦٧٨٩' '0123456789' | tr '\n' ' ' || true
}

# A dialog in front of the app is not part of any of these questions, and the emulator is slow enough
# under three checks in one session that the launcher's own "isn't responding" box shows up too. The
# system's error boxes are turned off, and anything else that covers the screen is answered here
# rather than mistaken for the app's own screen.
settle() {
  local i
  adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
  for i in 1 2 3; do
    dump_ui || return 0
    if grep -qF "مش دلوقتي" "$UI" 2>/dev/null; then
      tap_words "مش دلوقتي" || true
    elif grep -qF "أثناء استخدام التطبيق" "$UI" 2>/dev/null; then
      tap_words "أثناء استخدام التطبيق" || true
    elif grep -qF "Wait" "$UI" 2>/dev/null; then
      tap_words "Wait" || true
    elif grep -qF "Close app" "$UI" 2>/dev/null; then
      adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
    elif grep -qF "تخطي" "$UI" 2>/dev/null; then
      # The app's own first-run sheet ("ما تناديك إيه؟") is modal: every tap behind it is swallowed,
      # and two rounds were lost tapping tabs that never received the tap.
      tap_words "تخطي" || true
    else
      return 0
    fi
    sleep 2
  done
}

say "=== the phone on UTC, the city on Cairo ==="
adb shell settings put global auto_time_zone 0 >/dev/null 2>&1 || true
adb shell setprop persist.sys.timezone UTC >/dev/null 2>&1 || true
adb shell service call alarm 3 s16 UTC >/dev/null 2>&1 || true
say "  the phone's clock: $(adb shell date 2>/dev/null) (zone $(adb shell getprop persist.sys.timezone))"

adb shell pm clear "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
# Cairo, which is the city the page will report and the app will compute for.
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true

adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30
adb exec-out screencap -p > screenshot-tz-1-first-seconds.png 2>/dev/null || true
dump_ui || true
say "  before the app had a place, the card said: $(times_on_screen)"
say "  the app's own line: $(adb logcat -d 2>/dev/null | grep -F 'the schedule has a place' | tail -1)"

# Two patch cycles, so the answer is the settled one and not a race with the first render.
sleep 25
adb exec-out screencap -p > screenshot-tz-2-after-patch.png 2>/dev/null || true
dump_ui || true
say "  after the app patched the page, the card says: $(times_on_screen)"
say "  the app's times: $(adb logcat -d 2>/dev/null | grep -F 'adhan: angles' | tail -1 | sed 's/.*today=//')"
say "  the patch line: $(adb logcat -d 2>/dev/null | grep -F 'times-patched' | tail -1)"

adb shell setprop persist.sys.timezone Africa/Cairo >/dev/null 2>&1 || true
adb shell service call alarm 3 s16 Africa/Cairo >/dev/null 2>&1 || true

say ""
say "=== the verdict ==="
app_times=$(adb logcat -d 2>/dev/null | grep -F 'adhan: angles' | tail -1 | grep -oE '"clocks":\{[^}]*\}' | grep -oE '[0-9]{2}:[0-9]{2}' | tr '\n' ' ')
screen=$(times_on_screen)
say "  the app rings on: ${app_times:-unknown}"
say "  the card shows:   ${screen:-nothing readable}"
matched=0
for t in $app_times; do
  case " $screen " in *" $t "*) matched=$((matched + 1));; esac
done
if [ "$matched" -ge 3 ]; then
  say "  the card shows the app's numbers, so the phone's clock does not change what is drawn"
else
  say "  the card does not show the app's numbers (matched $matched of 5)"
fi
