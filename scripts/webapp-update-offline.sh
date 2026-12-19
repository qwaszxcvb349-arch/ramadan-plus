#!/usr/bin/env bash
# A new APK, then no network: does the app still open?
#
# The wrapper used to answer that question for itself by throwing the offline copy away: on the first
# page finish after a version change it unregistered the service worker and deleted every cache. The
# device run of 19 Dec caught the result - the network was cut while `caches` was `[]`, and the phone
# had nothing to open. That code is gone; this run proves the phone keeps its copy across an update.
#
# The update is simulated the way the app sees one: its stored build number is set to something that
# is not this build, which is exactly the condition the old code reacted to. The debug APK is the one
# installed here, so its own preferences can be read and written by the shell.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-update-offline.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-update.xml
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

say "=== a new version, then no network ==="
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

adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
ready=""
seen=""
waited=0
while [ "$waited" -lt 180 ]; do
  sleep 5
  waited=$((waited + 5))
  # Any of the two lines counts as "the question was asked"; only "cache ready" means there is a copy.
  seen=$(adb logcat -d 2>/dev/null | grep -F "offline: cache" | tail -1)
  ready=$(adb logcat -d 2>/dev/null | grep -F "offline: cache ready" | tail -1)
  [ -n "$ready" ] && break
  if [ -n "$seen" ] && [ $((waited % 30)) -eq 0 ]; then
    # The worker stores files one by one; a page reload is what a person would do, and it gives the
    # worker another start rather than waiting on a page that has gone quiet.
    adb shell am start -n "$PKG/.MainActivity" --ez reloadPage true >/dev/null 2>&1 || true
  fi
done
settle
say "  online, the app says: ${ready:-${seen:-no cache line at all}}"
say "  (a cache-empty line means the phone holds no copy yet, and nothing below can pass)"

# The version bump, as the app sees it: the stored build number no longer matches this build.
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
# The app stores the build number it last ran as; removing that record is what "this is a new
# version" looks like to it, and it needs nothing written back into the app's own storage.
adb shell run-as "$PKG" rm -f shared_prefs/wrapper.xml >/dev/null 2>&1 || true
left=$(adb shell run-as "$PKG" cat shared_prefs/wrapper.xml 2>/dev/null | tr -d '\n' | head -c 120)
if [ -z "$left" ]; then
  say "  the stored build number is gone, so the next launch looks like a new version"
else
  say "  the stored build number could not be cleared: $left"
fi

adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 4
say "  the phone is offline: $(adb shell settings get global airplane_mode_on)"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 35
settle
adb exec-out screencap -p > screenshot-update-1-offline-after-update.png 2>/dev/null || true

say "  what the app said on the way up:"
adb logcat -d 2>/dev/null \
  | grep -E "offline: keeping|offline: cache|page started url=|page-finished url=|watchdog:" \
  | tail -10 | sed 's/^/    /' >> "$OUT" || true
say "  the screen, as text:"
grep -oE 'text="[^"]{1,50}"' "$UI" 2>/dev/null | head -12 | sed 's/^/    /' >> "$OUT" || true

site=""
if adb logcat -d 2>/dev/null | grep -qF "page-finished url=https"; then site="yes"; fi
nav=""
if grep -qF "الرئيسية" "$UI" 2>/dev/null || grep -qF "مواقيت اليوم" "$UI" 2>/dev/null; then nav="yes"; fi
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true

say ""
say "=== the verdict ==="
say "  the site's own page finished loading: ${site:-no}"
say "  the app's own screens were on it: ${nav:-no}"
if [ -n "$site" ] && [ -n "$nav" ]; then
  say "  the app opens with no network after a version change"
else
  say "  not proven: the app did not come up on its own screens after the version change"
fi
