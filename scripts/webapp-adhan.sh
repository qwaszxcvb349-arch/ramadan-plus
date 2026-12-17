#!/usr/bin/env bash
# The adhan, proved the way it will be used: the screen off, the app in the background, an alarm two
# minutes out, and then the same again after a reboot.
#
# The evidence is three things that have to agree: the notification Android is actually holding, the
# audio player the system reports, and a recording of the screen so a person can watch it happen.
set -uo pipefail

APK="${1:-}"
if [ -n "$APK" ] && [ -f "$APK" ]; then
  echo "--- installing $APK ---"
  adb install -r -t "$APK" || { echo "install failed"; exit 1; }
fi

echo "--- granting what the adhan needs, as a person would by tapping allow ---"
adb shell pm grant com.ramadanplus.web android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell appops set com.ramadanplus.web SCHEDULE_EXACT_ALARM allow 2>/dev/null || true
adb shell dumpsys deviceidle whitelist +com.ramadanplus.web >/dev/null 2>&1 || true

echo "--- scheduling two minutes out, then closing the app ---"
adb shell am force-stop com.ramadanplus.web
adb logcat -c || true
adb shell am start -W -n com.ramadanplus.web/.MainActivity --ei adhanInSeconds 120 >/dev/null 2>&1 || true
sleep 12
adb shell input keyevent 3 >/dev/null 2>&1 || true   # home
sleep 2
adb shell input keyevent 26 >/dev/null 2>&1 || true  # screen off
sleep 8   # let the page load and hand the app its place
adb logcat -d | grep -F "RamadanPlusApp" | grep -i "adhan" | tail -10 > evidence-adhan-scheduled.txt || true
{
  echo "--- the alarms Android is holding for this app ---"
  adb shell dumpsys alarm 2>/dev/null | grep -i "com.ramadanplus.web" | head -12 || true
} > evidence-adhan-alarms.txt 2>&1 || true
cat evidence-adhan-alarms.txt

echo "--- waiting for the ring with the screen off ---"
adb shell screenrecord --time-limit 40 /sdcard/adhan.mp4 >/dev/null 2>&1 &
RECORDER=$!
sleep 130
wait $RECORDER 2>/dev/null || true
adb pull /sdcard/adhan.mp4 adhan-ring.mp4 >/dev/null 2>&1 || true

adb shell input keyevent 26 >/dev/null 2>&1 || true  # screen on
sleep 2
adb exec-out screencap -p > screenshot-adhan-1-lock-screen.png
adb shell cmd statusbar expand-notifications >/dev/null 2>&1 || true
sleep 3
adb exec-out screencap -p > screenshot-adhan-2-notification.png
{
  echo "--- the notifications Android is holding for this app ---"
  adb shell dumpsys notification --noredact 2>/dev/null | grep -i -A6 "com.ramadanplus.web" | grep -i "channel\|android.title\|android.text\|sound" | head -20 || true
  echo "--- audio players ---"
  adb shell dumpsys audio 2>/dev/null | grep -i "player piid" | tail -6 || true
  echo "--- the adhan channel, as the system describes it ---"
  adb shell dumpsys notification --noredact 2>/dev/null | grep -i -A8 "adhan" | head -25 || true
} > evidence-adhan-ring.txt 2>&1 || true

echo "--- do the times on the screen match the alarms that will ring? ---"
{
  echo "--- the app's five times, as the page was told to show them ---"
  adb logcat -d 2>/dev/null | grep -F "times-patched clocks=" | tail -1 || true
  echo "--- every adhan alarm Android is holding, as the clock it fires at ---"
  adb shell dumpsys alarm 2>/dev/null | grep -B2 "com.ramadanplus.web/.AdhanReceiver" \
    | grep -o "origWhen [0-9]*" | awk '{print $2}' | sort -u | while read -r ms; do
        python3 -c "import sys,datetime;print(datetime.datetime.fromtimestamp(int(sys.argv[1])/1000, datetime.timezone(datetime.timedelta(hours=2))).strftime('%H:%M'))" "$ms"
      done || true
} > evidence-adhan-match.txt 2>&1 || true
cat evidence-adhan-match.txt

echo "--- the same after a reboot ---"
adb reboot
adb wait-for-device
sleep 45
{
  echo "--- alarms after the reboot, before anything is opened ---"
  adb shell dumpsys alarm 2>/dev/null | grep -i "com.ramadanplus.web" | head -12 || true
  echo "--- what the boot receiver logged ---"
  adb logcat -d 2>/dev/null | grep -i "RamadanPlusAdhan" | grep -i "boot" | tail -5 || true
} > evidence-adhan-after-reboot.txt 2>&1 || true
cat evidence-adhan-after-reboot.txt
