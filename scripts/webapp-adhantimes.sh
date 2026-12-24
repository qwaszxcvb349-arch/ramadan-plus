#!/usr/bin/env bash
# Does the adhan actually ring for every prayer?
#
# Ahmed's report of 24 Dec: the adhan does not come at all the times. Three different things can
# produce that, and they look identical from the outside: nothing armed (no place, no permission, or
# a failed rearm), armed but refused by the system (exact alarms denied, so Doze moves it), or armed
# and fired but silent (channel without sound, notification permission, Do Not Disturb). This run
# reads all three apart instead of guessing.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-adhantimes.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

bridge() {
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$1" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 3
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

say "=== الأذان: هل بيتسلّح لكل صلاة، وبيرن فعلًا؟ ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez seedPlace true >/dev/null 2>&1 || true
sleep 25
say "  التطبيق: PID $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"

say ""
say "--- ١) الصلاحيات والحالة اللي الأذان بيعتمد عليها ---"
say "  status: $(ask 'JSON.stringify(RamadanApp.status())')"

say ""
say "--- ٢) كام منبه أذان مسجّل عند النظام فعلًا ---"
say "  عدد المنبهات: $(adb shell dumpsys alarm 2>/dev/null | grep -c "com.ramadanplus.web" || true)"
say "  عيّنة: $(adb shell dumpsys alarm 2>/dev/null | grep -A2 "com.ramadanplus.web" | grep -E "RTC|origWhen|when=" | head -6 | tr -d '\r' | tr '\n' ' ')"
say "  من لوج التطبيق: $(adb logcat -d 2>/dev/null | grep -F 'rearm:' | tail -2 | sed 's/.*RamadanPlusAdhan: //' | tr '\n' ' ')"

say ""
say "--- ٣) إذن المنبهات الدقيقة ---"
say "  canScheduleExactAlarms: $(adb shell dumpsys alarm 2>/dev/null | grep -m1 -i "exact.*allowed\|Allow while idle" | tr -d '\r')"
say "  من التطبيق: $(adb logcat -d 2>/dev/null | grep -iE "no exact-alarm permission" | tail -2 | tr -d '\r' | tr '\n' ' ')"

say ""
say "--- ٣ب) استثناء البطارية: بنمنحه وبنقيس الأذان تاني ---"
# A phone that saves battery is the one that drops a background alarm, and the app's own screen can
# only open the settings page for it. Granting it here is what a person does once, so the run does the
# same and then proves the alarm still rings with the screen off.
adb shell dumpsys deviceidle whitelist +"$PKG" >/dev/null 2>&1 || true
say "  في قائمة الاستثناء؟ $(adb shell dumpsys deviceidle whitelist 2>/dev/null | grep -c "$PKG" || true)"
# An expression, not a statement: the harness wraps this in r=(...), so a blob starting
# with return is a syntax error and the answer comes back empty.
say "  من التطبيق: $(ask '(function(){try{return JSON.stringify(RPNative.permissionState());}catch(e){return "err:"+e;}})()')"

say "--- ٤) أذان حقيقي بعد ٢٠ ثانية والشاشة مقفولة ---"
# The hook is read in onCreate, and am start on a running singleTask activity only delivers
# onNewIntent - so a warm app ignores the extra, schedules nothing, and the run then reports zeros
# that look like a silent adhan. Cold start first, then the extra is the one onCreate reads.
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 20 --ez seedPlace true >/dev/null 2>&1 || true
sleep 8
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
sleep 32
say "  اللوج:"
adb logcat -d 2>/dev/null | grep -E "RamadanPlusAdhan|adhan: test" | tail -8 | sed 's/^/    /' | tee -a "$OUT"
say "  الإشعار موجود؟ $(adb shell dumpsys notification --noredact 2>/dev/null | grep -c "adhan" || true) سطر فيه adhan"
# The adhan makes a sound by one of two routes: the notification channel (permission granted) or the
# service that plays the recording itself (permission refused). Both leave a line, and the line is the
# only proof: a channel with a sound on it is not the same as a phone that rang.
say "  إشعار متبعت؟ $(adb logcat -d 2>/dev/null | grep -c "adhan for .* posted" || true)"
say "  تشغيل من الخدمة؟ $(adb logcat -d 2>/dev/null | grep -c "without the notification permission" || true)"
say "  الخدمة اشتغلت؟ $(adb logcat -d 2>/dev/null | grep -c "playing the adhan for" || true)"
say "  إذن الإشعارات ممنوح؟ $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -A1 "android.permission.POST_NOTIFICATIONS" | grep -c "granted=true" || true)"
say "  لوج الأذان كامل:"
adb logcat -d 2>/dev/null | grep -F "RamadanPlusAdhan" | tail -10 | sed 's/^/    /' | tee -a "$OUT"
say "  القناة: $(adb shell dumpsys notification --noredact 2>/dev/null | grep -m1 -A3 "mId='adhan'" | tr -d '\r' | tr '\n' ' ')"

say ""
say "--- ٤ب) نفس الأذان لكن الإشعارات ممنوحة: الإشعار هو اللي بيرن ---"
# The other half of the same question. With the permission granted the adhan rings from the
# notification channel, which is the path a person who taps Allow gets - and the one that had never
# been measured on a device.
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
say "  الإذن بعد المنح: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -A1 "android.permission.POST_NOTIFICATIONS" | grep -c "granted=true" || true)"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 20 --ez seedPlace true >/dev/null 2>&1 || true
sleep 8
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
sleep 32
say "  إشعار متبعت؟ $(adb logcat -d 2>/dev/null | grep -c "adhan for .* posted" || true)"
say "  الإشعار موجود في النظام؟ $(adb shell dumpsys notification --noredact 2>/dev/null | grep -c "com.ramadanplus.web" || true)"
say "  صوت من الخدمة؟ $(adb logcat -d 2>/dev/null | grep -c "playing the adhan for" || true)"
adb logcat -d 2>/dev/null | grep -F "RamadanPlusAdhan" | tail -6 | sed 's/^/    /' | tee -a "$OUT"

say ""
say "--- ٥) الشاشة صاحية والتطبيق لسه شغال ---"
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
say "  PID: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r') · وقوع: $(adb logcat -d 2>/dev/null | grep -cF 'FATAL EXCEPTION')"
adb exec-out screencap -p > screenshot-adhantimes-1.png 2>/dev/null || true
say "  frame: screenshot-adhantimes-1.png"

say ""
say "=== خلاص ==="
