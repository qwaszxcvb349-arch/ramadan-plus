#!/usr/bin/env bash
# The mushaf with no network: does a surah open and show its verses, or does the screen say it cannot.
#
# The reading view is drawn from the surah's own verses, which the page fetches; the app ships no copy
# of the Quran (that was a decision, not an accident: 604 pages is not an APK's business). So the
# question this answers is not "is the Quran in the app" but "what does a person see when they open a
# surah with the phone offline", and the answer is read off the screen, not assumed.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-mushaf.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-mushaf.xml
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

say "=== the mushaf with the phone offline ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true

# One online launch, so the page's own worker has the shell: without it there is nothing to open and
# the test would be measuring the install, not the offline behaviour.
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
waited=0
while [ "$waited" -lt 80 ]; do
  sleep 4
  waited=$((waited + 4))
  adb logcat -d 2>/dev/null | grep -qF "page-finished" && break
done
# The worker needs its own time to cache the shell, and a launch cut short of that leaves nothing to
# open offline - the first version of this script did exactly that and photographed the app's own
# offline page instead of the site.
cached=""
waited=0
while [ "$waited" -lt 120 ]; do
  cached=$(adb logcat -d 2>/dev/null | grep -F 'page state=' | tail -1)
  case "$cached" in
    *'shell-'*) break;;
  esac
  sleep 5
  waited=$((waited + 5))
done
say "  the first launch: $cached"
# A shell name in the log is not the whole shell on disk: the worker stores files one by one, and the
# round of 19 Dec cut the network at that moment and measured an empty cache instead of the app.
if [ "$waited" -ge 120 ]; then
  say "  the worker never reported a shell cache in two minutes"
fi
sleep 30
say "  the worker, once it settled: $(adb logcat -d 2>/dev/null | grep -F 'page state=' | tail -1)"

adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 4
say "  the phone is offline: $(adb shell settings get global airplane_mode_on)"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 18
adb exec-out screencap -p > screenshot-mushaf-1-offline-home.png 2>/dev/null || true
landed=$(adb logcat -d 2>/dev/null | grep -F 'page-finished url=' | tail -1)
say "  the offline launch landed on: ${landed:-nothing reported}"
say "  what the app said about the failed load:"
adb logcat -d 2>/dev/null | grep -E "page error|offline page|page-finished url=|page started url=|watchdog:" | tail -10 | sed 's/^/    /' >> "$OUT" || true
settle
if grep -qF "Webpage not available" "$UI" 2>/dev/null || grep -qF "net::ERR_" "$UI" 2>/dev/null; then
  say "  the screen is the browser's own error page, not the app: $(grep -oE 'net::ERR_[A-Z_]+' "$UI" | head -1)"
  adb exec-out screencap -p > screenshot-mushaf-0-browser-error.png 2>/dev/null || true
  # The app's own reload, once: an error page that clears on the second try is a different problem
  # from one that stays.
  adb shell am start -n "$PKG/.MainActivity" --ez reloadPage true >/dev/null 2>&1 || true
  sleep 20
  settle
  adb exec-out screencap -p > screenshot-mushaf-0b-after-reload.png 2>/dev/null || true
  say "  after one reload: $(adb logcat -d 2>/dev/null | grep -F 'page state=' | tail -1)"
fi

# A permission dialog is in front of the page on a fresh install; it is not part of the question, so
# it is answered before anything is tapped.
if dump_ui && grep -qF "مش دلوقتي" "$UI"; then
  tap_words "مش دلوقتي" || true
  say "  a permission dialog was answered with «مش دلوقتي»"
  sleep 3
  dump_ui || true
fi

settle
if dump_ui && tap_words "قرآن"; then
  say "  the Quran tab was tapped"
else
  say "  the Quran tab was not in the view tree"
fi
sleep 6
adb exec-out screencap -p > screenshot-mushaf-2-quran-offline.png 2>/dev/null || true
say "  what the Quran screen shows offline:"
grep -oE 'text="[^"]{1,40}"' "$UI" 2>/dev/null | head -14 | sed 's/^/    /' >> "$OUT" || true

opened=""
settle
if dump_ui; then
  for name in "الفاتحة" "البقرة" "يس"; do
    if tap_words "$name"; then opened="$name"; break; fi
  done
fi
if [ -n "$opened" ]; then
  say "  a surah was opened from the list: $opened"
  sleep 10
else
  say "  no surah in the list could be tapped"
fi
adb exec-out screencap -p > screenshot-mushaf-3-surah-offline.png 2>/dev/null || true
dump_ui || true

say "  what the reading screen shows:"
grep -oE 'text="[^"]{1,60}"' "$UI" 2>/dev/null | head -20 | sed 's/^/    /' >> "$OUT" || true

has_ayah=""
for fragment in "بِسْمِ اللَّهِ" "بسم الله الرحمن" "الْحَمْدُ لِلَّهِ" "الحمد لله رب"; do
  if grep -qF "$fragment" "$UI" 2>/dev/null; then has_ayah="$fragment"; break; fi
done
error_line=$(grep -oE 'text="[^"]{0,60}(مش قادر|مش شغال|تعذر|حاول تاني)[^"]{0,40}"' "$UI" 2>/dev/null | head -1 || true)

adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb logcat -d 2>/dev/null | grep -E "RamadanPlusApp|chromium.*ERR_|net::" | tail -8 | sed 's/^/    /' >> "$OUT" || true

say ""
say "=== the verdict ==="
if [ -n "$has_ayah" ]; then
  say "  the mushaf opens offline and shows verses (matched «$has_ayah»)"
elif [ -n "$error_line" ]; then
  say "  the mushaf does not open offline, and the screen says so: $error_line"
else
  say "  not proven: no verse text and no error sentence was found on the reading screen"
fi
