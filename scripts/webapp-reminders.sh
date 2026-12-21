#!/usr/bin/env bash
# What does the app actually hand the page when it asks for its own reminders?
#
# The page's reminders list reads `app.remindersJson()` and parses it. A string that does not parse,
# or one whose rows have no readable time, would show up as a broken list - so the answer is read
# here, on the device, before the site is allowed to call it.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-reminders.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

bridge() {
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$1" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 4
}

ask() {
  adb logcat -c >/dev/null 2>&1 || true
  bridge "$1"
  sleep 5
  local line
  line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*hook: runJs result=//')
  [ -n "$line" ] || line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs answer=" | tail -1 | sed 's/.*hook: runJs answer=//')
  echo "$line"
}

say "=== اللي التطبيق بيرجّعه للصفحة في nextReminders ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25
say "  التطبيق: PID $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"

say ""
say "--- ١) الدالة موجودة؟ والرد بيرجع JSON سليم؟ ---"
say "  نوع الدالة: $(ask 'typeof (window.RamadanApp && RamadanApp.remindersJson)')"
RAW=$(ask '(function(){try{var r=RamadanApp.remindersJson();JSON.parse(r);return "ok:"+r.slice(0,600);}catch(e){return "bad:"+e;}})()')
say "  الرد: $RAW"

say ""
say "--- ٢) بعد تسليح تذكيرات معروفة (ورد ٢٠:٣٠ + ذكر متكرر كل ٥ دقايق) ---"
adb shell am start -n "$PKG/.MainActivity" --es wirdAt "20:30" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez seedPlace true >/dev/null 2>&1 || true
sleep 3
bridge '(function(){try{if(window.RamadanApp&&RamadanApp.setRepeatingDhikr){return RamadanApp.setRepeatingDhikr(JSON.stringify({enabled:true,text:"سبحان الله",everyMinutes:5}));}return "no bridge";}catch(e){return "err:"+e;}})()'
sleep 3
FULL=$(ask '(function(){try{var r=JSON.parse(RamadanApp.remindersJson());var kinds={};r.forEach(function(x){kinds[x.kind]=(kinds[x.kind]||0)+1;});return JSON.stringify({count:r.length,kinds:kinds,first:r.slice(0,4)});}catch(e){return "bad:"+e;}})()')
say "  الخلاصة: $FULL"

say ""
say "--- ٣) التطبيق حي؟ ---"
say "  PID: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r') · وقوع: $(adb logcat -d 2>/dev/null | grep -cF 'FATAL EXCEPTION')"
adb exec-out screencap -p > screenshot-reminders-1.png 2>/dev/null || true
say "  frame: screenshot-reminders-1.png"
