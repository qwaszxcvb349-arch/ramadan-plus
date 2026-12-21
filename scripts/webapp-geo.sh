#!/usr/bin/env bash
# Does the app give the page its position, and does it stay usable when the person says no?
#
# The page asks for the position once, on the first open, to confirm the city. The WebView has to
# hand that request to Android, the answer has to travel back to the page's own callback, and only
# the app's own origin may be granted. This run proves both halves with a real tap on the phone's own
# permission sheet: granted, the page ends up with the coordinates the emulator was told to report;
# refused, the app keeps working on the city it already had and does not ask again.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-geo.txt"
UI=/tmp/ui-geo.xml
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

words() { grep -oE 'text="[^"]{1,30}"' "$UI" 2>/dev/null | sed 's/^text="//; s/"$//' | head -20 | tr '\n' '·'; }

shot() { N=$((N + 1)); local f="screenshot-geo-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

tap_word() {
  local target="$1" bounds
  dump_ui || return 1
  bounds=$(tr '<' '\n' < "$UI" | grep -F "$target" \
    | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  [ -n "$bounds" ] || return 1
  set -- $(echo "$bounds" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 )) >/dev/null 2>&1
}

bridge() {
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$1" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 3
}

# The page's own geolocation answer, written to a global and read a moment later: the hook returns
# the call's immediate value, and a promise would come back empty.
geo_probe() {
  adb logcat -c >/dev/null 2>&1 || true
  bridge '(function(){window.__geoProbe="waiting";if(!navigator.geolocation){window.__geoProbe=JSON.stringify({err:"no api"});return "no api";}navigator.geolocation.getCurrentPosition(function(p){window.__geoProbe=JSON.stringify({ok:true,lat:p.coords.latitude,lng:p.coords.longitude,acc:p.coords.accuracy});},function(e){window.__geoProbe=JSON.stringify({ok:false,code:e.code,msg:e.message});},{enableHighAccuracy:true,timeout:20000,maximumAge:0});return "asked";})()'
  sleep 26
  adb logcat -c >/dev/null 2>&1 || true
  bridge 'String(window.__geoProbe)'
  sleep 5
  local line
  line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*hook: runJs result=//')
  [ -n "$line" ] || line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs answer=" | tail -1 | sed 's/.*hook: runJs answer=//')
  echo "$line"
}

# What the page kept for itself after the answer: its own keys, and any coordinate-looking number.
page_state() {
  adb logcat -c >/dev/null 2>&1 || true
  bridge '(function(){var k=Object.keys(localStorage);var out={keys:k.slice(0,12)};k.forEach(function(n){var v=localStorage.getItem(n)||"";if(/2[0-9]\.[0-9]{2,}|3[0-9]\.[0-9]{2,}|lat|lon|place|city/i.test(n+v))out[n]=v.slice(0,120);});return JSON.stringify(out);})()'
  sleep 5
  local line
  line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*hook: runJs result=//')
  [ -n "$line" ] || line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs answer=" | tail -1 | sed 's/.*hook: runJs answer=//')
  echo "$line"
}


# The three values the page itself holds, read from the page's own state: where it thinks it is, what
# time Fajr came out, and where that city came from. The wrapper publishes window.state for exactly
# this kind of reading.
geo_values() {
  adb logcat -c >/dev/null 2>&1 || true
  bridge '(function(){var s=window.state||{};var t=(s.times&&s.times.today)||{};return JSON.stringify({city:s.city,citySource:s.citySource,placeName:s.placeName||"",location:s.location||null,fajr:t.Fajr||null,dhuhr:t.Dhuhr||null,isha:t.Isha||null});})()'
  sleep 5
  local line
  line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*hook: runJs result=//')
  [ -n "$line" ] || line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs answer=" | tail -1 | sed 's/.*hook: runJs answer=//')
  echo "$line"
}

say "=== القراءة من الموقع: بتوصل للصفحة، ولو اترفضت التطبيق بيفضل شغال ==="
adb shell settings put global hide_error_dialogs 0 >/dev/null 2>&1 || true
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell pm revoke "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm revoke "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
# The phone's own location switch has to be on, or nothing above the WebView can produce a fix and
# the page falls back to its default city with every line in the app looking correct.
adb shell settings put secure location_mode 3 >/dev/null 2>&1 || true
adb shell settings put secure location_providers_allowed +gps,+network >/dev/null 2>&1 || true
# A position that is nowhere near the app's own default, so "it read the phone" cannot be confused
# with "it fell back to the city it already had": Alexandria.
# `adb emu geo fix` alone left the phone with no fix at all (`last location=null`), so nothing above
# the WebView had a position to give. A test provider is the supported way to make the system itself
# report a place on a modern emulator image.
#
# The run of 21 Dec 05:53 threw these commands' own output away and then printed
# `المزوّدون: Unknown command: list`, so nobody could tell whether a provider was ever added. Every
# call below keeps its answer.
say "  cmd location help:"
adb shell cmd location help 2>&1 | tr -d '\r' | head -14 | sed 's/^/    /' | tee -a "$OUT"
say "  add-test-provider: $(adb shell cmd location providers add-test-provider gps 2>&1 | tr -d '\r' | head -3 | tr '\n' ' ')"
say "  set-test-provider-enabled: $(adb shell cmd location providers set-test-provider-enabled gps true 2>&1 | tr -d '\r' | head -3 | tr '\n' ' ')"
say "  set-test-provider-location: $(adb shell cmd location providers set-test-provider-location gps --location 31.2001,29.9187 --accuracy 5 2>&1 | tr -d '\r' | head -3 | tr '\n' ' ')"
say "  providers: $(adb shell cmd location providers 2>&1 | tr -d '\r' | head -6 | tr '\n' ' ')"
adb emu geo fix 29.9187 31.2001 >/dev/null 2>&1 || true
sleep 4
say "  مفتاح الموقع في النظام: $(adb shell settings get secure location_mode 2>/dev/null | tr -d '\r') (٣ = مفعّل)"
say "  جوجل بلاي سيرفسز: $(adb shell pm list packages 2>/dev/null | grep -c 'com.google.android.gms') حزمة"
say "  آخر موقع معروف للنظام: $(adb shell dumpsys location 2>/dev/null | grep -m3 -iE 'last location|gps provider|test provider' | tr -d '\r' | tr '\n' ' ')"
say "  مزوّدات النظام: $(adb shell dumpsys location 2>/dev/null | grep -iE '^\s*(gps|network|fused|passive) provider|provider:' | head -8 | tr -d '\r' | tr '\n' ' ')"
say "  الموقع المزروع في المحاكي: الإسكندرية (31.2001, 29.9187)"
say "  صلاحية الموقع قبل أي حاجة: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 -A0 'ACCESS_FINE_LOCATION' | tr -d '\r')"

say ""
say "--- ١) أول فتحة: الصفحة بتطلب الموقع، وأندرويد بيسأل ==="
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
# A fix pushed while nothing is listening can be dropped by the emulator's GPS HAL, so the position
# is pushed again every two seconds for the whole time the page is asking.
( i=0; while [ $i -lt 40 ]; do adb emu geo fix 29.9187 31.2001 >/dev/null 2>&1 || true; i=$((i+1)); sleep 2; done ) &
GEOFIX=$!
sleep 22
dump_ui || true
say "  على الشاشة: $(words)"
shot "permission-sheet"
say "  طلبت الموقع؟ $(adb logcat -d 2>/dev/null | grep -cF 'geolocation: the page asked for the position') سطر"
adb logcat -d 2>/dev/null | grep -F "geolocation:" | tail -3 | sed 's/^/    /' | tee -a "$OUT"

say ""
say "--- ٢) «أثناء استخدام التطبيق» — دُسّة حقيقية ==="
if tap_word "While using the app"; then say "  › دُس «While using the app»"
elif tap_word "أثناء استخدام التطبيق"; then say "  › دُس «أثناء استخدام التطبيق»"
else say "  › شيت الإذن مش على الشاشة"; fi
sleep 10
say "  الإجابة: $(adb logcat -d 2>/dev/null | grep -F 'geolocation: the person answered' | tail -1 | sed 's/.*RamadanPlusApp: //')"
say "  الصلاحية بعد الدُسّة: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -E 'ACCESS_(FINE|COARSE)_LOCATION: granted' | tr -d '\r' | tr '\n' ' ')"
dump_ui || true
say "  على الشاشة: $(words)"
shot "after-grant"

say ""
say "--- ٣) الصفحة عندها إحداثيات فعلًا؟ ==="
# Asked straight at the page's own geolocation API, so the answer is the WebView's verdict and not a
# guess made from the times: ok means coordinates reached the page; a code means the platform refused
# (1), had no provider (2) or never answered (3).
say "  سؤال الصفحة نفسها عن الموقع: $(geo_probe)"
say "  اللي حفظته الصفحة: $(page_state)"
say "  من حالة الصفحة نفسها: $(geo_values)"
say "  المتوقع لو الإسكندرية وصلت: fajr ٠٥:٢١ · dhuhr ١١:٥٨ · isha ٦:٢٦ · placeName=الإسكندرية"
say "  ولو لسه الافتراضي: fajr ٠٥:٠٣ · dhuhr ١١:٤٧"
say "  القراءة بعد الرفض: $(geo_values)"
say "  مواقيت الشاشة بعد الإذن: $(grep -oE 'text=\"[^\"]*الظهر[^\"]*\"' "$UI" 2>/dev/null | head -2 | tr '\n' ' ')"
say "  لو الإسكندرية اشتغلت: الظهر حوالي ١١:٥٦ — ولو فضل على الافتراضي: ١١:٤٧"
dump_ui || true
say "  على الشاشة: $(words)"
shot "page-state"

kill "$GEOFIX" 2>/dev/null || true
wait "$GEOFIX" 2>/dev/null || true

say ""
say "--- ٤) الرفض: تليفون جديد والصلاحية مرفوضة ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 22
if tap_word "Don’t allow"; then say "  › دُس «Don’t allow»"
elif tap_word "مش دلوقتي"; then say "  › دُس «مش دلوقتي»"
else say "  › شيت الإذن مش على الشاشة"; fi
sleep 8
say "  الإجابة: $(adb logcat -d 2>/dev/null | grep -F 'geolocation: the person answered' | tail -1 | sed 's/.*RamadanPlusApp: //')"
dump_ui || true
say "  على الشاشة: $(words)"
shot "after-deny"

say ""
say "--- ٥) التطبيق لسه شغال بعد الرفض؟ (دُسّ تاب) ==="
if tap_word "عبادات"; then say "  › دُس «عبادات»"; fi
sleep 4
dump_ui || true
say "  على الشاشة: $(words)"
say "  التطبيق وقع؟ $(adb logcat -d 2>/dev/null | grep -cF 'FATAL EXCEPTION' ) حادثة"
say "  عملية التطبيق لسه موجودة؟ $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"
shot "after-deny-tab"

say ""
say "--- ٦) فتحة تانية: مايسألش تاني ==="
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 20
dump_ui || true
say "  شيت إذن الموقع على الشاشة؟ $(grep -cF 'While using the app' "$UI" 2>/dev/null) عقدة (ده اللي يهم)"
say "  شيت الإشعارات (سؤال تاني خالص): $(grep -cF 'to send you notifications' "$UI" 2>/dev/null) عقدة"
say "  طلب الموقع في اللوج: $(adb logcat -d 2>/dev/null | grep -cF 'geolocation: the page asked') مرة"
say "  اللوج: $(adb logcat -d 2>/dev/null | grep -F 'geolocation:' | tail -2 | tr '\n' ' ')"
say "  على الشاشة: $(words)"
shot "second-open"

say ""
say "=== خلاص ==="
say "  الصور: $N"
