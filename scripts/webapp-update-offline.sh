#!/usr/bin/env bash
# A real update, then no network: the phone keeps its offline copy or it does not.
#
# No simulation. The APK the person already has is downloaded from the download link the app is
# published on, installed on a clean emulator, opened online until the page has stored itself, and then
# replaced by this build with `adb install -r` - which is what an update is. Nothing in the app's own
# storage is touched, and the question is answered by cutting the network right after the update.
#
# usage: webapp-update-offline.sh <new apk> <published older apk>
set -uo pipefail

NEW="${1:-}"
OLD="${2:-}"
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
    elif grep -qF "Don’t allow" "$UI" 2>/dev/null; then tap_words "Don’t allow" || true
    elif grep -qF "أثناء استخدام التطبيق" "$UI" 2>/dev/null; then tap_words "أثناء استخدام التطبيق" || true
    elif grep -qF "تخطي" "$UI" 2>/dev/null; then tap_words "تخطي" || true
    elif grep -qF "Wait" "$UI" 2>/dev/null; then tap_words "Wait" || true
    else return 0
    fi
    sleep 2
  done
}

say "=== a real update, then no network ==="
if [ -z "$OLD" ] || [ ! -f "$OLD" ]; then
  say "  the published APK was not given to this run, so there is nothing to update from"
  exit 0
fi
say "  the version already on phones: $OLD ($(sha256sum "$OLD" | cut -c1-16)…)"
say "  this build: $NEW ($(sha256sum "$NEW" | cut -c1-16)…)"

adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true

# ---------------------------------------------------------------- 1. the old version, online
adb uninstall "$PKG" >/dev/null 2>&1 || true
sleep 2
say "  installing the old version: $(adb install -r -d "$OLD" 2>&1 | tail -1)"
sleep 2
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
say "  the old version's build: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -E 'versionCode|versionName' | head -2 | tr -d '\n')"

adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
# The old build has no cache counter, so the wait is on the page itself: it has drawn and its worker
# has had time to store the shell.
waited=0
while [ "$waited" -lt 120 ]; do
  sleep 10
  waited=$((waited + 10))
  if adb logcat -d 2>/dev/null | grep -qF "page-finished url=https"; then
    settle
    if adb logcat -d 2>/dev/null | grep -qF "page state="; then break; fi
  fi
done
settle
say "  the old version online: $(adb logcat -d 2>/dev/null | grep -F 'page state=' | tail -1)"
sleep 30

# ---------------------------------------------------------------- 2. the update
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
say "  updating with this build: $(adb install -r -d "$NEW" 2>&1 | tail -1)"
sleep 3
say "  the version on the phone now: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -E 'versionCode|versionName' | head -2 | tr -d '\n')"

# ---------------------------------------------------------------- 3. no network, straight away
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 4
say "  the phone is offline: $(adb shell settings get global airplane_mode_on)"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
# Long enough for the page's own retry screen (it took about sixteen seconds in an earlier run) and
# for the app's own watchdog, so neither is judged before it has had its turn.
sleep 45
settle
sleep 3
settle
adb exec-out screencap -p > screenshot-update-1-offline-after-update.png 2>/dev/null || true

say "  what the app said on the way up:"
adb logcat -d 2>/dev/null \
  | grep -E "load: |offline: keeping|offline: cache|page started url=|page-finished url=|watchdog:" \
  | tail -14 | sed 's/^/    /' >> "$OUT" || true
say "  the screen, as text:"
grep -oE 'text="[^"]{1,50}"' "$UI" 2>/dev/null | head -12 | sed 's/^/    /' >> "$OUT" || true

after_site=""
if adb logcat -d 2>/dev/null | grep -qF "page-finished url=https"; then after_site="yes"; fi
after_ui=""
if grep -qF "مواقيت اليوم" "$UI" 2>/dev/null || grep -qF "الرئيسية" "$UI" 2>/dev/null; then after_ui="yes"; fi

# ---------------------------------------------------------------- 5. back online: how big is the copy
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
sleep 4
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
ready=""
waited=0
while [ "$waited" -lt 120 ]; do
  sleep 5
  waited=$((waited + 5))
  ready=$(adb logcat -d 2>/dev/null | grep -F "offline: cache ready" | tail -1)
  [ -n "$ready" ] && break
done
say ""
say "  back online, the app says: ${ready:-$(adb logcat -d 2>/dev/null | grep -F 'offline: cache' | tail -1)}"

# ---------------------------------------------------------------- 6. online once, then offline again
# The first launch after an update with no network is the harshest case: the page has never run under
# this build. One online launch, then the same cut, tells apart "the update broke the copy" from "the
# first launch after an update needs the network once".
say ""
say "  one online launch, then the network off again:"
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
sleep 3
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 45
settle
say "    online: $(adb logcat -d 2>/dev/null | grep -F 'offline: cache' | tail -1)"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 4
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 40
settle
adb exec-out screencap -p > screenshot-update-3-offline-second-try.png 2>/dev/null || true
say "    the log on the second offline launch:"
adb logcat -d 2>/dev/null | grep -E "load: |page started url=|page-finished url=|offline: cache" | tail -8 | sed 's/^/      /' >> "$OUT" || true
say "    the screen, as text:"
grep -oE 'text="[^"]{1,50}"' "$UI" 2>/dev/null | head -10 | sed 's/^/      /' >> "$OUT" || true

# The Quran tab, with the site up and the network still off: a screen that needs data, opened from
# the copy on the phone.
say "    with no network, the Quran tab:"
if dump_ui && tap_words "قرآن"; then
  say "      tapped «قرآن»"
else
  say "      «قرآن» was not in the view tree"
fi
sleep 12
adb exec-out screencap -p > screenshot-update-2-quran-offline.png 2>/dev/null || true
dump_ui || true
grep -oE 'text="[^"]{1,50}"' "$UI" 2>/dev/null | head -10 | sed 's/^/      /' >> "$OUT" || true
second=""
if adb logcat -d 2>/dev/null | grep -qF "page-finished url=https"; then second="yes"; fi
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true

say ""
say "=== the verdict ==="
say "  after the update with no network, the site's page loaded: ${after_site:-no}"
say "  the app's own copy of the site: $(adb logcat -d 2>/dev/null | grep -F "load: the app's own copy" | tail -1)"
say "  the app's own screens were on it: ${after_ui:-no}"
say "  the cache after the update: ${ready:-not reported}"
say "  the second offline launch, after one online launch: ${second:-no}"
if [ -n "$after_site" ] && [ -n "$after_ui" ]; then
  say "  the phone kept its offline copy across a real update"
else
  say "  the phone did not open on its own screens right after the update"
fi
