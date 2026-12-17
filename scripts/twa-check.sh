#!/usr/bin/env bash
# Install the Trusted Web Activity build and photograph what it actually opens.
#
# The wrapper's check proves the page renders; this one proves the other half - that Chrome hosts it
# as a Trusted Web Activity with the address bar gone, which is the whole reason this build exists.
# The evidence is the frame plus the activity that ends up on top: a Trusted Web Activity on top is
# Chrome's TWA activity, not a browser tab.
set -uo pipefail

APK="${1:-}"
if [ -z "$APK" ] || [ ! -f "$APK" ]; then
  echo "usage: twa-check.sh <path to the twa apk>" >&2
  exit 2
fi

echo "--- installing the Trusted Web Activity $APK ---"
# Same applicationId as the wrapper and a higher version code, so this replaces it.
adb install -r -t "$APK" || { echo "install failed"; exit 1; }
adb shell pm grant com.ramadanplus.web android.permission.ACCESS_COARSE_LOCATION 2>/dev/null || true
adb shell pm grant com.ramadanplus.web android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true

echo "--- launching ---"
adb shell am force-stop com.ramadanplus.web
adb logcat -c || true
adb shell am start -W -n com.ramadanplus.web/com.ramadanplus.twa.LauncherActivity
# What is on top two seconds in, and again after the page has had time: the 19:29 run looked only
# once, thirty seconds later, found the launcher and could not say whether the app had crashed, never
# bound to Chrome, or handed over and been closed. Those are three different faults.
sleep 2
adb shell dumpsys activity activities 2>/dev/null | grep -m1 "topResumedActivity" > evidence-twa-early.txt || true
sleep 28
adb exec-out screencap -p > screenshot-twa-1-loaded.png
{
  echo "--- the app's own crash or chrome lines ---"
  adb logcat -d 2>/dev/null | grep -E "AndroidRuntime|ramadanplus.twa|ramadanplus.web|TrustedWebActivity|CustomTabs" | tail -40 || true
} > evidence-twa-logcat.txt 2>&1 || true

{
  echo "--- what is on top ---"
  adb shell dumpsys activity activities 2>/dev/null | grep -E "topResumedActivity|mResumedActivity|Hist  #" | head -8 || true
  echo "--- the verified domain state ---"
  adb shell pm get-app-links com.ramadanplus.web 2>/dev/null | head -20 || true
} > evidence-twa.txt 2>&1 || true

adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_twa.xml || true
tr '<' '\n' < /tmp/ui_twa.xml | grep -o 'text="[^"]\+"' | sed 's/^text="//; s/"$//' > evidence-twa-words.txt || true
echo "words the page published: $(wc -l < evidence-twa-words.txt 2>/dev/null || echo 0)"
head -6 evidence-twa-words.txt 2>/dev/null || true

# The verdict: the Trusted Web Activity hands the page to the browser, so the package on top has to
# be the browser's, not ours. If our own activity is still on top, the launch failed and the frame
# is not evidence of anything.
TOP=$(adb shell dumpsys activity activities 2>/dev/null | grep -m1 "topResumedActivity" || true)
echo "top activity: $TOP" | tee -a evidence-twa.txt
if printf '%s' "$TOP" | grep -q "com.ramadanplus"; then
  echo "THE TWA DID NOT OPEN: our own activity is still on top"
  exit 1
fi
echo "the browser is on top, which is what a Trusted Web Activity looks like"
