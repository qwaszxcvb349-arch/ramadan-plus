#!/usr/bin/env bash
# Does the page turn a coordinate into the right city and the right timetable?
#
# The wrapper's own half - the page's request reaching Android, the person's answer travelling back,
# only the app's own origin granted - is read from the log of a normal open (scripts/webapp-geo.sh).
# This run checks the half after that: the phone the device runs sit on cannot produce a fix at all
# (`last location=null` with every provider, and no way to add a test provider on that image), so the
# page is handed Alexandria's coordinate directly, at page start, through its own geolocation API
# behind `--ez fakeGeo true`. If the page then shows الإسكندرية and 05:21 / 11:58 / 18:26, the
# coordinate travels correctly through the page's own code and the only unknown left is the real
# phone's location hardware.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-geofake.txt"
UI=/tmp/ui-geofake.xml
N=0
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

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

words() { grep -oE 'text="[^"]{1,30}"' "$UI" 2>/dev/null | sed 's/^text="//; s/"$//' | head -22 | tr '\n' '·'; }

shot() { N=$((N + 1)); local f="screenshot-geofake-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

bridge() {
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$1" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 3
}

hook_line() {
  local line
  line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*hook: runJs result=//')
  [ -n "$line" ] || line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs answer=" | tail -1 | sed 's/.*hook: runJs answer=//')
  echo "$line"
}

# The three values the page itself holds: where it thinks it is, the timetable it built from that,
# and where the city came from.
geo_values() {
  adb logcat -c >/dev/null 2>&1 || true
  bridge '(function(){var s=window.state||{};var t=(s.times&&s.times.today)||{};var l=s.location||null;return JSON.stringify({city:s.city,citySource:s.citySource,placeName:s.placeName||"",location:l?{lat:l.lat,lng:l.lng}:null,fajr:t.Fajr||null,dhuhr:t.Dhuhr||null,asr:t.Asr||null,maghrib:t.Maghrib||null,isha:t.Isha||null});})()'
  sleep 5
  hook_line
}

say "=== الصفحة بتستلم إحداثيات الإسكندرية؟ ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell pm revoke "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm revoke "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
# A fresh install, so the page has no city of its own and has to ask for the position. `-W` and no
# `/dev/null`: the run of 21 Dec 06:08 threw the launch's own answer away and then could not tell a
# missing extra from a hook read too late.
LAUNCH="$(adb shell am start -W -n "$PKG/.MainActivity" --ez fakeGeo true 2>&1 | tr -d '\r' | tr '\n' ' ')"
say "  الإطلاق: $LAUNCH"
say "  نسخة التطبيق المركّبة: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 versionCode | tr -d '\r')"
sleep 26

say ""
say "--- ١) الحقن اشتغل؟ ---"
say "  سطر الحقن: $(adb logcat -d 2>/dev/null | grep -F '[RPTest]' | tail -2 | sed 's/.*chromium: //' | tr '\n' ' ')"
say "  إعلان الوضع في التطبيق: $(adb logcat -d 2>/dev/null | grep -F 'TEST ONLY' | tail -1 | sed 's/.*RamadanPlusApp: //')"
say "  الصفحة طلبت من التليفون نفسه؟ $(adb logcat -d 2>/dev/null | grep -cF 'geolocation: the page asked') مرة (المفروض ٠: الحقن بيجاوب قبل ما أندرويد يتسأل)"
say "  سطور التطبيق في اللوج: $(adb logcat -d 2>/dev/null | grep -cF 'RamadanPlusApp')"
say "  PID: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"

say ""
say "--- ٢) الصفحة عملت بالإحداثيات إيه؟ ---"
VALUES="$(geo_values)"
say "  من حالة الصفحة: $VALUES"
say "  المتوقع للإسكندرية: placeName=الإسكندرية · fajr ٠٥:٢١ · dhuhr ١١:٥٨ · isha ١٨:٢٦"
say "  اللي بيفضل لو مالقاش: placeName فاضي · fajr ٠٥:٠٣ · dhuhr ١١:٤٧ · isha ١٨:٢٢"
echo "$VALUES" | grep -qF '05:21' && say "  الحكم: فجر ٠٥:٢١ ✔" || say "  الحكم: فجر مش ٠٥:٢١ ✘"
echo "$VALUES" | grep -qF '11:58' && say "  الحكم: ظهر ١١:٥٨ ✔" || say "  الحكم: ظهر مش ١١:٥٨ ✘"
echo "$VALUES" | grep -qF 'الإسكندرية' && say "  الحكم: المدينة الإسكندرية ✔" || say "  الحكم: المدينة مش الإسكندرية ✘"

say ""
say "--- ٣) على الشاشة ---"
dump_ui || true
say "  الكلمات: $(words)"
say "  سطر الظهر: $(grep -oE 'text=\"[^\"]*الظهر[^\"]*\"' "$UI" 2>/dev/null | head -2 | tr '\n' ' ')"
say "  سطر الفجر: $(grep -oE 'text=\"[^\"]*الفجر[^\"]*\"' "$UI" 2>/dev/null | head -3 | tr '\n' ' ')"
shot "alexandria"

say ""
say "--- ٤) التطبيق حي؟ ---"
say "  PID: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"
say "  وقوع: $(adb logcat -d 2>/dev/null | grep -cF 'FATAL EXCEPTION')"

say ""
say "=== خلاص ==="
say "  الصور: $N"
