#!/usr/bin/env bash
# Walk the app the way Ahmed will: answer the first-run flow, scroll, open each tab, play the radio.
#
# Taps come from the screen's own hierarchy whenever it can be read, and fall back to a fraction of
# the frame when it cannot. Two runs taught that the hard way: this page keeps a countdown running so
# `uiautomator dump` often comes back empty, and the first-run flow is a sequence whose «تخطي» button
# sits at a different height on each step - a fixed coordinate was right for one step and wrong for
# the next, and five frames came out identical while the modal stayed up.
set -uo pipefail

APK="${1:-}"
if [ -n "$APK" ] && [ -f "$APK" ]; then
  echo "--- installing $APK ---"
  adb install -r -t "$APK" || { echo "install failed"; exit 1; }
fi
adb shell pm grant com.ramadanplus.web android.permission.ACCESS_COARSE_LOCATION 2>/dev/null || true
adb shell pm grant com.ramadanplus.web android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true

W=1080; H=2400
UI=/tmp/ui_walk.xml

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

# Tap the centre of the first node whose text is exactly this, from the hierarchy on disk.
tap_words() {
  local words="$1" bounds
  bounds=$(tr '<' '\n' < "$UI" | grep -F "text=\"$words\"" \
    | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  [ -n "$bounds" ] || return 1
  set -- $(echo "$bounds" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

tap_frac() { adb shell input tap "$(( W * $1 / 100 ))" "$(( H * $2 / 100 ))"; }

echo "--- launching ---"
adb shell am force-stop com.ramadanplus.web
adb logcat -c || true
adb shell am start -W -n com.ramadanplus.web/.MainActivity >/dev/null 2>&1 || true
sleep 22
adb exec-out screencap -p > screenshot-walk-1-home.png

echo "--- answering the first-run flow ---"
for STEP in 1 2 3 4; do
  if dump_ui && tap_words "تخطي"; then
    echo "step $STEP: tapped تخطي from the hierarchy"
  else
    # The name step puts «تخطي» at 62.6% down, the city step at 82.8%: try the lower one first,
    # then the higher, and let the next frame say which worked.
    tap_frac 50 83
    sleep 2
    tap_frac 50 63
    echo "step $STEP: tapped both positions the button has had"
  fi
  sleep 4
  adb exec-out screencap -p > "screenshot-walk-2-onboarding-$STEP.png"
done

echo "--- scrolling the home ---"
adb shell input swipe 540 1800 540 900 400
sleep 4
adb exec-out screencap -p > screenshot-walk-3-scrolled.png

echo "--- the tabs ---"
TAB=1
for LABEL in "قرآن" "عبادات" "رحلتي" "المزيد"; do
  TAB=$(( TAB + 1 ))
  if dump_ui && tap_words "$LABEL"; then
    echo "tab $LABEL: tapped from the hierarchy"
  else
    case "$LABEL" in
      "قرآن")   tap_frac 32 93 ;;
      "عبادات") tap_frac 51 93 ;;
      "رحلتي")  tap_frac 69 93 ;;
      "المزيد") tap_frac 88 93 ;;
    esac
  fi
  sleep 7
  adb exec-out screencap -p > "screenshot-walk-4-$TAB-$LABEL.png"
done

echo "--- the radio, from المزيد ---"
# The 20:15 run tapped a fraction for «إذاعة القرآن», missed it, tapped another fraction for
# «تشغيل», and photographed the challenges screen - filed under the name radio-playing, which is a
# frame that lies. Now the row is looked for, then scrolled for, and if it is not there the frame is
# named for what it is instead.
# «المزيد» is a screen of its own with a long list (التحديات، رسالة اليوم، باب الخير، مساعد التنظيم،
# العائلة، رفيق الذكر، المساعد الذكي، then «التطبيق»), and the radio sits below what the first frame
# shows. The 20:28 run scrolled twice and looked before the row existed, so this scrolls until the
# row is on screen - eight swipes, each followed by a fresh look - before it gives up.
RADIO_FOUND=0
for TRY in 1 2 3 4 5 6 7 8; do
  if dump_ui && tap_words "إذاعة القرآن"; then RADIO_FOUND=1; break; fi
  adb shell input swipe 540 1700 540 700 300
  sleep 3
done
if [ "$RADIO_FOUND" -eq 0 ]; then
  adb exec-out screencap -p > screenshot-walk-4-9-more-scrolled.png
fi
sleep 7
if [ "$RADIO_FOUND" -eq 1 ]; then
  adb exec-out screencap -p > screenshot-walk-5-radio-screen.png
  PLAY_FOUND=0
  for TRY in 1 2 3; do
    if dump_ui && tap_words "تشغيل"; then PLAY_FOUND=1; break; fi
    sleep 2
  done
  sleep 14
  if [ "$PLAY_FOUND" -eq 1 ]; then
    adb exec-out screencap -p > screenshot-walk-6-radio-playing.png
  else
    adb exec-out screencap -p > screenshot-walk-6-radio-no-play-button.png
    echo "radio: opened, but no تشغيل button was found to press"
  fi
else
  adb exec-out screencap -p > screenshot-walk-5-radio-not-reached.png
  echo "radio: «إذاعة القرآن» was not found on المزيد, so the radio is not proven"
fi
{
  echo "--- what the system says about audio playback ---"
  adb shell dumpsys media_session 2>/dev/null | grep -i -B2 -A6 "ramadanplus" | head -25 || true
  adb shell dumpsys audio 2>/dev/null | grep -i "player piid" | tail -8 || true
} > evidence-walk-radio.txt 2>&1 || true

echo "--- back to the home tab ---"
if dump_ui && tap_words "الرئيسية"; then
  echo "home: tapped from the hierarchy"
else
  tap_frac 88 93
fi
sleep 6
adb exec-out screencap -p > screenshot-walk-7-back-home.png

echo "walk frames: $(ls screenshot-walk-*.png | wc -l), distinct: $(md5sum screenshot-walk-*.png | awk '{print $1}' | sort -u | wc -l)"
