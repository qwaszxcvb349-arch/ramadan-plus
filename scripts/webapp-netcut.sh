#!/usr/bin/env bash
# The network cut in the middle of using the app: what the person sees, and whether the app survives.
#
# Every other offline check turns the network off before the app opens, which is the easy case: the
# page is served from the worker's cache and nothing is half-loaded. This one cuts it while the app is
# open and being used, which is what happens on a metro or a lift, and then reads the screen and the
# log for what the app does about it.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-netcut.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-netcut.xml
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

say "=== the network cut while the app is open ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true

adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
waited=0
while [ "$waited" -lt 80 ]; do
  sleep 4
  waited=$((waited + 4))
  adb logcat -d 2>/dev/null | grep -qF "page-finished" && break
done
say "  the app is open and on: $(adb logcat -d 2>/dev/null | grep -F 'page state=' | tail -1)"

# Somewhere else in the app, then the network goes: the cut has to land while the person is moving,
# not while a page is loading.
settle
if dump_ui; then
  tap_words "أذكار" || tap_words "عبادات" || true
fi
sleep 5
adb exec-out screencap -p > screenshot-netcut-1-before.png 2>/dev/null || true
say "  before the cut, the screen shows:"
grep -oE 'text="[^"]{1,40}"' "$UI" 2>/dev/null | head -10 | sed 's/^/    /' >> "$OUT" || true

adb logcat -c >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 3
say "  the phone is offline: $(adb shell settings get global airplane_mode_on)"

# Moving around with nothing behind it: the Quran tab fetches its list, the dhikr tab is local, and the
# times screen is computed on the phone. One tap each, and what comes back is written down.
step=0
for tab in "قرآن" "عبادات" "الرئيسية"; do
  step=$((step + 1))
  settle
if dump_ui && tap_words "$tab"; then
    say "  tapped «$tab» with no network"
  else
    say "  «$tab» was not in the view tree"
  fi
  sleep 8
  adb exec-out screencap -p > "screenshot-netcut-2-step${step}.png" 2>/dev/null || true
  dump_ui || true
  say "  after «$tab» the screen shows:"
  grep -oE 'text="[^"]{1,50}"' "$UI" 2>/dev/null | head -8 | sed 's/^/    /' >> "$OUT" || true
done

say ""
say "  whether the app is still alive: $(adb shell pidof "$PKG" || echo 'no process')"
say "  what the app and the page said about the network:"
adb logcat -d 2>/dev/null | grep -E "RamadanPlusApp|net::ERR_|chromium|FATAL|AndroidRuntime" | tail -12 | sed 's/^/    /' >> "$OUT" || true
adb shell dumpsys activity activities 2>/dev/null | grep -E "mResumedActivity|topResumedActivity" | head -2 | sed 's/^/    /' >> "$OUT" || true

adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true

say ""
say "=== the verdict ==="
if adb shell pidof "$PKG" >/dev/null 2>&1; then
  say "  the app was still running after the cut; the screens above are what it showed"
else
  say "  the app died when the network was cut"
fi
if adb logcat -d 2>/dev/null | grep -q "FATAL EXCEPTION"; then
  say "  and the log carries a crash:"
  adb logcat -d 2>/dev/null | grep -A6 "FATAL EXCEPTION" | tail -10 | sed 's/^/    /' >> "$OUT" || true
else
  say "  no crash in the log"
fi
