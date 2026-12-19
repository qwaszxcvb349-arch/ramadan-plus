#!/usr/bin/env bash
# The Quran text with no network, inside the app: is a surah readable from what the phone stored.
#
# The reading view fetches a surah's verses, and the site now also keeps a text pack. Neither is on the
# phone until it has been downloaded once, so this run does what a person does: open the Quran online,
# let the pack finish, then cut the network and open a surah. The answer is the verses on the screen,
# and - when they are not there - the exact sentence the screen shows instead.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-quran-offline.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-quran.xml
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

settle() {
  local i
  adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
  for i in 1 2 3; do
    dump_ui || return 0
    if grep -qF "مش دلوقتي" "$UI" 2>/dev/null; then tap_words "مش دلوقتي" || true
    elif grep -qF "أثناء استخدام التطبيق" "$UI" 2>/dev/null; then tap_words "أثناء استخدام التطبيق" || true
    elif grep -qF "تخطي" "$UI" 2>/dev/null; then tap_words "تخطي" || true
    else return 0
    fi
    sleep 2
  done
}

# The bottom bar's «قرآن» does not always take a tap on its label, so the label is tried first and the
# place of the tab itself second. A screen that did not change is not a screen that opened.
open_quran() {
  dump_ui || return 1
  tap_words "قرآن" || true
  sleep 5
  dump_ui || true
  if grep -qF "القرآن" "$UI" 2>/dev/null; then return 0; fi
  adb shell input tap $(( 719 * 64 / 100 )) $(( 1598 * 92 / 100 )) >/dev/null 2>&1 || true
  sleep 5
  dump_ui || true
  grep -qF "القرآن" "$UI" 2>/dev/null
}

say "=== the Quran text with no network ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true

# ---------------------------------------------------------------- online: the Quran, and its pack
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
waited=0
while [ "$waited" -lt 120 ]; do
  sleep 5
  waited=$((waited + 5))
  adb logcat -d 2>/dev/null | grep -qF "load: finished" && break
done
settle
say "  the app is up: $(adb logcat -d 2>/dev/null | grep -F 'load: finished' | tail -1)"

# The app asks the page for the bundle itself as soon as the site finishes loading, so the wait is on
# the app's own lines: `offline: mushaf bundle asked` and then `offline: mushaf bundle 4/4`.
say "  the app and the bundle:"
adb logcat -d 2>/dev/null | grep -F "offline: mushaf bundle" | tail -4 | sed 's/^/    /' >> "$OUT" || true
progress=""
waited=0
while [ "$waited" -lt 240 ]; do
  sleep 10
  waited=$((waited + 10))
  progress=$(adb logcat -d 2>/dev/null | grep -F "offline: mushaf bundle" | tail -1)
  case "$progress" in
    *"bundle 4/4"*|*"bundle 3/3"*) break;;
  esac
done
say "  the bundle after waiting ${waited}s: ${progress:-no line from the app at all}"
adb exec-out screencap -p > screenshot-quran-0-home-online.png 2>/dev/null || true

if open_quran; then
  say "  opened the Quran tab"
else
  say "  the Quran tab did not open (tried its label and its place)"
fi
sleep 6
dump_ui || true
say "  the Quran screen, first look:"
grep -oE 'text="[^"]{1,60}"' "$UI" 2>/dev/null | head -12 | sed 's/^/    /' >> "$OUT" || true
say "  the cache: $(adb logcat -d 2>/dev/null | grep -F 'offline: cache ready' | tail -1)"
adb exec-out screencap -p > screenshot-quran-1-online.png 2>/dev/null || true

# ---------------------------------------------------------------- the reading view, online, as the baseline
# The Quran screen is a hub now: «اقرأ — ابدأ من صفحة ١» opens the reading view, and «المصحف» is the
# page-based one. The surah list is not on this screen, so the run opens the reading view itself.
if dump_ui && tap_words "اقرأ — ابدأ من صفحة ١"; then
  say "  opened the reading view online («اقرأ — ابدأ من صفحة ١»)"
elif dump_ui && tap_words "المصحف"; then
  say "  opened «المصحف» online"
else
  say "  neither the reading view nor «المصحف» was on the screen"
fi
sleep 12
adb exec-out screencap -p > screenshot-quran-2-online-surah.png 2>/dev/null || true
dump_ui || true
say "  the surah online, as text:"
grep -oE 'text="[^"]{1,60}"' "$UI" 2>/dev/null | head -10 | sed 's/^/    /' >> "$OUT" || true

# ---------------------------------------------------------------- the network off, the surah again
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 4
say "  the phone is offline: $(adb shell settings get global airplane_mode_on)"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30
settle
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30
settle
say "  offline, the app: $(adb logcat -d 2>/dev/null | grep -F 'load: finished' | tail -1)"

if open_quran; then
  say "  opened the Quran tab with no network"
else
  say "  the Quran tab did not open with no network"
fi
sleep 8
if dump_ui && tap_words "اقرأ — ابدأ من صفحة ١"; then
  say "  opened the reading view with no network"
elif dump_ui && tap_words "المصحف"; then
  say "  opened «المصحف» with no network"
else
  say "  neither the reading view nor «المصحف» was on the screen with no network"
fi
sleep 15
adb exec-out screencap -p > screenshot-quran-3-offline-surah.png 2>/dev/null || true
dump_ui || true
say "  the surah with no network, as text:"
grep -oE 'text="[^"]{1,70}"' "$UI" 2>/dev/null | head -14 | sed 's/^/    /' >> "$OUT" || true

verses=""
for fragment in "بِسْمِ اللَّهِ" "بسم الله الرحمن" "الْحَمْدُ لِلَّهِ" "الحمد لله رب" "ٱلْحَمْدُ"; do
  if grep -qF "$fragment" "$UI" 2>/dev/null; then verses="$fragment"; break; fi
done
refusal=$(grep -oE 'text="[^"]*(تعذّر|مش محفوظ|غير متاح|504|السيرفر رفض)[^"]*"' "$UI" 2>/dev/null | head -1 || true)
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true

say ""
say "=== the verdict ==="
if [ -n "$verses" ]; then
  say "  the surah is readable with no network (matched «$verses»)"
elif [ -n "$refusal" ]; then
  say "  the surah is not readable with no network, and the screen says: $refusal"
else
  say "  not proven: neither verses nor a refusal sentence were on the screen"
fi
