#!/usr/bin/env bash
# Walk the app the way Ahmed will: dismiss the first-run sheet, scroll, open each tab, play the
# radio. Every step is a frame, and a step that does not change the screen says so.
#
# Taps are by coordinate on purpose. This page keeps a countdown running, so `uiautomator dump`
# usually returns an empty tree and there is nothing to tap by tag. The emulator profile is fixed
# (Pixel 6, 1080x2400) and the coordinates below are read off the frames this repo already has, at
# the fractions written beside them, so they are a measurement rather than a guess.
set -uo pipefail

APK="${1:-}"
if [ -n "$APK" ] && [ -f "$APK" ]; then
  echo "--- installing $APK ---"
  adb install -r -t "$APK" || { echo "install failed"; exit 1; }
fi
adb shell pm grant com.ramadanplus.web android.permission.ACCESS_COARSE_LOCATION 2>/dev/null || true
adb shell pm grant com.ramadanplus.web android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true

W=1080; H=2400
tap_frac() { adb shell input tap "$(( W * $1 / 100 ))" "$(( H * $2 / 100 ))"; }

echo "--- launching ---"
adb shell am force-stop com.ramadanplus.web
adb logcat -c || true
adb shell am start -W -n com.ramadanplus.web/.MainActivity >/dev/null 2>&1 || true
sleep 22
adb exec-out screencap -p > screenshot-walk-1-home.png

# The first-run sheet covers the home screen until it is answered, and it is a sequence, not one
# card: the 21:47 run tapped «التالي» on the name step, landed on «إنت فين؟» with the city list, and
# every later tap hit that modal and changed nothing. So «تخطي» is tapped on each step, at the
# position it holds in the frames: 50% across, 82.8% down.
echo "--- answering the first-run sequence ---"
for STEP in 1 2 3; do
  tap_frac 50 83
  sleep 5
  adb exec-out screencap -p > "screenshot-walk-2-onboarding-$STEP.png"
done

echo "--- scrolling the home ---"
adb shell input swipe 540 1800 540 900 400
sleep 4
adb exec-out screencap -p > screenshot-walk-3-scrolled.png

# The bottom bar's five items sit at 12%, 32%, 51%, 69% and 88% across, 93% down.
echo "--- the tabs ---"
TAB=1
for PAIR in "32 quran" "51 worship" "69 journey" "88 more"; do
  set -- $PAIR
  tap_frac "$1" 93
  sleep 6
  TAB=$(( TAB + 1 ))
  adb exec-out screencap -p > "screenshot-walk-4-$TAB-$2.png"
done

echo "--- the radio, from المزيد ---"
# «إذاعة القرآن» is the first row of the extras hub, near 20% down; its first «تشغيل» button is on
# the first station row, about 33% down and 17% across.
tap_frac 50 20
sleep 6
adb exec-out screencap -p > screenshot-walk-5-radio-screen.png
tap_frac 17 33
sleep 12
adb exec-out screencap -p > screenshot-walk-6-radio-playing.png
{
  echo "--- what the system says about audio playback ---"
  adb shell dumpsys media_session 2>/dev/null | grep -i -A4 "ramadanplus" | head -20 || true
  adb shell dumpsys audio 2>/dev/null | grep -i "player piid\|state:started" | head -10 || true
} > evidence-walk-radio.txt 2>&1 || true

echo "--- back to the home tab ---"
tap_frac 88 93
sleep 2
tap_frac 88 93
sleep 5
adb exec-out screencap -p > screenshot-walk-7-back-home.png

echo "walk frames: $(ls screenshot-walk-*.png | wc -l)"
