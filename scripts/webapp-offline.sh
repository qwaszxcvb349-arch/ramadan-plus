#!/usr/bin/env bash
# What the app does with no network at all.
#
# The app does not carry a copy of the site: it opens the live address, and the page's own service
# worker keeps the shell so the app still opens when the phone has no signal. That makes "does it work
# offline" a real question with a real answer, and this script asks it in the four ways that matter:
#
#   1. Airplane mode, app closed, opened again - does the site come up from the cache, or does the
#      offline page appear?
#   2. With no network: the Quran screen, the mushaf drawing a page, the prayer times, and an adhan
#      ringing with the app closed.
#   3. The network pulled out mid-use: does the app say something, or does it sit there?
#   4. The network back: does it come back by itself or does it need a reopen?
#
# Evidence is the page's own log line (its script ran, so it is the site and not offline.html), the
# alarm list for the adhan, and a frame for each state.
set -uo pipefail

APK="${1:-}"
PKG="com.ramadanplus.web"
OUT="evidence-offline.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

W=1080; H=2400
UI=/tmp/ui_offline.xml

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

tap_frac() { adb shell input tap "$(( W * $1 / 100 ))" "$(( H * $2 / 100 ))"; }

page_lines() { adb logcat -d 2>/dev/null | grep -E "page state=|page build=|page modules=|geolocation: the page|page first paint" | tail -5; }

say "--- what the APK carries of the site ---"
if [ -n "$APK" ] && [ -f "$APK" ]; then
  unzip -l "$APK" | grep -E "assets/|\.html" >> "$OUT" || true
else
  say "  no APK given to look inside"
fi

adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
# The page asks for the position on its first load, and Android's dialog is modal: it swallows every
# tap behind it. One run was lost to that - the Quran tab was pressed and nothing happened. The grant
# goes in first, and anything that still comes up is answered.
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true

dismiss_dialog() {
  if dump_ui && grep -q "While using the app" "$UI" 2>/dev/null; then
    if tap_words "While using the app"; then
      echo "  answered the location dialog with «While using the app»" >> "$OUT"
      sleep 2
    fi
  fi
}

# ---------------------------------------------------------------- 1. warm the cache, then fly
say ""
say "--- online first, so the page's own cache exists ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30
dismiss_dialog
page_lines >> "$OUT" || true
adb exec-out screencap -p > screenshot-offline-1-online.png 2>/dev/null || true
say "  the build the page is on: $(adb logcat -d 2>/dev/null | grep -F 'page state=' | tail -1 | sed 's/.*page state=//')"
# The bridge, end to end: the page sends its schedule, the app answers with the angles it computed.
say "  the page talking to the app:"
adb logcat -d 2>/dev/null | grep -E "adhan: the page sent|adhan: angles|adhan: the schedule has no place" | tail -3 | sed 's/^/    /' >> "$OUT" || true
if adb logcat -d 2>/dev/null | grep -qF "adhan: angles"; then
  say "    the bridge is alive: the page's schedule reached the app"
else
  say "    the page's schedule did not reach the app in this launch"
fi

say ""
say "--- airplane mode on, app closed, opened again ---"
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 4
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 28
dismiss_dialog
page_lines >> "$OUT" || true
if adb logcat -d 2>/dev/null | grep -qF "page state="; then
  say "  the site itself came up from the cache: its own script reported in"
else
  say "  the site's script never reported: what opened was the offline page, or nothing"
fi
adb shell dumpsys connectivity 2>/dev/null | grep -iE "^Active default network|NetworkAgentInfo.*CONNECTED" | head -3 >> "$OUT" || true
adb exec-out screencap -p > screenshot-offline-2-airplane-launch.png 2>/dev/null || true

# ---------------------------------------------------------------- 2. the things that must work offline
say ""
say "--- with no network: the Quran screen ---"
if dump_ui && tap_words "قرآن"; then
  say "  opened the Quran tab from the hierarchy"
else
  tap_frac 32 93
  say "  tapped the Quran tab by position (the hierarchy was empty)"
fi
sleep 8
adb exec-out screencap -p > screenshot-offline-3-quran.png 2>/dev/null || true
if dump_ui && tap_words "المصحف"; then
  sleep 8
  adb exec-out screencap -p > screenshot-offline-4-mushaf.png 2>/dev/null || true
  say "  the mushaf was opened from the Quran screen"
else
  say "  the mushaf entry was not on the screen to open"
fi

say ""
say "--- with no network: the prayer times, computed on the phone ---"
adb shell am start -n "$PKG/.MainActivity" --ez dumpTimes true >/dev/null 2>&1 || true
sleep 12
adb logcat -d 2>/dev/null | grep -F "times: " | tail -1 >> "$OUT" || true
adb logcat -d 2>/dev/null | grep -F "rearm: " | tail -1 >> "$OUT" || true

say ""
say "--- with no network: an adhan, app closed, screen off ---"
adb logcat -c >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 25 >/dev/null 2>&1 || true
sleep 6
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
waited=0
while [ "$waited" -lt 95 ]; do
  sleep 2
  waited=$((waited + 2))
  adb logcat -d 2>/dev/null | grep -qF "adhan for Test posted" && break
done
adb shell dumpsys audio > /tmp/audio-offline.txt 2>/dev/null || true
if adb logcat -d 2>/dev/null | grep -qF "adhan for Test posted"; then
  say "  it rang with no network: $(adb logcat -d 2>/dev/null | grep -F 'adhan for Test posted' | tail -1)"
  grep -E "player .*event:(started|stopped)" /tmp/audio-offline.txt | tail -2 | sed 's/^/  audio: /' >> "$OUT" || true
else
  say "  it did not ring within 95s with the network off"
fi
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true

# ---------------------------------------------------------------- 3. the network pulled out mid-use
say ""
say "--- the network pulled out while the app is open ---"
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25
dismiss_dialog
adb logcat -c >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
say "  network off with the app open; asking it for a screen that needs the network"
if dump_ui && tap_words "قرآن"; then sleep 3; fi
if dump_ui && tap_words "المصحف"; then sleep 6; fi
adb exec-out screencap -p > screenshot-offline-5-mid-use.png 2>/dev/null || true
adb logcat -d 2>/dev/null | grep -iE "ERR_INTERNET|ERR_NAME|ERR_CONNECTION|net::|offline|مش متصل|لا يوجد اتصال|حاول تاني" | tail -6 >> "$OUT" || true
if dump_ui; then
  say "  what the screen says at that moment:"
  grep -oE 'text="[^"]{2,60}"' "$UI" 2>/dev/null | head -10 | sed 's/^/    /' >> "$OUT" || true
fi

# ---------------------------------------------------------------- 4. the network back
say ""
say "--- the network back: does it come back, and does it take the newest build ---"
# What the site is serving right now, read from the runner rather than from the phone: this is the
# build the person should end up on.
LIVE=$(curl -s --max-time 20 https://ramadan-plus.hmoo-al-king.workers.dev/sw.js 2>/dev/null | grep -oE "ramadan-plus-shell-[0-9]+" | head -1)
say "  the site is serving: ${LIVE:-could not be read}"
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
sleep 25
adb exec-out screencap -p > screenshot-offline-6-network-back.png 2>/dev/null || true
say "  what the app is on once the network is back: $(adb logcat -d 2>/dev/null | grep -F 'page state=' | tail -1 | sed 's/.*page state=//')"
if dump_ui; then
  say "  what the screen says once the network is back:"
  grep -oE 'text="[^"]{2,60}"' "$UI" 2>/dev/null | head -10 | sed 's/^/    /' >> "$OUT" || true
fi

say ""
say "--- asking the page for a new build, the way its own update banner does ---"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez updateNow true >/dev/null 2>&1 || true
sleep 10
adb logcat -d 2>/dev/null | grep -E "swUpdate|asked the page's service worker" | tail -3 >> "$OUT" || true
adb shell am start -n "$PKG/.MainActivity" --ez reloadPage true >/dev/null 2>&1 || true
sleep 25
AFTER=$(adb logcat -d 2>/dev/null | grep -F 'page state=' | tail -1 | sed 's/.*page state=//')
say "  after asking and reloading, the app is on: ${AFTER:-no line}"
case "$AFTER" in
  *"${LIVE#ramadan-plus-shell-}"*) say "  it is on the build the site is serving now" ;;
  *) say "  it is not on the build the site is serving now" ;;
esac
adb exec-out screencap -p > screenshot-offline-7-after-update.png 2>/dev/null || true
