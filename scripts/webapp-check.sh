#!/usr/bin/env bash
# Install the wrapper on the emulator, open it, and photograph what it actually shows.
#
# The point of this check is not that the app starts - a WebView app that starts and draws a blank
# screen starts. The point is that the live site renders inside it: the frame, the words the page
# puts on screen, and the address the WebView ended up on. Those three are the evidence, and the
# frame is read by a person, not trusted from an exit code.
set -uo pipefail

APK="${1:-}"
if [ -z "$APK" ] || [ ! -f "$APK" ]; then
  echo "usage: webapp-check.sh <path to the wrapper apk>" >&2
  exit 2
fi
echo "--- installing $APK ---"
adb install -r -t "$APK" || { echo "install failed"; exit 1; }

# The permission dialogs are the app's, not the site's: a first launch asks for the position.
# Granting it here is what a person tapping "allow" does, and without it the page falls back to the
# default city and the frame would not show what the app looks like once set up.
adb shell pm grant com.ramadanplus.web android.permission.ACCESS_COARSE_LOCATION 2>/dev/null || true
adb shell pm grant com.ramadanplus.web android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true

echo "--- waiting for the WebView provider to be settled ---"
# A fresh emulator installs or updates its WebView provider on first use. The 19:08 run launched
# into the middle of that (`cr_AWNetworkFetcherTask` downloading the provider at the same second)
# and photographed the offline screen, which proves nothing about the wrapper. Wait for the package
# to be there, and if the provider is still updating, give it a moment.
for i in $(seq 1 30); do
  if adb shell pm list packages 2>/dev/null | grep -q "com.google.android.webview"; then
    break
  fi
  sleep 2
done
adb shell dumpsys webviewupdate 2>/dev/null | head -6 > evidence-webapp-provider.txt || true

echo "--- launching ---"
LOADED=0
for ATTEMPT in 1 2 3; do
  adb shell am force-stop com.ramadanplus.web
  adb logcat -c || true
  adb shell am start -W -n com.ramadanplus.web/.MainActivity
  # The page is one 600 KB document with its own splash; twenty-five seconds is the site booting,
  # not a hopeful sleep.
  sleep 25
  adb exec-out screencap -p > "screenshot-webapp-attempt-$ATTEMPT.png"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_web.xml || true
  tr '<' '\n' < /tmp/ui_web.xml | grep -o 'text="[^"]\+"' | sed 's/^text="//; s/"$//' > "evidence-webapp-words-$ATTEMPT.txt" || true
  # The verdict comes from the app's own log line, not from a uiautomator dump: this page runs a
  # countdown, so the accessibility service never sees an idle window and the dump comes back empty
  # even when the page is drawn. The 19:19 run read "0 lines" three times while its own frame showed
  # the home screen, and the job still went green - both of those are fixed here.
  adb logcat -d 2>/dev/null | grep -F "RamadanPlusApp" | grep -F "page-finished" | tail -5 > "evidence-webapp-loaded-$ATTEMPT.txt" || true
  TITLE=$(grep -o 'title=.*' "evidence-webapp-loaded-$ATTEMPT.txt" 2>/dev/null | tail -1 || true)
  echo "attempt $ATTEMPT: $TITLE"
  if [ -n "$TITLE" ] && ! printf '%s' "$TITLE" | grep -q 'title=""' && ! printf '%s' "$TITLE" | grep -q 'title=null'; then
    LOADED=1
    cp "screenshot-webapp-attempt-$ATTEMPT.png" screenshot-webapp-1-loaded.png
    cp "evidence-webapp-words-$ATTEMPT.txt" evidence-webapp-words.txt 2>/dev/null || true
    echo "attempt $ATTEMPT: the page finished and reported its own title"
    break
  fi
  echo "attempt $ATTEMPT: no page-finished line with a title"
done
if [ "${LOADED:-0}" -ne 1 ]; then
  cp screenshot-webapp-attempt-3.png screenshot-webapp-1-loaded.png 2>/dev/null || true
  cp evidence-webapp-words-3.txt evidence-webapp-words.txt 2>/dev/null || true
  echo "THE PAGE NEVER LOADED in three attempts - the frame is the offline screen"
  # A job that goes green while its own check failed is worse than a red one.
  exit 1
fi

{
  echo "--- the activity on top ---"
  adb shell dumpsys activity activities 2>/dev/null | grep -i "ramadanplus.web" | head -6 || true
  echo "--- webview and chromium lines ---"
  adb logcat -d 2>/dev/null | grep -i -E "chromium|cr_|WebViewFactory|net::|ERR_" | tail -40 || true
} > evidence-webapp-logcat.txt 2>&1 || true

# A second frame after a scroll, so the evidence shows the page is alive and not one painted frame.
adb shell input swipe 540 1600 540 700 400
sleep 4
adb exec-out screencap -p > screenshot-webapp-2-scrolled.png

# --- offline, both ways ---
#
# Ahmed asked for an app that shows something with no network rather than a white page. There are
# two different offline cases and they deserve two frames: with the page already visited once, the
# site's own service worker should open the app from its cache; on a fresh install with no network
# at all, there is nothing cached and the app's own Arabic screen is what a person sees.
offline_on() {
  adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || adb shell svc data disable >/dev/null 2>&1 || true
  sleep 6
}
offline_off() {
  adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || adb shell svc data enable >/dev/null 2>&1 || true
  sleep 6
}

if [ "${LOADED:-0}" -eq 1 ]; then
  echo "--- offline, with the page already visited ---"
  offline_on
  adb shell am force-stop com.ramadanplus.web
  adb shell am start -W -n com.ramadanplus.web/.MainActivity >/dev/null 2>&1 || true
  sleep 20
  adb exec-out screencap -p > screenshot-webapp-3-offline-cached.png
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_off.xml || true
  tr '<' '\n' < /tmp/ui_off.xml | grep -o 'text="[^"]\+"' | sed 's/^text="//; s/"$//' > evidence-webapp-offline-cached.txt || true
  if grep -q "مفيش نت" evidence-webapp-offline-cached.txt 2>/dev/null; then
    echo "offline with a cache: the app showed its offline screen instead of the cached page"
  else
    echo "offline with a cache: $(wc -l < evidence-webapp-offline-cached.txt) lines of the page's own text"
  fi
  offline_off
fi

echo "--- offline on a fresh install ---"
adb uninstall com.ramadanplus.web >/dev/null 2>&1 || true
adb install -r -t "$APK" >/dev/null 2>&1 || true
offline_on
adb shell am start -W -n com.ramadanplus.web/.MainActivity >/dev/null 2>&1 || true
sleep 20
adb exec-out screencap -p > screenshot-webapp-4-offline-first-launch.png
adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_off2.xml || true
tr '<' '\n' < /tmp/ui_off2.xml | grep -o 'text="[^"]\+"' | sed 's/^text="//; s/"$//' > evidence-webapp-offline-first.txt || true
head -6 evidence-webapp-offline-first.txt
offline_off

WORDS=$(wc -l < evidence-webapp-words.txt 2>/dev/null || echo 0)
echo "words the page published: $WORDS"
if [ "${WORDS:-0}" -gt 3 ]; then
  echo "the page drew text inside the wrapper"
else
  echo "NO TEXT: the page may not have rendered - read the frame and the logcat before believing it did"
fi
