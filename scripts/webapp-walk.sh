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

# --- the audio ---
#
# There is no radio in this build. The station list I chased for two runs belongs to the parked
# native app; the web app's audio is the Quran player, reached from the قرآن tab's own modes
# (تعلّم، قراءة، الورد والختمة، صوت فقط، أطفال، صوت وصورة). So the audio test goes where the audio
# is: open قرآن, switch to «صوت فقط», press play on what it offers, and let the system's player
# list say whether sound actually started.
echo "--- the Quran player ---"
APP_UID=$(adb shell pm list packages -U com.ramadanplus.web 2>/dev/null | sed -n "s/.*uid:\([0-9]*\).*/\1/p" | head -1)
echo "audio: the app's uid is ${APP_UID:-unknown}"
AUDIO_FOUND=0
for TRY in 1 2 3; do
  if dump_ui && tap_words "قرآن"; then AUDIO_FOUND=1; break; fi
  tap_frac 32 93
  sleep 4
done
sleep 5
adb exec-out screencap -p > screenshot-walk-5-quran-tab.png

# The mushaf screen's play control is the round button in the middle of the lower third, and it has
# no text to tap: the modes above it (صوت وصورة، صوت فقط) only choose what is shown, they do not
# start the recitation. Both are tried, then the circle itself.
PLAYED=0
for LABEL in "صوت فقط" "صوت وصورة"; do
  if dump_ui && tap_words "$LABEL"; then
    echo "audio: chose «$LABEL»"
    sleep 4
  fi
done
# In «صوت فقط» the control is the button labelled «شغّل» in the middle of the screen - the round
# circle belongs to the mushaf page. The label is the reliable target.
for LABEL in "شغّل" "تشغيل" "استمع"; do
  if dump_ui && tap_words "$LABEL"; then
    echo "audio: pressed «$LABEL»"
    sleep 8
    TRACKS=$(adb shell dumpsys audio 2>/dev/null | grep -c "uid/pid:${APP_UID:-none}" || true)
    echo "audio: after «$LABEL» our players=$TRACKS"
    if [ "${TRACKS:-0}" -gt 0 ]; then PLAYED=1; break; fi
  fi
done
for POS in "50 75" "50 74" "50 76"; do
  set -- $POS
  adb shell input tap $(( 719 * $1 / 100 )) $(( 1598 * $2 / 100 )) 2>/dev/null || true
  sleep 9
  adb exec-out screencap -p > screenshot-walk-6-audio.png
  TRACKS=$(adb shell dumpsys audio 2>/dev/null | grep -c "uid/pid:${APP_UID:-none}" || true)
  ACTIVE=$(adb shell dumpsys media.audio_flinger 2>/dev/null | grep -c "active" || true)
  echo "audio: after tapping $POS our players=$TRACKS flinger-active-lines=$ACTIVE"
  if [ "${TRACKS:-0}" -gt 0 ]; then
    PLAYED=1
    break
  fi
done
{
  echo "--- media sessions the system knows about ---"
  adb shell dumpsys media_session 2>/dev/null | grep -i -B2 -A6 "ramadanplus" | head -25 || true
  echo "--- audio players, ours marked ---"
  adb shell dumpsys audio 2>/dev/null | grep -i "player piid" | tail -12 || true
  echo "--- ours by uid ${APP_UID:-unknown} ---"
  adb shell dumpsys audio 2>/dev/null | grep -i "uid/pid:${APP_UID:-none}" | tail -8 || true
  echo "--- active tracks ---"
  adb shell dumpsys media.audio_flinger 2>/dev/null | grep -i -B3 "active" | head -30 || true
} > evidence-walk-audio.txt 2>&1 || true
if [ "${PLAYED:-0}" -eq 1 ]; then
  echo "audio: a player of ours is in the system's list"
else
  echo "audio: no player of ours appeared - the audio is not proven"
fi

echo "--- back to the home tab ---"
if dump_ui && tap_words "الرئيسية"; then
  echo "home: tapped from the hierarchy"
else
  tap_frac 88 93
fi
sleep 6
adb exec-out screencap -p > screenshot-walk-7-back-home.png

echo "walk frames: $(ls screenshot-walk-*.png | wc -l), distinct: $(md5sum screenshot-walk-*.png | awk '{print $1}' | sort -u | wc -l)"
