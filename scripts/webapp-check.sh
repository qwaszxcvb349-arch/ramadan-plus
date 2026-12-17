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

echo "--- launching ---"
adb shell am force-stop com.ramadanplus.web
adb logcat -c || true
adb shell am start -W -n com.ramadanplus.web/.MainActivity
# The page is one 600 KB document with its own splash; twenty seconds is the site booting, not a
# hopeful sleep.
sleep 25
adb exec-out screencap -p > screenshot-webapp-1-loaded.png

adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_web.xml || true
tr '<' '\n' < /tmp/ui_web.xml | grep -o 'text="[^"]\+"' | sed 's/^text="//; s/"$//' > evidence-webapp-words.txt || true

{
  echo "--- the activity on top ---"
  adb shell dumpsys activity activities 2>/dev/null | grep -i "ramadanplus.web" | head -6 || true
  echo "--- webview and chromium lines ---"
  adb logcat -d 2>/dev/null | grep -i -E "chromium|WebViewFactory|ramadanplus.web" | tail -25 || true
} > evidence-webapp-logcat.txt 2>&1 || true

# A second frame after a scroll, so the evidence shows the page is alive and not one painted frame.
adb shell input swipe 540 1600 540 700 400
sleep 4
adb exec-out screencap -p > screenshot-webapp-2-scrolled.png

WORDS=$(wc -l < evidence-webapp-words.txt 2>/dev/null || echo 0)
echo "words the page published: $WORDS"
if [ "${WORDS:-0}" -gt 3 ]; then
  echo "the page drew text inside the wrapper"
else
  echo "NO TEXT: the page may not have rendered - read the frame and the logcat before believing it did"
fi
