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

# Every answer carries a nonce that only this call knows, so a readback that did not run is
# reported as NO-ANSWER instead of handing back the previous call's line as if it were this one.
ask() {
  local nonce js line
  nonce="N${RANDOM}${RANDOM}"
  js=$(printf 'var __n="%s";var r;try{r=(%s);}catch(e){r="ERR:"+e;}return __n+":"+String(r);' "$nonce" "$1")
  adb logcat -c >/dev/null 2>&1 || true
  bridge "(function(){$js})()"
  sleep 5
  line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*hook: runJs result=//')
  [ -n "$line" ] || line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs answer=" | tail -1 | sed 's/.*hook: runJs answer=//')
  case "$line" in
    "$nonce":*) echo "${line#"$nonce":}" ;;
    *) echo "NO-ANSWER($nonce) got:[$line]" ;;
  esac
}

say "=== اللي التطبيق بيرجّعه للصفحة في nextReminders ==="
# A city has to exist before there is any timetable to list, and `seedPlace` is read on a cold start,
# so the app is stopped first rather than brought to the front.
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez seedPlace true >/dev/null 2>&1 || true
sleep 25
say "  التطبيق: PID $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"

say ""
say "--- ١) الشيم جهز الصفحة ولا لسه؟ ---"
for i in 1 2 3 4; do
  KIND=$(ask 'typeof (window.RamadanApp && window.RamadanApp.remindersJson)')
  say "  محاولة $i: $KIND"
  case "$KIND" in *function*) break ;; esac
  sleep 5
done

say ""
say "--- ٢) الرد بيرجع JSON سليم؟ ---"
RAW=$(ask '(function(){try{var r=RamadanApp.remindersJson();JSON.parse(r);return "ok:"+r.slice(0,900);}catch(e){return "bad:"+e;}})()')
say "  الرد: $RAW"

say ""
say "--- ٢ب) مدينة: `seedPlace` بيتقرأ في onNewIntent، فالفتحة الباردة لوحدها مابتكفيش ---"
adb shell am start -n "$PKG/.MainActivity" --ez seedPlace true >/dev/null 2>&1 || true
sleep 4
say "  مكان التطبيق: $(ask 'JSON.stringify((function(){var s=RamadanApp.status&&RamadanApp.status()||{};return {placeState:s.pageState,city:s.city};})())')"

say ""
say "--- ٣) بعد تسليح تذكيرات معروفة (ورد ٢٠:٣٠ + ذكر متكرر كل ٥ دقايق) ---"
say "  الورد: $(ask 'String(RamadanApp.setWirdReminder("20:30", 4))')"
say "  الذكر المتكرر: $(ask 'String(RamadanApp.setRepeatingDhikr({enabled:true,text:"سبحان الله",everyMinutes:5}))')"
sleep 3
FULL=$(ask '(function(){try{var r=JSON.parse(RamadanApp.remindersJson());var kinds={};r.forEach(function(x){kinds[x.kind]=(kinds[x.kind]||0)+1;});return JSON.stringify({count:r.length,kinds:kinds,first:r.slice(0,4)});}catch(e){return "bad:"+e;}})()')
say "  الخلاصة: $FULL"

say ""
say "--- ٣ب) الكائن الأصلي مباشرة، مش عن طريق الشيم ---"
say "  typeof RPNative.remindersJson: $(ask 'String(typeof (window.RPNative && window.RPNative.remindersJson))')"
say "  النداء المباشر: $(ask '(function(){try{return String(window.RPNative.remindersJson()).slice(0,500);}catch(e){return "native threw: "+e;}})()')"
say "  status عن طريق الشيم: $(ask '(function(){try{var s=RamadanApp.status();return "keys:"+Object.keys(s||{}).join(",");}catch(e){return "threw:"+e;}})()')"
say "  permissionState عن طريق الشيم: $(ask '(function(){try{var s=RamadanApp.permissionState();return "keys:"+Object.keys(s||{}).join(",");}catch(e){return "threw:"+e;}})()')"
say "  ملفات الإعدادات على الجهاز: $(adb shell su 0 sh -c "for f in wird_reminder dhikr_voice adhan_settings; do echo -n \$f:; cat /data/data/$PKG/shared_prefs/\$f.xml 2>/dev/null | tr -d \"\n\" | head -c 400; echo; done" 2>/dev/null | tr -d '\r' | tr '\n' ' ')"

say ""
say "--- ٣ج) أيقونات صفوف الصلوات ---"
say "  من الشاشة: $(ask '(function(){try{var bs=document.querySelectorAll(".h2-rec[data-action=\"toggle-prayer\"]");var out=[];for(var i=0;i<bs.length;i++){var b=bs[i];var svg=b.querySelector("svg");out.push(b.getAttribute("data-key")+":"+(svg?(svg.querySelector("path")?"icon":"circle"):"none"));}return out.join(" ");}catch(e){return "err:"+e;}})()')"
say "  لوج التطبيق: $(adb logcat -d 2>/dev/null | grep -F 'prayer icons=' | tail -1 | sed 's/.*RamadanPlusApp: //')"

say ""
say "--- ٤) لوج التطبيق: هل بناء القايمة اتكسر؟ ---"
say "  RamadanPlusReminders: $(adb logcat -d 2>/dev/null | grep -F 'RamadanPlusReminders' | tail -3 | sed 's/^/    /' | tr '\n' ' ')"
say "  استثناءات: $(adb logcat -d 2>/dev/null | grep -cE 'FATAL EXCEPTION|AndroidRuntime.*ramadanplus')"

say ""
say "--- ٥) التطبيق حي؟ ---"
say "  PID: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r') · وقوع: $(adb logcat -d 2>/dev/null | grep -cF 'FATAL EXCEPTION')"
adb exec-out screencap -p > screenshot-reminders-1.png 2>/dev/null || true
say "  frame: screenshot-reminders-1.png"
